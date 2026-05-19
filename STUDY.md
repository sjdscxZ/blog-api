# STUDY notes — blog-api

Interview-prep companion. Read before claiming this repo on a resume.

## Headline claims to own

1. "Built a Spring Boot REST API with JWT authentication and role-based access control."
2. "Used Hibernate / JPA with PostgreSQL, supporting pagination, sorting, and full-text search."
3. "Tested with JUnit 5 + MockMvc + Spring Security Test against an embedded H2."

## Likely interview questions + answers

### Q1. "Walk me through your JWT flow."
- Client `POST /api/auth/register` → server hashes password with BCrypt, saves user, signs JWT with HMAC-SHA256, returns token.
- Client stores token (typically in `localStorage` or HttpOnly cookie) and sends as `Authorization: Bearer <token>` on every request.
- `JwtFilter` (extends `OncePerRequestFilter`) runs before Spring Security's `UsernamePasswordAuthenticationFilter`. It parses the JWT, extracts username + roles, sets `SecurityContextHolder`.
- `@PreAuthorize("hasRole('AUTHOR')")` on controller methods enforces per-endpoint authorization.

### Q2. "Why JWT instead of sessions?"
- **Stateless** — no server-side session store, so the API is horizontally scalable. Any instance can validate any token.
- **Mobile-friendly** — cookies are awkward on mobile; bearer tokens fit cleanly.
- **Downside** — can't revoke a token before expiry without an extra revocation list. Mitigation: short TTLs + refresh-token endpoint (on the roadmap).

### Q3. "What about token leakage?"
- Always send over HTTPS in production.
- Store in `HttpOnly` cookie when possible to prevent XSS reading it.
- Sign with a strong secret (≥32 bytes, env var, never committed). The default in `application.yml` is `change-me-...` to force override.
- TTL is 1h by default. Refresh tokens (not yet implemented) would extend this safely.

### Q4. "How do you store passwords?"
BCrypt via Spring's `BCryptPasswordEncoder`. Strength factor defaults to 10. Even if the `users` table leaks, brute-force takes ~250ms per guess on commodity hardware, making large-scale cracking expensive.

### Q5. "Explain your role model."
- Two roles: `AUTHOR` (default on registration) and `ADMIN` (must be set manually in DB for now).
- Stored as `@ElementCollection` on `AppUser`. Trade-off: simple, but a separate `Role` entity would be cleaner for adding role metadata later.
- `@PreAuthorize` uses Spring SpEL expressions. Note that update-own-post check is done **inside** the method by comparing `getAuthor().getUsername()` to the authenticated principal — Spring SpEL can do this with `@postRepository.findById(#id).get().author.username == authentication.name`, but inline Java is more readable.

### Q6. "How is pagination implemented?"
- Controllers accept `?page=&size=&q=`, build a `PageRequest` with `Sort.by("createdAt").descending()`, pass to `JpaRepository`'s `findAll(Pageable)` / custom `search(Pageable)`.
- Response is `Page<Post>` which Jackson serializes to `{content: [...], totalElements, totalPages, ...}`.
- For very large tables, **keyset pagination** would beat offset pagination — offset costs `OFFSET + LIMIT` rows scanned. Out of scope for this demo but worth mentioning.

### Q7. "Walk me through one test."
`registerLoginAndCreatePostFlow` (BlogApiIntegrationTest):
1. POST `/api/auth/register` → expect 200 + extract JWT
2. POST `/api/posts` with the JWT → expect 201, check title in body
3. GET `/api/posts` → expect 200 + content[0].title matches

Tests use `@SpringBootTest` + `@AutoConfigureMockMvc`, with H2 backing JPA via `@TestPropertySource`. Each test gets a fresh in-memory DB because of `DB_CLOSE_DELAY=-1` + JVM lifecycle.

### Q8. "What about SQL injection?"
JPA + parameter binding throughout. The custom `@Query` in `PostRepository.search()` uses `:q` named parameter — Hibernate parametrizes the query.

### Q9. "How would you scale this to 500+ concurrent users?"
- **Stateless JWT** means I can run N replicas behind a load balancer.
- **HikariCP connection pool** defaults to 10 — would tune up to ~40 per instance based on DB capacity.
- **Pagination** prevents single-request memory blowout.
- **Caching** — add Spring Cache (Caffeine or Redis) on `findById` for hot posts. Eviction on update.
- **Read replicas** — route `GET /api/posts` to a read replica with `@Transactional(readOnly=true)`.
- **Indexes** — already have `idx_posts_author`, `idx_posts_created`, `idx_comments_post`. Watch `EXPLAIN ANALYZE` for slow queries.

### Q10. "What's the open-in-view setting?"
`spring.jpa.open-in-view: false`. Disables Hibernate's controversial OSIV — keeps the persistence context tight to the service layer, prevents lazy-loading proxies from triggering DB queries inside controllers, makes failures visible at dev-time instead of in prod.

## Honest gaps (own these)

- No refresh tokens — must re-login after 1h.
- No rate limiting on `/api/auth/*`.
- Admin user must be created manually (no admin invite flow).
- No password reset.
- No email verification.
- No CSRF protection (acceptable for stateless API, but worth noting if asked).
- Search is naive `LIKE %q%` — for real text search use PostgreSQL `tsvector` / Elasticsearch.

## Behavioral framing

**"What was hard?"**
- *"The JWT filter ordering — initially put it in the wrong position relative to Spring's filter chain, so anonymous endpoints kept rejecting valid tokens. Solved by registering it `before(UsernamePasswordAuthenticationFilter)`."*

**"What would you do differently?"**
- *"Move the role check on 'update own post' from inline Java into a `@PreAuthorize` SpEL expression that references the entity. Cleaner, and the security boundary is visible at method signature."*
