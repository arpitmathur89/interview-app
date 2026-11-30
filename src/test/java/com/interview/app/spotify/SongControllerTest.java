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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** MockMvc integration tests for {@code POST /api/songs}, against an in-memory H2 database. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class SongControllerTest {

    private static final String BASE = "/api/songs";

    @Autowired MockMvc mvc;
    @Autowired SongRepository songs;

    @BeforeEach
    void clean() {
        songs.deleteAllInBatch();
    }

    // ---------- 201 ----------

    @Test
    void createReturns201() throws Exception {
        create(body("Yesterday", "The Beatles", "125"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.title").value("Yesterday"))
                .andExpect(jsonPath("$.artist").value("The Beatles"))
                .andExpect(jsonPath("$.durationSeconds").value(125))
                .andExpect(jsonPath("$.createdAt").exists());
    }

    /** No uniqueness rule: the same title by the same artist can be created twice. */
    @Test
    void duplicateTitleAndArtistIsAllowed() throws Exception {
        create(body("Yesterday", "The Beatles", "125")).andExpect(status().isCreated());
        create(body("Yesterday", "The Beatles", "125")).andExpect(status().isCreated());
    }

    // ---------- 400 ----------

    @Test
    void malformedInputIs400() throws Exception {
        create("{not json").andExpect(status().isBadRequest());
        create(body("Yesterday", "The Beatles", "\"abc\"")).andExpect(status().isBadRequest());
    }

    // ---------- 422 ----------

    @Test
    void missingOrInvalidFieldsAre422() throws Exception {
        create("{}")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.details.title").exists())
                .andExpect(jsonPath("$.details.artist").exists())
                .andExpect(jsonPath("$.details.durationSeconds").exists());
        create(body("Yesterday", "The Beatles", "0"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.details.durationSeconds").exists());
    }

    // ---------- delete ----------

    @Test
    void deleteReturns204AndRemovesSong() throws Exception {
        String res = create(body("Yesterday", "The Beatles", "125"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(res, "$.id")).longValue();

        mvc.perform(delete(BASE + "/{id}", id)).andExpect(status().isNoContent());
        assertThat(songs.existsById(id)).isFalse();
        mvc.perform(delete(BASE + "/{id}", id)).andExpect(status().isNotFound());
    }

    @Test
    void deleteUnknownIdIs404() throws Exception {
        mvc.perform(delete(BASE + "/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Not found"));
    }

    @Test
    void deleteNonNumericIdIs400() throws Exception {
        mvc.perform(delete(BASE + "/abc")).andExpect(status().isBadRequest());
    }

    // ---------- helpers ----------

    private static String body(String title, String artist, String duration) {
        return "{\"title\":\"" + title + "\",\"artist\":\"" + artist + "\",\"durationSeconds\":" + duration + "}";
    }

    private ResultActions create(String json) throws Exception {
        return mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content(json));
    }
}
