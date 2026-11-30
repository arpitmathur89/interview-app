package com.interview.app.spotify;

import jakarta.persistence.*;

import java.time.Instant;

/**
 * MODEL: one {@code User} = one row in the {@code users} table ({@code user} is reserved in H2).
 * <pre>
 *   CREATE TABLE users (
 *     id         BIGINT AUTO_INCREMENT PRIMARY KEY,
 *     name       VARCHAR(200) NOT NULL,
 *     email      VARCHAR(254) NOT NULL UNIQUE,
 *     created_at TIMESTAMP    NOT NULL
 *   );
 * </pre>
 * Email uniqueness is enforced by the DB constraint; a duplicate becomes 409 via {@code ApiExceptionHandler}.
 */
@Entity
@Table(name = "users", uniqueConstraints = @UniqueConstraint(name = "uk_users_email", columnNames = "email"))
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(nullable = false, length = 254)
    private String email;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected User() { }

    public User(String name, String email) {
        this.name = name;
        this.email = email;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getEmail() { return email; }
    public Instant getCreatedAt() { return createdAt; }
}
