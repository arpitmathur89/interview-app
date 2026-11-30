package com.interview.app.spotify;

import com.interview.app.exception.NotFoundException;
import com.interview.app.spotify.SongDtos.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** SERVICE: business rules and transaction boundaries for songs. */
@Service
public class SongService {

    private final SongRepository songs;
    private final PlaylistRepository playlists;
    private final PlaylistSongRepository playlistSongs;

    public SongService(SongRepository songs, PlaylistRepository playlists, PlaylistSongRepository playlistSongs) {
        this.songs = songs;
        this.playlists = playlists;
        this.playlistSongs = playlistSongs;
    }

    /** Creates a song. Duplicate title + artist pairs are allowed. */
    @Transactional
    public SongResponse create(CreateSongRequest req) {
        Song saved = songs.saveAndFlush(new Song(req.title().trim(), req.artist().trim(), req.durationSeconds()));
        return SongResponse.from(saved);
    }

    /**
     * Deletes a song; 404 if missing. The song is first removed from every playlist that contains it, and the
     * later songs in each playlist move up, so positions stay 1..n (the DB cascade alone would leave gaps).
     * Each playlist is locked like {@link PlaylistService#removeSong}, in ascending id order to avoid deadlocks.
     */
    @Transactional
    public void delete(Long id) {
        if (!songs.existsById(id)) {
            throw new NotFoundException("Song " + id + " not found");
        }
        for (Long playlistId : playlistSongs.findPlaylistIdsBySongId(id)) {
            playlists.findByIdForUpdate(playlistId);
            playlistSongs.findByPlaylist_IdAndSong_Id(playlistId, id).ifPresent(entry -> {
                playlistSongs.delete(entry);
                playlistSongs.shiftUpAfter(playlistId, entry.getPosition());
            });
        }
        songs.deleteById(id);
    }
}
