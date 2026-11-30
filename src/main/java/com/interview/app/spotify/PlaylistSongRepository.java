package com.interview.app.spotify;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/** REPOSITORY: the only code that talks to the {@code playlist_songs} table. */
public interface PlaylistSongRepository extends JpaRepository<PlaylistSong, Long> {

    /** Highest position in the playlist, or 0 if it's empty. */
    @Query("select coalesce(max(ps.position), 0) from PlaylistSong ps where ps.playlist.id = :playlistId")
    int findMaxPosition(@Param("playlistId") Long playlistId);

    Optional<PlaylistSong> findByPlaylist_IdAndSong_Id(Long playlistId, Long songId);

    /** Ids of every playlist containing the song, ascending (so callers lock them in a consistent order). */
    @Query("select ps.playlist.id from PlaylistSong ps where ps.song.id = :songId order by ps.playlist.id")
    List<Long> findPlaylistIdsBySongId(@Param("songId") Long songId);

    /** The playlist's entries in order, with each song loaded in the same query (no N+1). */
    @Query("""
            select ps from PlaylistSong ps join fetch ps.song
            where ps.playlist.id = :playlistId order by ps.position asc
            """)
    List<PlaylistSong> findByPlaylist_IdOrderByPositionAsc(@Param("playlistId") Long playlistId);

    long countByPlaylist_Id(Long playlistId);

    /** Adds {@code delta} (+1 or -1) to every position in {@code [from, to]} of the playlist. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update PlaylistSong ps set ps.position = ps.position + :delta
            where ps.playlist.id = :playlistId and ps.position between :from and :to
            """)
    int shiftRange(@Param("playlistId") Long playlistId, @Param("from") int from, @Param("to") int to,
                   @Param("delta") int delta);

    /** Sets one entry's position directly (used after {@link #shiftRange} has cleared the persistence context). */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update PlaylistSong ps set ps.position = :position where ps.id = :id")
    int updatePosition(@Param("id") Long id, @Param("position") int position);

    /** Closes the gap left by a removed entry: every later song moves up one place. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update PlaylistSong ps set ps.position = ps.position - 1
            where ps.playlist.id = :playlistId and ps.position > :position
            """)
    int shiftUpAfter(@Param("playlistId") Long playlistId, @Param("position") int position);
}
