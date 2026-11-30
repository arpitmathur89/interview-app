package com.interview.app.spotify;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** DTOs for playlists. The owner comes from the URL, not the body, so clients can't create playlists for others via JSON. */
public final class PlaylistDtos {

    private PlaylistDtos() { }

    /** Body of {@code POST /api/users/{userId}/playlists}, e.g. {@code {"name":"Road trip"}}. */
    public record CreatePlaylistRequest(@NotBlank @Size(max = 200) String name) { }

    /** Body of {@code POST /api/playlists/{playlistId}/songs}, e.g. {@code {"songId":1}}. */
    public record AddSongRequest(@NotNull Long songId) { }

    /**
     * Body of {@code PUT /api/playlists/{playlistId}/songs/{songId}}, e.g. {@code {"position":1}}.
     * The range (1..number of songs) depends on the playlist, so the service checks it (400), not Bean Validation.
     */
    public record MoveSongRequest(@NotNull Integer position) { }

    public record PlaylistResponse(Long id, String name, Long userId) {

        public static PlaylistResponse from(Playlist p) {
            return new PlaylistResponse(p.getId(), p.getName(), p.getUser().getId());
        }
    }

    /** What {@code GET /api/playlists/{playlistId}} returns: the playlist plus its songs ordered by position. */
    public record PlaylistDetailResponse(Long id, String name, Long userId, List<PlaylistEntry> songs) {

        public static PlaylistDetailResponse from(Playlist p, List<PlaylistSong> entries) {
            return new PlaylistDetailResponse(p.getId(), p.getName(), p.getUser().getId(),
                    entries.stream().map(PlaylistEntry::from).toList());
        }
    }

    /** One song inside {@link PlaylistDetailResponse}. */
    public record PlaylistEntry(int position, Long songId, String title, String artist, Integer durationSeconds) {

        public static PlaylistEntry from(PlaylistSong ps) {
            Song s = ps.getSong();
            return new PlaylistEntry(ps.getPosition(), s.getId(), s.getTitle(), s.getArtist(), s.getDurationSeconds());
        }
    }

    public record PlaylistSongResponse(Long playlistId, Long songId, int position) {

        public static PlaylistSongResponse from(PlaylistSong ps) {
            return new PlaylistSongResponse(ps.getPlaylist().getId(), ps.getSong().getId(), ps.getPosition());
        }
    }
}
