package com.interview.app.spotify;

import org.springframework.data.jpa.repository.JpaRepository;

/** REPOSITORY: the only code that talks to the {@code songs} table. */
public interface SongRepository extends JpaRepository<Song, Long> {
}
