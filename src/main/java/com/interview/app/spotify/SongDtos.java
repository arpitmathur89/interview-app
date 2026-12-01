package com.interview.app.spotify;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.Instant;

/** DTOs for {@code /api/songs}. A non-numeric {@code durationSeconds} fails parsing; both parsing and validation failures are 400. */
public final class SongDtos {

    private SongDtos() { }

    /** Body of {@code POST /api/songs}, e.g. {@code {"title":"Yesterday","artist":"The Beatles","durationSeconds":125}}. */
    public record CreateSongRequest(
            @NotBlank @Size(max = 200) String title,
            @NotBlank @Size(max = 200) String artist,
            @NotNull @Positive Integer durationSeconds) { }

    public record SongResponse(Long id, String title, String artist, Integer durationSeconds, Instant createdAt) {

        public static SongResponse from(Song s) {
            return new SongResponse(s.getId(), s.getTitle(), s.getArtist(), s.getDurationSeconds(), s.getCreatedAt());
        }
    }
}
