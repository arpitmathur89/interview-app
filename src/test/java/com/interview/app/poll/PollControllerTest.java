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

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** MockMvc integration tests for {@code POST /api/polls}, against an in-memory H2 database. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class PollControllerTest {

    private static final String BASE = "/api/polls";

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
    void createReturns201WithOptions() throws Exception {
        post("{\"question\":\"  Lunch?  \",\"options\":[\" Pizza \",\"Sushi\",\"Tacos\"]}")
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", startsWith(BASE + "/")))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.question").value("Lunch?"))
                .andExpect(jsonPath("$.options", hasSize(3)))
                .andExpect(jsonPath("$.options[0].id").isNumber())
                .andExpect(jsonPath("$.options[*].text", contains("Pizza", "Sushi", "Tacos")));

        assertThat(polls.count()).isEqualTo(1);
        assertThat(options.count()).isEqualTo(3);
    }

    // ---------- duplicate options (409) ----------

    @Test
    void duplicateOptionsAre409AndNothingSaved() throws Exception {
        post("{\"question\":\"Lunch?\",\"options\":[\"Pizza\",\"Sushi\",\"Pizza\"]}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.message", containsString("Pizza")));

        assertThat(polls.count()).isZero();
        assertThat(options.count()).isZero();
    }

    /** "Pizza", " pizza " and "PIZZA" are the same option. */
    @Test
    void duplicatesIgnoreCaseAndWhitespace() throws Exception {
        post("{\"question\":\"Lunch?\",\"options\":[\"Pizza\",\" pizza \"]}")
                .andExpect(status().isConflict());
        post("{\"question\":\"Lunch?\",\"options\":[\"Sushi\",\"PIZZA\",\"pizza\"]}")
                .andExpect(status().isConflict());
    }

    // ---------- field validation (400) ----------

    @Test
    void blankQuestionAndMissingOptionsAre400() throws Exception {
        post("{\"question\":\"   \"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.question").exists())
                .andExpect(jsonPath("$.details.options").exists());
    }

    @Test
    void fewerThanTwoOptionsIs400() throws Exception {
        post("{\"question\":\"Lunch?\",\"options\":[\"Pizza\"]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.options").exists());
    }

    @Test
    void blankOptionIs400() throws Exception {
        post("{\"question\":\"Lunch?\",\"options\":[\"Pizza\",\" \"]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details['options[1]']").exists());
    }

    @Test
    void tooLongQuestionIs400() throws Exception {
        post("{\"question\":\"" + "q".repeat(201) + "\",\"options\":[\"A\",\"B\"]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.question").exists());
    }

    // ---------- malformed input (400) ----------

    @Test
    void malformedInputIs400() throws Exception {
        post("{not json").andExpect(status().isBadRequest());
        post("{\"question\":\"Lunch?\",\"options\":\"Pizza\"}").andExpect(status().isBadRequest());
    }

    // ========== POST /api/polls/{pollId}/links ==========

    @Test
    void createLinksReturns201WithUniqueTokens() throws Exception {
        long pollId = createPoll();

        postLinks(pollId, "{\"count\":5}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$", hasSize(5)))
                .andExpect(jsonPath("$[0].id").isNumber())
                .andExpect(jsonPath("$[0].token").isString())
                .andExpect(jsonPath("$[0].hasVoted").value(false));

        assertThat(links.count()).isEqualTo(5);
        assertThat(links.findAll().stream().map(VoteLink::getToken).distinct().count()).isEqualTo(5);
    }

    /** Both boundaries are allowed. */
    @Test
    void countOfOneAndHundredAreAllowed() throws Exception {
        long pollId = createPoll();
        postLinks(pollId, "{\"count\":1}").andExpect(status().isCreated()).andExpect(jsonPath("$", hasSize(1)));
        postLinks(pollId, "{\"count\":100}").andExpect(status().isCreated()).andExpect(jsonPath("$", hasSize(100)));
        assertThat(links.count()).isEqualTo(101);
    }

    @Test
    void countOutOfRangeIs400() throws Exception {
        long pollId = createPoll();
        for (String count : new String[] {"0", "-1", "101"}) {
            postLinks(pollId, "{\"count\":" + count + "}")
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.details.count").exists());
        }
        postLinks(pollId, "{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.count").exists());
        assertThat(links.count()).isZero();
    }

    @Test
    void createLinksMalformedInputIs400() throws Exception {
        long pollId = createPoll();
        postLinks(pollId, "{not json").andExpect(status().isBadRequest());
        postLinks(pollId, "{\"count\":\"abc\"}").andExpect(status().isBadRequest());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(BASE + "/abc/links")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"count\":1}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createLinksUnknownPollIs404() throws Exception {
        postLinks(999999, "{\"count\":3}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Not found"));
        assertThat(links.count()).isZero();
    }

    // ========== GET /api/polls/{pollId}/results ==========

    /** Pizza 2, Sushi 1, Tacos 0; votes on another poll are not counted. */
    @Test
    void resultsCountVotesPerOptionWithZeros() throws Exception {
        String poll = createPollJson("[\"Pizza\",\"Sushi\",\"Tacos\"]");
        long pollId = id(poll, "$.id");
        long pizza = id(poll, "$.options[0].id");
        long sushi = id(poll, "$.options[1].id");

        String other = createPollJson("[\"Curry\",\"Pasta\"]");
        castVote(tokenFor(id(other, "$.id")), id(other, "$.options[0].id"));

        castVote(tokenFor(pollId), pizza);
        castVote(tokenFor(pollId), pizza);
        castVote(tokenFor(pollId), sushi);

        mvc.perform(get(BASE + "/{pollId}/results", pollId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pollId").value(pollId))
                .andExpect(jsonPath("$.question").value("Lunch?"))
                .andExpect(jsonPath("$.totalVotes").value(3))
                .andExpect(jsonPath("$.options", hasSize(3)))
                .andExpect(jsonPath("$.options[*].text", contains("Pizza", "Sushi", "Tacos")))
                .andExpect(jsonPath("$.options[*].votes", contains(2, 1, 0)))
                .andExpect(jsonPath("$.options[0].optionId").value(pizza));
    }

    /** A poll nobody has voted on lists every option with 0. */
    @Test
    void resultsWithNoVotesAreAllZero() throws Exception {
        long pollId = createPoll();
        mvc.perform(get(BASE + "/{pollId}/results", pollId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalVotes").value(0))
                .andExpect(jsonPath("$.options", hasSize(2)))
                .andExpect(jsonPath("$.options[*].votes", contains(0, 0)));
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

    private String createPollJson(String optionsJson) throws Exception {
        return post("{\"question\":\"Lunch?\",\"options\":" + optionsJson + "}")
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
    }

    private static long id(String json, String path) {
        return ((Number) JsonPath.read(json, path)).longValue();
    }

    /** Creates one new link for the poll and returns its token. */
    private String tokenFor(long pollId) throws Exception {
        String res = postLinks(pollId, "{\"count\":1}").andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(res, "$[0].token");
    }

    private void castVote(String token, long optionId) throws Exception {
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/vote/{token}", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"optionId\":" + optionId + "}"))
                .andExpect(status().isCreated());
    }

    private ResultActions post(String json) throws Exception {
        return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(BASE)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions postLinks(long pollId, String json) throws Exception {
        return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .post(BASE + "/{pollId}/links", pollId)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private long createPoll() throws Exception {
        String res = post("{\"question\":\"Lunch?\",\"options\":[\"Pizza\",\"Sushi\"]}")
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(res, "$.id")).longValue();
    }
}
