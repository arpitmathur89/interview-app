package com.interview.app.spotify;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** MockMvc integration tests for the playlist endpoints, against an in-memory H2 database. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class PlaylistControllerTest {

    @Autowired MockMvc mvc;
    @Autowired PlaylistSongRepository playlistSongs;
    @Autowired PlaylistRepository playlists;
    @Autowired SongRepository songs;
    @Autowired UserRepository users;

    private long userId;

    @BeforeEach
    void clean() throws Exception {
        playlistSongs.deleteAllInBatch();
        playlists.deleteAllInBatch();
        songs.deleteAllInBatch();
        users.deleteAllInBatch();
        userId = id(postJson("/api/users", "{\"name\":\"Jane\",\"email\":\"jane@example.com\"}"));
    }

    // ---------- create playlist ----------

    @Test
    void createPlaylistReturns201() throws Exception {
        createPlaylist(userId, "{\"name\":\"Road trip\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("Road trip"))
                .andExpect(jsonPath("$.userId").value(userId));
    }

    @Test
    void createPlaylistBlankNameIs422() throws Exception {
        createPlaylist(userId, "{\"name\":\"\"}")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.details.name").exists());
    }

    @Test
    void createPlaylistMalformedIs400() throws Exception {
        createPlaylist(userId, "{not json").andExpect(status().isBadRequest());
        postJson("/api/users/abc/playlists", "{\"name\":\"X\"}").andExpect(status().isBadRequest());
    }

    @Test
    void createPlaylistUnknownUserIs404() throws Exception {
        createPlaylist(999999, "{\"name\":\"X\"}").andExpect(status().isNotFound());
    }

    // ---------- get playlist ----------

    /** Songs come back ordered by position, including after a remove shifts them. */
    @Test
    void getPlaylistReturnsSongsInPositionOrder() throws Exception {
        long playlistId = playlist();
        long a = song("A"), b = song("B"), c = song("C");
        addSong(playlistId, c);
        addSong(playlistId, a);
        addSong(playlistId, b);
        mvc.perform(delete("/api/playlists/{p}/songs/{s}", playlistId, a)).andExpect(status().isNoContent());

        mvc.perform(get("/api/playlists/{p}", playlistId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(playlistId))
                .andExpect(jsonPath("$.name").value("Mix"))
                .andExpect(jsonPath("$.userId").value(userId))
                .andExpect(jsonPath("$.songs", hasSize(2)))
                .andExpect(jsonPath("$.songs[0].position").value(1))
                .andExpect(jsonPath("$.songs[0].songId").value(c))
                .andExpect(jsonPath("$.songs[0].title").value("C"))
                .andExpect(jsonPath("$.songs[0].artist").value("Artist"))
                .andExpect(jsonPath("$.songs[0].durationSeconds").value(100))
                .andExpect(jsonPath("$.songs[1].position").value(2))
                .andExpect(jsonPath("$.songs[1].songId").value(b));
    }

    @Test
    void getEmptyPlaylistHasNoSongs() throws Exception {
        mvc.perform(get("/api/playlists/{p}", playlist()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.songs", hasSize(0)));
    }

    @Test
    void getPlaylistUnknownIdIs404AndNonNumericIs400() throws Exception {
        mvc.perform(get("/api/playlists/999999")).andExpect(status().isNotFound());
        mvc.perform(get("/api/playlists/abc")).andExpect(status().isBadRequest());
    }

    // ---------- add song ----------

    /** Each added song goes to the end: positions 1, 2, 3. */
    @Test
    void addSongAppendsAtEnd() throws Exception {
        long playlistId = playlist();
        long a = song("A"), b = song("B"), c = song("C");
        addSong(playlistId, a).andExpect(status().isCreated())
                .andExpect(jsonPath("$.playlistId").value(playlistId))
                .andExpect(jsonPath("$.songId").value(a))
                .andExpect(jsonPath("$.position").value(1));
        addSong(playlistId, b).andExpect(jsonPath("$.position").value(2));
        addSong(playlistId, c).andExpect(jsonPath("$.position").value(3));
    }

    @Test
    void addSameSongTwiceIs409() throws Exception {
        long playlistId = playlist();
        long a = song("A");
        addSong(playlistId, a).andExpect(status().isCreated());
        addSong(playlistId, a).andExpect(status().isConflict());
    }

    @Test
    void addSongMissingSongIdIs422() throws Exception {
        postJson("/api/playlists/" + playlist() + "/songs", "{}")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.details.songId").exists());
    }

    @Test
    void addSongMalformedIs400() throws Exception {
        long playlistId = playlist();
        postJson("/api/playlists/" + playlistId + "/songs", "{not json").andExpect(status().isBadRequest());
        postJson("/api/playlists/" + playlistId + "/songs", "{\"songId\":\"abc\"}").andExpect(status().isBadRequest());
        postJson("/api/playlists/abc/songs", "{\"songId\":1}").andExpect(status().isBadRequest());
    }

    @Test
    void addSongUnknownPlaylistOrSongIs404() throws Exception {
        addSong(999999, song("A")).andExpect(status().isNotFound());
        addSong(playlist(), 999999).andExpect(status().isNotFound());
    }

    // ---------- remove song ----------

    /** Removing the middle song shifts the later one up: [A, B, C] -> [A, C] at positions 1, 2. */
    @Test
    void removeSongShiftsLaterSongsUp() throws Exception {
        long playlistId = playlist();
        long a = song("A"), b = song("B"), c = song("C");
        addSong(playlistId, a);
        addSong(playlistId, b);
        addSong(playlistId, c);

        mvc.perform(delete("/api/playlists/{p}/songs/{s}", playlistId, b)).andExpect(status().isNoContent());

        List<PlaylistSong> left = playlistSongs.findByPlaylist_IdOrderByPositionAsc(playlistId);
        assertThat(left).extracting(ps -> ps.getSong().getId()).containsExactly(a, c);
        assertThat(left).extracting(PlaylistSong::getPosition).containsExactly(1, 2);

        addSong(playlistId, b).andExpect(jsonPath("$.position").value(3));
    }

    /**
     * Deleting a song removes it from every playlist it's in, and later songs move up:
     * mix [A, B, C] -> [A, C], other [B, A] -> [A].
     */
    @Test
    void deletingSongRemovesItFromPlaylists() throws Exception {
        long mix = playlist(), other = playlist();
        long a = song("A"), b = song("B"), c = song("C");
        addSong(mix, a);
        addSong(mix, b);
        addSong(mix, c);
        addSong(other, b);
        addSong(other, a);

        mvc.perform(delete("/api/songs/{id}", b)).andExpect(status().isNoContent());

        mvc.perform(get("/api/playlists/{p}", mix))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.songs", hasSize(2)))
                .andExpect(jsonPath("$.songs[0].songId").value(a))
                .andExpect(jsonPath("$.songs[0].position").value(1))
                .andExpect(jsonPath("$.songs[1].songId").value(c))
                .andExpect(jsonPath("$.songs[1].position").value(2));
        mvc.perform(get("/api/playlists/{p}", other))
                .andExpect(jsonPath("$.songs", hasSize(1)))
                .andExpect(jsonPath("$.songs[0].songId").value(a))
                .andExpect(jsonPath("$.songs[0].position").value(1));
    }

    @Test
    void removeSongNotInPlaylistIs404() throws Exception {
        long playlistId = playlist();
        mvc.perform(delete("/api/playlists/{p}/songs/{s}", playlistId, song("A"))).andExpect(status().isNotFound());
        mvc.perform(delete("/api/playlists/999999/songs/1")).andExpect(status().isNotFound());
    }

    @Test
    void removeSongNonNumericIdIs400() throws Exception {
        mvc.perform(delete("/api/playlists/abc/songs/1")).andExpect(status().isBadRequest());
    }

    // ---------- move song ----------

    /** Moving down: [A, B, C, D] move A to 3 -> [B, C, A, D]. */
    @Test
    void moveSongDownShiftsSongsInBetweenUp() throws Exception {
        long playlistId = playlist();
        long a = song("A"), b = song("B"), c = song("C"), d = song("D");
        for (long s : new long[]{a, b, c, d}) addSong(playlistId, s);

        moveSong(playlistId, a, "{\"position\":3}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.playlistId").value(playlistId))
                .andExpect(jsonPath("$.songId").value(a))
                .andExpect(jsonPath("$.position").value(3));

        assertOrder(playlistId, b, c, a, d);
    }

    /** Moving up: [A, B, C, D] move D to 2 -> [A, D, B, C]. */
    @Test
    void moveSongUpShiftsSongsInBetweenDown() throws Exception {
        long playlistId = playlist();
        long a = song("A"), b = song("B"), c = song("C"), d = song("D");
        for (long s : new long[]{a, b, c, d}) addSong(playlistId, s);

        moveSong(playlistId, d, "{\"position\":2}").andExpect(status().isOk());

        assertOrder(playlistId, a, d, b, c);
    }

    /** Moving to the first and last positions, and to its current position (no-op). */
    @Test
    void moveSongToEdgesAndSamePosition() throws Exception {
        long playlistId = playlist();
        long a = song("A"), b = song("B"), c = song("C");
        for (long s : new long[]{a, b, c}) addSong(playlistId, s);

        moveSong(playlistId, c, "{\"position\":1}").andExpect(status().isOk());
        assertOrder(playlistId, c, a, b);
        moveSong(playlistId, c, "{\"position\":3}").andExpect(status().isOk());
        assertOrder(playlistId, a, b, c);
        moveSong(playlistId, b, "{\"position\":2}").andExpect(status().isOk());
        assertOrder(playlistId, a, b, c);
    }

    /** Positions outside 1..n are 400 and change nothing. */
    @Test
    void moveSongOutOfRangeIs400() throws Exception {
        long playlistId = playlist();
        long a = song("A"), b = song("B");
        addSong(playlistId, a);
        addSong(playlistId, b);

        for (String pos : new String[]{"0", "-1", "3"}) {
            moveSong(playlistId, a, "{\"position\":" + pos + "}")
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value("Position must be between 1 and 2"));
        }
        assertOrder(playlistId, a, b);
    }

    @Test
    void moveSongMalformedIs400() throws Exception {
        long playlistId = playlist();
        long a = song("A");
        addSong(playlistId, a);
        moveSong(playlistId, a, "{not json").andExpect(status().isBadRequest());
        moveSong(playlistId, a, "{\"position\":\"abc\"}").andExpect(status().isBadRequest());
        mvc.perform(put("/api/playlists/abc/songs/1").contentType(MediaType.APPLICATION_JSON)
                .content("{\"position\":1}")).andExpect(status().isBadRequest());
    }

    @Test
    void moveSongMissingPositionIs422() throws Exception {
        long playlistId = playlist();
        long a = song("A");
        addSong(playlistId, a);
        moveSong(playlistId, a, "{}")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.details.position").exists());
    }

    @Test
    void moveSongNotInPlaylistIs404() throws Exception {
        long playlistId = playlist();
        addSong(playlistId, song("A"));
        moveSong(playlistId, song("B"), "{\"position\":1}").andExpect(status().isNotFound());
        moveSong(999999, song("C"), "{\"position\":1}").andExpect(status().isNotFound());
    }

    // ---------- helpers ----------

    private ResultActions moveSong(long playlistId, long songId, String json) throws Exception {
        return mvc.perform(put("/api/playlists/{p}/songs/{s}", playlistId, songId)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    /** The playlist's songs, read back from the DB, are exactly {@code songIds} at positions 1..n. */
    private void assertOrder(long playlistId, long... songIds) {
        List<PlaylistSong> entries = playlistSongs.findByPlaylist_IdOrderByPositionAsc(playlistId);
        assertThat(entries).extracting(ps -> ps.getSong().getId())
                .containsExactly(java.util.Arrays.stream(songIds).boxed().toArray(Long[]::new));
        assertThat(entries).extracting(PlaylistSong::getPosition)
                .containsExactly(java.util.stream.IntStream.rangeClosed(1, songIds.length).boxed().toArray(Integer[]::new));
    }

    private ResultActions postJson(String url, String json) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions createPlaylist(long userId, String json) throws Exception {
        return postJson("/api/users/" + userId + "/playlists", json);
    }

    private ResultActions addSong(long playlistId, long songId) throws Exception {
        return postJson("/api/playlists/" + playlistId + "/songs", "{\"songId\":" + songId + "}");
    }

    private long playlist() throws Exception {
        return id(createPlaylist(userId, "{\"name\":\"Mix\"}"));
    }

    private long song(String title) throws Exception {
        return id(postJson("/api/songs",
                "{\"title\":\"" + title + "\",\"artist\":\"Artist\",\"durationSeconds\":100}"));
    }

    private static long id(ResultActions result) throws Exception {
        String res = result.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(res, "$.id")).longValue();
    }
}
