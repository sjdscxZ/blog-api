package com.sjdscxz.blogapi;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

interface UserRepository extends JpaRepository<AppUser, Long> {
    Optional<AppUser> findByUsername(String username);
    boolean existsByUsername(String username);
}

interface PostRepository extends JpaRepository<Post, Long> {
    Page<Post> findByAuthorUsername(String username, Pageable pageable);

    @Query("""
            select p from Post p
            where lower(p.title) like lower(concat('%', :q, '%'))
               or lower(p.body)  like lower(concat('%', :q, '%'))
            """)
    Page<Post> search(@Param("q") String q, Pageable pageable);
}

interface CommentRepository extends JpaRepository<Comment, Long> {
    List<Comment> findByPostIdOrderByCreatedAtAsc(Long postId);
}
