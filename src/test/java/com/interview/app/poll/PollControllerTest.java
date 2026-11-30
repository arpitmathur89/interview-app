package com.interview.app.poll;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** MockMvc integration tests for {@code /api/polls}, against an in-memory H2 database. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class PollControllerTest {

    private static final String BASE = "/api/polls";

    @Autowired MockMvc mvc;
    @Autowired PollRepository polls;
    @Autowired OptionRepository options;
    @Autowired VoteLinkRepository voteLinks;
    @Autowired VoteRepository votes;

    @BeforeEach
    void clean() {
        votes.deleteAllInBatch();
        voteLinks.deleteAllInBatch();
        options.deleteAllInBatch();
        polls.deleteAllInBatch();
    }

    // ---------- happy path ----------

    /** Returns 201 with Location, the trimmed question and options in request order, and saves both tables. */
    @Test
    void createPoll() throws Exception {
        post("{\"question\":\"  Favourite language?  \",\"options\":[\"Java\",\" Kotlin \",\"Go\"]}")
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", startsWith(BASE + "/")))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.question").value("Favourite language?"))
                .andExpect(jsonPath("$.options", hasSize(3)))
                .andExpect(jsonPath("$.options[*].text", contains("Java", "Kotlin", "Go")))
                .andExpect(jsonPath("$.options[0].id").isNumber());

        assertEquals(1, polls.count());
        assertEquals(3, options.count());
    }

    /** Client-sent ids are ignored. */
    @Test
    void clientCannotSetId() throws Exception {
        post("{\"id\":424242,\"question\":\"Q?\",\"options\":[\"A\",\"B\"]}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(not(424242)));
    }

    // ---------- field validation (422) ----------

    @Test
    void missingFieldsAre422() throws Exception {
        post("{}")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.details.question").exists())
                .andExpect(jsonPath("$.details.options").exists());
    }

    @Test
    void invalidOptionsAre422() throws Exception {
        post("{\"question\":\"Q?\",\"options\":[\"Only one\"]}")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.details.options").exists());
        post("{\"question\":\"   \",\"options\":[\"A\",\"\"]}")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.details.question").exists())
                .andExpect(jsonPath("$.details['options[1]']").exists());
        assertEquals(0, polls.count());
    }

    // ---------- malformed input (400) ----------

    @Test
    void malformedInputIs400() throws Exception {
        post("{not json").andExpect(status().isBadRequest());
        post("{\"question\":\"Q?\",\"options\":\"not-a-list\"}").andExpect(status().isBadRequest());
    }

    // ---------- duplicate (409) ----------

    /** Duplicate options (after trimming) are rejected and nothing is saved: the poll insert rolls back too. */
    @Test
    void duplicateOptionsAre409() throws Exception {
        post("{\"question\":\"Q?\",\"options\":[\"Yes\",\" Yes \"]}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("Conflict"));
        assertEquals(0, polls.count());
        assertEquals(0, options.count());
    }

    // ========== POST /api/polls/{pollId}/links ==========

    /** Returns exactly {@code count} distinct UUID tokens and saves one row per token. */
    @Test
    void generateLinksReturnsCountUniqueTokens() throws Exception {
        long pollId = createPoll("Q?");
        String res = generate(pollId, "{\"count\":5}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.pollId").value(pollId))
                .andExpect(jsonPath("$.tokens", hasSize(5)))
                .andReturn().getResponse().getContentAsString();

        List<String> tokens = JsonPath.read(res, "$.tokens");
        tokens.forEach(UUID::fromString); // each one is a valid UUID
        assertEquals(5, new HashSet<>(tokens).size());
        assertEquals(5, voteLinks.count());
    }

    /** A second call adds new tokens that don't repeat the first batch. */
    @Test
    void repeatedCallsGiveNewTokens() throws Exception {
        long pollId = createPoll("Q?");
        List<String> first = JsonPath.read(generate(pollId, "{\"count\":3}")
                .andReturn().getResponse().getContentAsString(), "$.tokens");
        List<String> second = JsonPath.read(generate(pollId, "{\"count\":3}")
                .andReturn().getResponse().getContentAsString(), "$.tokens");

        Set<String> all = new HashSet<>(first);
        all.addAll(second);
        assertEquals(6, all.size());
        assertEquals(6, voteLinks.count());
    }

    /** 100 is the cap and is allowed. */
    @Test
    void countOf100IsAllowed() throws Exception {
        long pollId = createPoll("Q?");
        generate(pollId, "{\"count\":100}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tokens", hasSize(100)));
    }

    // ---------- field validation (422) ----------

    @Test
    void countOutOfRangeOrMissingIs422() throws Exception {
        long pollId = createPoll("Q?");
        generate(pollId, "{\"count\":101}")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.details.count").exists());
        generate(pollId, "{\"count\":0}").andExpect(status().isUnprocessableEntity());
        generate(pollId, "{\"count\":-1}").andExpect(status().isUnprocessableEntity());
        generate(pollId, "{}")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.details.count").exists());
        assertEquals(0, voteLinks.count());
    }

    // ---------- malformed input (400) ----------

    @Test
    void malformedGenerateIs400() throws Exception {
        long pollId = createPoll("Q?");
        generate(pollId, "{not json").andExpect(status().isBadRequest());
        generate(pollId, "{\"count\":\"abc\"}").andExpect(status().isBadRequest());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(BASE + "/abc/links")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"count\":1}"))
                .andExpect(status().isBadRequest());
    }

    // ---------- unknown poll (404) ----------

    @Test
    void unknownPollIs404() throws Exception {
        generate(999999, "{\"count\":1}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Not found"));
        assertEquals(0, voteLinks.count());
    }

    // ========== GET /api/polls/{pollId}/results ==========

    /** Counts per option in option order, zero-vote options included, and the total. Votes go through the API. */
    @Test
    void resultsCountVotesPerOption() throws Exception {
        String created = post("{\"question\":\"Q?\",\"options\":[\"A\",\"B\",\"C\"]}")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long pollId = ((Number) JsonPath.read(created, "$.id")).longValue();
        List<Integer> optionIds = JsonPath.read(created, "$.options[*].id");

        List<String> tokens = JsonPath.read(generate(pollId, "{\"count\":3}")
                .andReturn().getResponse().getContentAsString(), "$.tokens");
        castVote(tokens.get(0), optionIds.get(0));
        castVote(tokens.get(1), optionIds.get(0));
        castVote(tokens.get(2), optionIds.get(1));

        mvc.perform(get(BASE + "/{pollId}/results", pollId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pollId").value(pollId))
                .andExpect(jsonPath("$.question").value("Q?"))
                .andExpect(jsonPath("$.totalVotes").value(3))
                .andExpect(jsonPath("$.results[*].text", contains("A", "B", "C")))
                .andExpect(jsonPath("$.results[*].votes", contains(2, 1, 0)));
    }

    /** A poll with no votes lists every option with 0. */
    @Test
    void resultsWithNoVotesAreZero() throws Exception {
        long pollId = createPoll("Q?");
        mvc.perform(get(BASE + "/{pollId}/results", pollId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalVotes").value(0))
                .andExpect(jsonPath("$.results[*].votes", contains(0, 0)));
    }

    @Test
    void resultsUnknownPollIs404() throws Exception {
        mvc.perform(get(BASE + "/999999/results"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Not found"));
    }

    @Test
    void resultsNonNumericIdIs400() throws Exception {
        mvc.perform(get(BASE + "/abc/results")).andExpect(status().isBadRequest());
    }

    // ---------- helpers ----------

    private void castVote(String token, long optionId) throws Exception {
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/votes/{token}", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"optionId\":" + optionId + "}"))
                .andExpect(status().isCreated());
    }

    private ResultActions post(String json) throws Exception {
        return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(BASE)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions generate(long pollId, String json) throws Exception {
        return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .post(BASE + "/{pollId}/links", pollId)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private long createPoll(String question) throws Exception {
        String res = post("{\"question\":\"" + question + "\",\"options\":[\"A\",\"B\"]}")
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(res, "$.id")).longValue();
    }
}
