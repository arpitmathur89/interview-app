package com.interview.app.spotify;

import jakarta.persistence.*;

import java.time.Instant;

/**
 * MODEL: one {@code Song} = one row in the {@code songs} table.
 * <pre>
 *   CREATE TABLE songs (
 *     id               BIGINT AUTO_INCREMENT PRIMARY KEY,
 *     title            VARCHAR(200) NOT NULL,
 *     artist           VARCHAR(200) NOT NULL,
 *     duration_seconds INT          NOT NULL,
 *     created_at       TIMESTAMP    NOT NULL
 *   );
 * </pre>
 */
@Entity
@Table(name = "songs")
public class Song {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, length = 200)
    private String artist;

    /** Length of the song in whole seconds. */
    @Column(nullable = false)
    private Integer durationSeconds;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected Song() { }

    public Song(String title, String artist, Integer durationSeconds) {
        this.title = title;
        this.artist = artist;
        this.durationSeconds = durationSeconds;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public String getTitle() { return title; }
    public String getArtist() { return artist; }
    public Integer getDurationSeconds() { return durationSeconds; }
    public Instant getCreatedAt() { return createdAt; }
}
