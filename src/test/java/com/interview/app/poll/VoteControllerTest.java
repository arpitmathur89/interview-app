package com.interview.app.poll;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.UUID;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** MockMvc integration tests for {@code /api/votes/{token}}, against an in-memory H2 database. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class VoteControllerTest {

    private static final String VOTE = "/api/votes/{token}";

    @Autowired MockMvc mvc;
    @Autowired PollRepository polls;
    @Autowired OptionRepository options;
    @Autowired VoteLinkRepository voteLinks;
    @Autowired VoteRepository votes;

    UUID token;
    long optionId;

    @BeforeEach
    void setUp() {
        votes.deleteAllInBatch();
        voteLinks.deleteAllInBatch();
        options.deleteAllInBatch();
        polls.deleteAllInBatch();

        Poll poll = polls.saveAndFlush(new Poll("Q?"));
        optionId = options.saveAndFlush(new Option(poll, "Yes")).getId();
        options.saveAndFlush(new Option(poll, "No"));
        token = voteLinks.saveAndFlush(new VoteLink(poll)).getToken();
    }

    // ========== GET /api/votes/{token} ==========

    /** Returns the token's poll question and its options in creation order. */
    @Test
    void getPollByToken() throws Exception {
        mvc.perform(get(VOTE, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.question").value("Q?"))
                .andExpect(jsonPath("$.options", hasSize(2)))
                .andExpect(jsonPath("$.options[*].text", contains("Yes", "No")))
                .andExpect(jsonPath("$.options[0].id").value(optionId))
                .andExpect(jsonPath("$.hasVoted").value(false));
    }

    /** hasVoted flips to true once a vote is cast with the token. */
    @Test
    void hasVotedIsTrueAfterVoting() throws Exception {
        vote(token.toString(), "{\"optionId\":" + optionId + "}").andExpect(status().isCreated());
        mvc.perform(get(VOTE, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasVoted").value(true));
    }

    @Test
    void getPollUnknownTokenIs404() throws Exception {
        mvc.perform(get(VOTE, UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Not found"));
    }

    @Test
    void getPollNonUuidTokenIs400() throws Exception {
        mvc.perform(get(VOTE, "not-a-uuid")).andExpect(status().isBadRequest());
    }

    // ========== POST /api/votes/{token} ==========

    // ---------- token already used (409) ----------

    /** The first vote succeeds; a second vote with the same token is 409 and is not saved. */
    @Test
    void secondVoteWithSameTokenIs409() throws Exception {
        vote(token.toString(), "{\"optionId\":" + optionId + "}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.optionId").value(optionId));

        vote(token.toString(), "{\"optionId\":" + optionId + "}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.message").value("This vote link has already been used"));
        assertEquals(1, votes.count());
    }

    // ---------- unknown link / option not in poll (404) ----------

    @Test
    void voteWithUnknownTokenIs404() throws Exception {
        vote(UUID.randomUUID().toString(), "{\"optionId\":" + optionId + "}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Vote link not found"));
        assertEquals(0, votes.count());
    }

    /** An option that exists but belongs to another poll is rejected, and the token stays unused. */
    @Test
    void optionFromAnotherPollIs404() throws Exception {
        Poll other = polls.saveAndFlush(new Poll("Other?"));
        long otherOptionId = options.saveAndFlush(new Option(other, "Maybe")).getId();

        vote(token.toString(), "{\"optionId\":" + otherOptionId + "}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Option " + otherOptionId + " not found in this poll"));
        assertEquals(0, votes.count());

        // the link can still be used for a valid option
        vote(token.toString(), "{\"optionId\":" + optionId + "}").andExpect(status().isCreated());
    }

    // ---------- malformed input (400) ----------

    @Test
    void malformedInputIs400() throws Exception {
        vote(token.toString(), "{not json").andExpect(status().isBadRequest());
        vote(token.toString(), "{\"optionId\":\"abc\"}").andExpect(status().isBadRequest());
        vote("not-a-uuid", "{\"optionId\":" + optionId + "}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Malformed request"));
        assertEquals(0, votes.count());
    }

    // ---------- helpers ----------

    private ResultActions vote(String token, String json) throws Exception {
        return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(VOTE, token)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }
}
