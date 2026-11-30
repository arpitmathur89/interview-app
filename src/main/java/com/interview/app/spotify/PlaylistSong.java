package com.interview.app.spotify;

import jakarta.persistence.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

/**
 * MODEL: one song's place in one playlist ({@code playlist_songs} table).
 * <pre>
 *   CREATE TABLE playlist_songs (
 *     id          BIGINT AUTO_INCREMENT PRIMARY KEY,
 *     playlist_id BIGINT NOT NULL REFERENCES playlists(id) ON DELETE CASCADE,
 *     song_id     BIGINT NOT NULL REFERENCES songs(id)     ON DELETE CASCADE,
 *     position    INT    NOT NULL,
 *     UNIQUE (playlist_id, song_id)
 *   );
 * </pre>
 * A song can be in a playlist at most once; adding it again hits the unique constraint (409).
 * Positions are 1-based and kept contiguous by {@link PlaylistService}.
 */
@Entity
@Table(name = "playlist_songs", uniqueConstraints = @UniqueConstraint(
        name = "uk_playlist_songs_playlist_song", columnNames = {"playlist_id", "song_id"}))
public class PlaylistSong {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** {@code @OnDelete(CASCADE)}: deleting a playlist deletes its entries. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "playlist_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Playlist playlist;

    /** {@code @OnDelete(CASCADE)}: deleting a song removes it from every playlist. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "song_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Song song;

    @Column(nullable = false)
    private int position;

    protected PlaylistSong() { }

    public PlaylistSong(Playlist playlist, Song song, int position) {
        this.playlist = playlist;
        this.song = song;
        this.position = position;
    }

    public Long getId() { return id; }
    public Playlist getPlaylist() { return playlist; }
    public Song getSong() { return song; }
    public int getPosition() { return position; }
}
