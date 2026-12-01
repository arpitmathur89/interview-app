package com.interview.app.poll;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** MockMvc integration tests for {@code GET} and {@code POST /api/vote/{token}}, against an in-memory H2 database. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class VoteControllerTest {

    private static final String BASE = "/api/vote";

    @Autowired MockMvc mvc;
    @Autowired PollRepository polls;
    @Autowired OptionRepository options;
    @Autowired VoteLinkRepository links;
    @Autowired ResultRepository results;

    @BeforeEach
    void clean() {
        results.deleteAllInBatch();
        links.deleteAllInBatch();
        options.deleteAllInBatch();
        polls.deleteAllInBatch();
    }

    // ---------- happy path ----------

    @Test
    void tokenReturnsQuestionAndOptionsInOrder() throws Exception {
        String token = createPollAndLink("Lunch?", "[\"Pizza\",\"Sushi\",\"Tacos\"]");

        mvc.perform(get(BASE + "/{token}", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.question").value("Lunch?"))
                .andExpect(jsonPath("$.options", hasSize(3)))
                .andExpect(jsonPath("$.options[0].id").isNumber())
                .andExpect(jsonPath("$.options[*].text", contains("Pizza", "Sushi", "Tacos")))
                .andExpect(jsonPath("$.hasVoted").value(false));
    }

    /** A token only shows its own poll, not another poll's options. */
    @Test
    void tokenIsScopedToItsPoll() throws Exception {
        createPollAndLink("Lunch?", "[\"Pizza\",\"Sushi\"]");
        String token = createPollAndLink("Dinner?", "[\"Curry\",\"Pasta\"]");

        mvc.perform(get(BASE + "/{token}", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.question").value("Dinner?"))
                .andExpect(jsonPath("$.options[*].text", contains("Curry", "Pasta")));
    }

    // ---------- unknown token (404) ----------

    @Test
    void unknownTokenIs404() throws Exception {
        mvc.perform(get(BASE + "/00000000-0000-0000-0000-000000000000"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Not found"));
        mvc.perform(get(BASE + "/not-a-token"))
                .andExpect(status().isNotFound());
    }

    // ========== POST /api/vote/{token} ==========

    @Test
    void voteReturns201AndMarksLinkUsed() throws Exception {
        String token = createPollAndLink("Lunch?", "[\"Pizza\",\"Sushi\"]");
        long sushi = optionId(token, 1);

        vote(token, "{\"optionId\":" + sushi + "}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.optionId").value(sushi))
                .andExpect(jsonPath("$.optionText").value("Sushi"));

        mvc.perform(get(BASE + "/{token}", token)).andExpect(jsonPath("$.hasVoted").value(true));
        assertThat(results.count()).isEqualTo(1);
        assertThat(results.findAll().get(0).getSelectedOption().getId()).isEqualTo(sushi);
    }

    /** Second vote on the same link is 409, for the same option or a different one; only the first is kept. */
    @Test
    void secondVoteOnSameTokenIs409() throws Exception {
        String token = createPollAndLink("Lunch?", "[\"Pizza\",\"Sushi\"]");
        long pizza = optionId(token, 0);
        long sushi = optionId(token, 1);

        vote(token, "{\"optionId\":" + pizza + "}").andExpect(status().isCreated());
        vote(token, "{\"optionId\":" + pizza + "}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("Conflict"));
        vote(token, "{\"optionId\":" + sushi + "}").andExpect(status().isConflict());

        assertThat(results.count()).isEqualTo(1);
    }

    /**
     * The guarantee lives in the database, not the service: a second result row for the same link is rejected
     * even when written straight through the repository with a different option.
     */
    @Test
    void databaseRejectsSecondResultForSameLink() throws Exception {
        String token = createPollAndLink("Lunch?", "[\"Pizza\",\"Sushi\"]");
        vote(token, "{\"optionId\":" + optionId(token, 0) + "}").andExpect(status().isCreated());

        VoteLink link = links.findByToken(token).orElseThrow();
        Option sushi = options.findById(optionId(token, 1)).orElseThrow();
        Poll poll = polls.findById(sushi.getPoll().getId()).orElseThrow();

        assertThatThrownBy(() -> results.saveAndFlush(new Result(poll, link, sushi)))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(results.count()).isEqualTo(1);
    }

    @Test
    void voteUnknownTokenIs404() throws Exception {
        vote("00000000-0000-0000-0000-000000000000", "{\"optionId\":1}")
                .andExpect(status().isNotFound());
        assertThat(results.count()).isZero();
    }

    /** An option id that doesn't exist, or that belongs to another poll, is 404 and doesn't use up the link. */
    @Test
    void invalidOptionIs404AndLinkStaysUnused() throws Exception {
        String otherToken = createPollAndLink("Dinner?", "[\"Curry\",\"Pasta\"]");
        long otherPollOption = optionId(otherToken, 0);
        String token = createPollAndLink("Lunch?", "[\"Pizza\",\"Sushi\"]");

        vote(token, "{\"optionId\":999999}").andExpect(status().isNotFound());
        vote(token, "{\"optionId\":" + otherPollOption + "}").andExpect(status().isNotFound());

        mvc.perform(get(BASE + "/{token}", token)).andExpect(jsonPath("$.hasVoted").value(false));
        assertThat(results.count()).isZero();
        vote(token, "{\"optionId\":" + optionId(token, 0) + "}").andExpect(status().isCreated());
    }

    @Test
    void missingOptionIdIs400() throws Exception {
        String token = createPollAndLink("Lunch?", "[\"Pizza\",\"Sushi\"]");
        vote(token, "{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.optionId").exists());
    }

    @Test
    void voteMalformedInputIs400() throws Exception {
        String token = createPollAndLink("Lunch?", "[\"Pizza\",\"Sushi\"]");
        vote(token, "{not json").andExpect(status().isBadRequest());
        vote(token, "{\"optionId\":\"abc\"}").andExpect(status().isBadRequest());
        assertThat(results.count()).isZero();
    }

    // ---------- helpers ----------

    private ResultActions vote(String token, String json) throws Exception {
        return mvc.perform(post(BASE + "/{token}", token).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    /** Id of the option at {@code index} on the token's vote page. */
    private long optionId(String token, int index) throws Exception {
        String page = mvc.perform(get(BASE + "/{token}", token))
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(page, "$.options[" + index + "].id")).longValue();
    }

    /** Creates a poll through the API, then one link for it, and returns that link's token. */
    private String createPollAndLink(String question, String optionsJson) throws Exception {
        String poll = mvc.perform(post("/api/polls").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"" + question + "\",\"options\":" + optionsJson + "}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long pollId = ((Number) JsonPath.read(poll, "$.id")).longValue();

        String created = mvc.perform(post("/api/polls/{pollId}/links", pollId)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"count\":1}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(created, "$[0].token");
    }
}
