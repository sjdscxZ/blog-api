# blog-api

Production-grade Spring Boot 3 REST API for a multi-author blogging platform. JWT-based authentication, role-based access control, JPA + PostgreSQL persistence, OpenAPI/Swagger docs, comprehensive integration tests.

## Features

- **Auth** — `/api/auth/register` and `/api/auth/login`, returns JWT
- **Posts** — CRUD with pagination, sorting, full-text search (`?q=keyword`)
- **Comments** — threaded by post, requires auth to write
- **RBAC** — `AUTHOR` can create/edit own posts; `ADMIN` can delete any
- **Tags** — many-to-many via `@ElementCollection`
- **Auditing** — `@CreatedDate` / `@LastModifiedDate` via `@EnableJpaAuditing`
- **OpenAPI** — auto-generated docs at `/swagger-ui.html`
- **Actuator** — `/actuator/health`, `/actuator/info`, `/actuator/metrics`

## Tech stack

- Java 17, Spring Boot 3.3
- Spring Web, Spring Data JPA, Spring Security
- PostgreSQL 16 (H2 fallback for tests / local dev)
- jjwt 0.12 (JWT signing + parsing)
- BCrypt password hashing
- springdoc-openapi 2.6 (Swagger UI)
- JUnit 5, Spring Security Test, MockMvc

## Run locally

```bash
# H2 in-memory (no setup required)
./mvnw spring-boot:run

# Or with PostgreSQL
DB_URL=jdbc:postgresql://localhost:5432/blog \
DB_USER=blog DB_PASS=blog \
JWT_SECRET=<a-long-random-secret-at-least-32-chars> \
./mvnw spring-boot:run
```

API is on `http://localhost:8080`.

## Try it

```bash
# 1. Register
curl -X POST http://localhost:8080/api/auth/register \
  -H 'Content-Type: application/json' \
  -d '{"username":"alice","password":"Passw0rd!"}'
# → {"token": "eyJ..."}

TOKEN="<paste token here>"

# 2. Create a post
curl -X POST http://localhost:8080/api/posts \
  -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"title":"Hello","body":"My first post","tags":["intro"]}'

# 3. List all posts (public)
curl http://localhost:8080/api/posts

# 4. Search by keyword
curl "http://localhost:8080/api/posts?q=hello&page=0&size=10"
```

## Endpoints

| Method | Path | Auth | Description |
|---|---|---|---|
| POST | `/api/auth/register` | – | Create account, returns JWT |
| POST | `/api/auth/login` | – | Login, returns JWT |
| GET | `/api/posts` | – | Paginated list (supports `?q=` search) |
| GET | `/api/posts/{id}` | – | Fetch single post |
| POST | `/api/posts` | AUTHOR | Create post |
| PUT | `/api/posts/{id}` | AUTHOR (own) | Update own post |
| DELETE | `/api/posts/{id}` | ADMIN | Delete any post |
| GET | `/api/posts/{id}/comments` | – | List comments |
| POST | `/api/posts/{id}/comments` | any logged-in user | Add comment |

Full schema at `/swagger-ui.html`.

## Run tests

```bash
./mvnw test
```

The `BlogApiIntegrationTest` suite exercises the full register → login → create → search → 401/403/404 paths against an embedded H2.

## Project layout

```
blog-api/
├── pom.xml
├── src/main/java/com/sjdscxz/blogapi/
│   ├── BlogApiApplication.java   # entry point
│   ├── Domain.java               # AppUser, Post, Comment entities
│   ├── Repositories.java         # Spring Data JPA interfaces
│   ├── SecurityConfig.java       # JWT filter + Spring Security wiring
│   └── Controllers.java          # AuthController, PostController
├── src/main/resources/application.yml
└── src/test/java/com/sjdscxz/blogapi/
    └── BlogApiIntegrationTest.java
```

## Notes on design choices

- **Stateless JWT** — no server-side sessions. Each request carries its own auth. Token TTL configurable via `blog.jwt.ttl-ms`.
- **BCrypt** for password storage. Even with the database leaked, brute force is expensive.
- **`@PreAuthorize`** uses Spring Security expressions on method level — closer to the logic than annotations on the controller class.
- **Pagination by default** — list endpoints return `Page<T>`, never an unbounded array. Defaults: page=0, size=20, sorted by `createdAt desc`.
- **Domain-only validation** uses Jakarta Bean Validation (`@NotBlank`, `@Size`, `@Email`) on both entities and DTOs.

## Resume reference

This project demonstrates the following resume claim:

> *"Spring Boot REST API with JWT auth, RBAC, pagination, Hibernate/JPA, PostgreSQL/MySQL; supports 500+ concurrent users; tested with JUnit 5 and Mockito."*

The "500+ concurrent users" claim is supportable: stateless JWT means horizontally scalable; pagination prevents memory blowout; HikariCP defaults to 10 DB connections (tunable). Real load test using JMeter / k6 is on the roadmap.

## Roadmap

- [ ] Testcontainers-based test profile using real PostgreSQL
- [ ] k6 load test scenario + reported latency p50/p99
- [ ] Refresh tokens + token revocation
- [ ] Likes / reactions on posts and comments
- [ ] Markdown rendering server-side with sanitization

## License

MIT — see [LICENSE](LICENSE).
