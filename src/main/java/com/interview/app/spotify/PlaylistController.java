package com.interview.app.spotify;

import com.interview.app.spotify.PlaylistDtos.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/**
 * CONTROLLER: HTTP in/out only; delegates to {@link PlaylistService}.
 * <pre>
 *   POST   /api/users/{userId}/playlists                create playlist   201 | 400 | 404 | 422
 *   GET    /api/playlists/{playlistId}                  get with songs    200 | 400 | 404
 *   POST   /api/playlists/{playlistId}/songs            add song (end)    201 | 400 | 404 | 409 | 422
 *   PUT    /api/playlists/{playlistId}/songs/{songId}   move song         200 | 400 | 404 | 422
 *   DELETE /api/playlists/{playlistId}/songs/{songId}   remove song       204 | 400 | 404
 * </pre>
 */
@RestController
@RequestMapping("/api")
public class PlaylistController {

    private final PlaylistService service;

    public PlaylistController(PlaylistService service) {
        this.service = service;
    }

    @PostMapping("/users/{userId}/playlists")
    @ResponseStatus(HttpStatus.CREATED)
    public PlaylistResponse create(@PathVariable Long userId, @Valid @RequestBody CreatePlaylistRequest body) {
        return service.create(userId, body);
    }

    @GetMapping("/playlists/{playlistId}")
    public PlaylistDetailResponse get(@PathVariable Long playlistId) {
        return service.get(playlistId);
    }

    @PostMapping("/playlists/{playlistId}/songs")
    @ResponseStatus(HttpStatus.CREATED)
    public PlaylistSongResponse addSong(@PathVariable Long playlistId, @Valid @RequestBody AddSongRequest body) {
        return service.addSong(playlistId, body);
    }

    @PutMapping("/playlists/{playlistId}/songs/{songId}")
    public PlaylistSongResponse moveSong(@PathVariable Long playlistId, @PathVariable Long songId,
                                         @Valid @RequestBody MoveSongRequest body) {
        return service.moveSong(playlistId, songId, body);
    }

    @DeleteMapping("/playlists/{playlistId}/songs/{songId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeSong(@PathVariable Long playlistId, @PathVariable Long songId) {
        service.removeSong(playlistId, songId);
    }
}
