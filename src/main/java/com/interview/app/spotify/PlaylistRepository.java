package com.interview.app.spotify;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

/** REPOSITORY: the only code that talks to the {@code playlists} table. */
public interface PlaylistRepository extends JpaRepository<Playlist, Long> {

    /**
     * Loads a playlist with a row lock ({@code SELECT ... FOR UPDATE}) held until the transaction ends.
     * Add/remove take this lock so concurrent changes to the same playlist can't compute the same position.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Playlist p where p.id = :id")
    Optional<Playlist> findByIdForUpdate(@Param("id") Long id);
}
