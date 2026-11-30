package com.interview.app.spotify;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** MockMvc integration tests for {@code POST /api/users}, against an in-memory H2 database. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class UserControllerTest {

    private static final String BASE = "/api/users";

    @Autowired MockMvc mvc;
    @Autowired UserRepository users;

    @BeforeEach
    void clean() {
        users.deleteAllInBatch();
    }

    // ---------- 201 ----------

    @Test
    void createReturns201() throws Exception {
        create(body("Jane Doe", "Jane@Example.com"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("Jane Doe"))
                .andExpect(jsonPath("$.email").value("jane@example.com"))
                .andExpect(jsonPath("$.createdAt").exists());
    }

    // ---------- 409 ----------

    /** Same email (case-insensitive) is rejected by the unique constraint. */
    @Test
    void duplicateEmailIs409() throws Exception {
        create(body("Jane", "jane@example.com")).andExpect(status().isCreated());
        create(body("Other Jane", "JANE@example.com"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("Conflict"));
    }

    // ---------- 400 ----------

    @Test
    void malformedJsonIs400() throws Exception {
        create("{not json").andExpect(status().isBadRequest());
        create("{\"name\":[1,2],\"email\":\"a@example.com\"}").andExpect(status().isBadRequest());
    }

    // ---------- 422 ----------

    @Test
    void missingOrInvalidFieldsAre422() throws Exception {
        create("{}")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.details.name").exists())
                .andExpect(jsonPath("$.details.email").exists());
        create(body("Jane", "not-an-email"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.details.email").exists());
    }

    // ---------- helpers ----------

    private static String body(String name, String email) {
        return "{\"name\":\"" + name + "\",\"email\":\"" + email + "\"}";
    }

    private ResultActions create(String json) throws Exception {
        return mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content(json));
    }
}
