package com.interview.app.spotify;

import com.interview.app.exception.BadRequestException;
import com.interview.app.exception.NotFoundException;
import com.interview.app.spotify.PlaylistDtos.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** SERVICE: business rules and transaction boundaries for playlists and their songs. */
@Service
public class PlaylistService {

    private final PlaylistRepository playlists;
    private final PlaylistSongRepository playlistSongs;
    private final UserRepository users;
    private final SongRepository songs;

    public PlaylistService(PlaylistRepository playlists, PlaylistSongRepository playlistSongs,
                           UserRepository users, SongRepository songs) {
        this.playlists = playlists;
        this.playlistSongs = playlistSongs;
        this.users = users;
        this.songs = songs;
    }

    /** Creates a playlist owned by {@code userId}; 404 if the user doesn't exist. */
    @Transactional
    public PlaylistResponse create(Long userId, CreatePlaylistRequest req) {
        User user = users.findById(userId)
                .orElseThrow(() -> new NotFoundException("User " + userId + " not found"));
        return PlaylistResponse.from(playlists.saveAndFlush(new Playlist(req.name().trim(), user)));
    }

    /**
     * The playlist with its songs ordered by position; 404 if it doesn't exist. Mapping happens inside this
     * read-only transaction so no lazy association is touched after it closes.
     */
    @Transactional(readOnly = true)
    public PlaylistDetailResponse get(Long playlistId) {
        Playlist playlist = playlists.findById(playlistId)
                .orElseThrow(() -> new NotFoundException("Playlist " + playlistId + " not found"));
        return PlaylistDetailResponse.from(playlist, playlistSongs.findByPlaylist_IdOrderByPositionAsc(playlistId));
    }

    /**
     * Appends a song at the end (max position + 1). 404 if the playlist or song doesn't exist;
     * 409 (unique constraint) if the song is already in the playlist.
     */
    @Transactional
    public PlaylistSongResponse addSong(Long playlistId, AddSongRequest req) {
        Playlist playlist = lockPlaylist(playlistId);
        Song song = songs.findById(req.songId())
                .orElseThrow(() -> new NotFoundException("Song " + req.songId() + " not found"));
        int position = playlistSongs.findMaxPosition(playlistId) + 1;
        return PlaylistSongResponse.from(playlistSongs.saveAndFlush(new PlaylistSong(playlist, song, position)));
    }

    /**
     * Moves a song to {@code position} (1..n) and shifts the songs in between, all in one transaction with the
     * playlist locked. Moving down (2 -> 4): songs at 3..4 move up one. Moving up (4 -> 2): songs at 2..3 move
     * down one. 404 if the playlist doesn't exist or the song isn't in it; 400 if the position is out of range.
     */
    @Transactional
    public PlaylistSongResponse moveSong(Long playlistId, Long songId, MoveSongRequest req) {
        lockPlaylist(playlistId);
        PlaylistSong entry = playlistSongs.findByPlaylist_IdAndSong_Id(playlistId, songId)
                .orElseThrow(() -> new NotFoundException(
                        "Song " + songId + " is not in playlist " + playlistId));
        long size = playlistSongs.countByPlaylist_Id(playlistId);
        int to = req.position();
        if (to < 1 || to > size) {
            throw new BadRequestException("Position must be between 1 and " + size);
        }
        int from = entry.getPosition();
        if (to < from) {
            playlistSongs.shiftRange(playlistId, to, from - 1, +1);
        } else if (to > from) {
            playlistSongs.shiftRange(playlistId, from + 1, to, -1);
        }
        playlistSongs.updatePosition(entry.getId(), to);
        return new PlaylistSongResponse(playlistId, songId, to);
    }

    /** Removes a song and shifts later songs up so positions stay 1..n. 404 if the song isn't in the playlist. */
    @Transactional
    public void removeSong(Long playlistId, Long songId) {
        lockPlaylist(playlistId);
        PlaylistSong entry = playlistSongs.findByPlaylist_IdAndSong_Id(playlistId, songId)
                .orElseThrow(() -> new NotFoundException(
                        "Song " + songId + " is not in playlist " + playlistId));
        int position = entry.getPosition();
        playlistSongs.delete(entry);
        playlistSongs.shiftUpAfter(playlistId, position);
    }

    private Playlist lockPlaylist(Long playlistId) {
        return playlists.findByIdForUpdate(playlistId)
                .orElseThrow(() -> new NotFoundException("Playlist " + playlistId + " not found"));
    }
}
