package com.interview.app.spotify;

import jakarta.persistence.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

/**
 * MODEL: one {@code Playlist} = one row in the {@code playlists} table.
 * <pre>
 *   CREATE TABLE playlists (
 *     id      BIGINT AUTO_INCREMENT PRIMARY KEY,
 *     name    VARCHAR(200) NOT NULL,
 *     user_id BIGINT       NOT NULL REFERENCES users(id) ON DELETE CASCADE
 *   );
 * </pre>
 */
@Entity
@Table(name = "playlists")
public class Playlist {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String name;

    /** Owner (FK {@code user_id}). {@code @OnDelete(CASCADE)}: a playlist has no meaning without its user. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private User user;

    protected Playlist() { }

    public Playlist(String name, User user) {
        this.name = name;
        this.user = user;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public User getUser() { return user; }
}
