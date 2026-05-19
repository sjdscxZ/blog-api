package com.sjdscxz.blogapi;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "users", indexes = @Index(name = "idx_users_username", columnList = "username", unique = true))
class AppUser {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;

    @NotBlank @Size(max = 60) @Column(nullable = false, unique = true, length = 60)
    String username;

    @NotBlank @Column(nullable = false, length = 200)
    String passwordHash;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "user_roles", joinColumns = @JoinColumn(name = "user_id"))
    @Column(name = "role")
    Set<String> roles = new HashSet<>();

    protected AppUser() {}

    AppUser(String username, String passwordHash, Set<String> roles) {
        this.username = username; this.passwordHash = passwordHash; this.roles = roles;
    }

    public Long getId() { return id; }
    public String getUsername() { return username; }
    public String getPasswordHash() { return passwordHash; }
    public Set<String> getRoles() { return roles; }
}

@Entity
@Table(name = "posts", indexes = {
        @Index(name = "idx_posts_author", columnList = "author_id"),
        @Index(name = "idx_posts_created", columnList = "createdAt")
})
@EntityListeners(AuditingEntityListener.class)
class Post {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;

    @NotBlank @Size(max = 200) @Column(nullable = false, length = 200)
    String title;

    @NotBlank @Column(nullable = false, columnDefinition = "TEXT")
    String body;

    @ManyToOne(optional = false) @JoinColumn(name = "author_id")
    AppUser author;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "post_tags", joinColumns = @JoinColumn(name = "post_id"))
    @Column(name = "tag", length = 40)
    Set<String> tags = new HashSet<>();

    @CreatedDate @Column(updatable = false) Instant createdAt;
    @LastModifiedDate Instant updatedAt;

    protected Post() {}
    Post(String title, String body, AppUser author, Set<String> tags) {
        this.title = title; this.body = body; this.author = author; this.tags = tags;
    }

    public Long getId() { return id; }
    public String getTitle() { return title; }
    public String getBody() { return body; }
    public AppUser getAuthor() { return author; }
    public Set<String> getTags() { return tags; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setTitle(String title) { this.title = title; }
    public void setBody(String body) { this.body = body; }
    public void setTags(Set<String> tags) { this.tags = tags; }
}

@Entity
@Table(name = "comments", indexes = @Index(name = "idx_comments_post", columnList = "post_id"))
@EntityListeners(AuditingEntityListener.class)
class Comment {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;

    @ManyToOne(optional = false) @JoinColumn(name = "post_id")
    Post post;

    @ManyToOne(optional = false) @JoinColumn(name = "author_id")
    AppUser author;

    @NotBlank @Size(max = 2000) @Column(nullable = false, length = 2000)
    String body;

    @CreatedDate @Column(updatable = false) Instant createdAt;

    protected Comment() {}
    Comment(Post post, AppUser author, String body) {
        this.post = post; this.author = author; this.body = body;
    }

    public Long getId() { return id; }
    public String getBody() { return body; }
    public Instant getCreatedAt() { return createdAt; }
    public Long getPostId() { return post != null ? post.getId() : null; }
    public String getAuthorUsername() { return author != null ? author.getUsername() : null; }
}
