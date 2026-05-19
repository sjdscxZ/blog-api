package com.sjdscxz.blogapi;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("/api/auth")
class AuthController {
    private final UserRepository users;
    private final PasswordEncoder enc;
    private final JwtService jwt;

    AuthController(UserRepository users, PasswordEncoder enc, JwtService jwt) {
        this.users = users; this.enc = enc; this.jwt = jwt;
    }

    @PostMapping("/register")
    ResponseEntity<TokenResponse> register(@Valid @RequestBody RegisterRequest req) {
        if (users.existsByUsername(req.username())) return ResponseEntity.status(409).build();
        AppUser u = new AppUser(req.username(), enc.encode(req.password()),
                Set.of("AUTHOR"));
        users.save(u);
        return ResponseEntity.ok(new TokenResponse(jwt.issue(u)));
    }

    @PostMapping("/login")
    ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest req) {
        return users.findByUsername(req.username())
                .filter(u -> enc.matches(req.password(), u.getPasswordHash()))
                .map(u -> ResponseEntity.ok(new TokenResponse(jwt.issue(u))))
                .orElseGet(() -> ResponseEntity.status(401).build());
    }

    record RegisterRequest(@NotBlank String username, @NotBlank String password) {}
    record LoginRequest(@NotBlank String username, @NotBlank String password) {}
    record TokenResponse(String token) {}
}

@RestController
@RequestMapping("/api/posts")
class PostController {
    private final PostRepository posts;
    private final UserRepository users;
    private final CommentRepository comments;

    PostController(PostRepository posts, UserRepository users, CommentRepository comments) {
        this.posts = posts; this.users = users; this.comments = comments;
    }

    @GetMapping
    Page<Post> list(@RequestParam(defaultValue = "0") int page,
                    @RequestParam(defaultValue = "20") int size,
                    @RequestParam(required = false) String q) {
        var pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        return (q == null || q.isBlank()) ? posts.findAll(pageable) : posts.search(q, pageable);
    }

    @GetMapping("/{id}")
    ResponseEntity<Post> get(@PathVariable Long id) {
        return posts.findById(id).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping
    @PreAuthorize("hasRole('AUTHOR') or hasRole('ADMIN')")
    ResponseEntity<Post> create(@Valid @RequestBody PostRequest req,
                                @AuthenticationPrincipal String username) {
        AppUser author = users.findByUsername(username).orElseThrow();
        Post saved = posts.save(new Post(req.title(), req.body(), author, req.tags()));
        return ResponseEntity.created(URI.create("/api/posts/" + saved.getId())).body(saved);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('AUTHOR') or hasRole('ADMIN')")
    ResponseEntity<Post> update(@PathVariable Long id,
                                @Valid @RequestBody PostRequest req,
                                @AuthenticationPrincipal String username) {
        return posts.findById(id).map(p -> {
            if (!p.getAuthor().getUsername().equals(username)) return ResponseEntity.status(403).<Post>build();
            p.setTitle(req.title()); p.setBody(req.body()); p.setTags(req.tags());
            return ResponseEntity.ok(posts.save(p));
        }).orElseGet(() -> ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    ResponseEntity<Void> delete(@PathVariable Long id) {
        if (!posts.existsById(id)) return ResponseEntity.notFound().build();
        posts.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/comments")
    List<Comment> listComments(@PathVariable Long id) {
        return comments.findByPostIdOrderByCreatedAtAsc(id);
    }

    @PostMapping("/{id}/comments")
    ResponseEntity<Comment> addComment(@PathVariable Long id,
                                       @Valid @RequestBody CommentRequest req,
                                       @AuthenticationPrincipal String username) {
        if (username == null) return ResponseEntity.status(401).build();
        Post p = posts.findById(id).orElse(null);
        if (p == null) return ResponseEntity.notFound().build();
        AppUser author = users.findByUsername(username).orElseThrow();
        Comment c = comments.save(new Comment(p, author, req.body()));
        return ResponseEntity.created(URI.create("/api/posts/" + id + "/comments/" + c.getId())).body(c);
    }

    record PostRequest(@NotBlank String title, @NotBlank String body, Set<String> tags) {}
    record CommentRequest(@NotBlank String body) {}
}
