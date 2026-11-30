package com.interview.app.poll;

import com.interview.app.poll.PollDtos.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * CONTROLLER: HTTP in/out only; delegates to {@link PollService}.
 * <pre>
 *   GET  /api/votes/{token}   get poll    200 | 400 | 404
 *   POST /api/votes/{token}   cast vote   201 | 400 | 404 | 409 | 422
 * </pre>
 * 400: malformed JSON, non-numeric optionId, or a token that isn't a UUID.
 * 404: unknown token, or option not in the token's poll. 409: token already used.
 */
@RestController
@RequestMapping("/api/votes")
public class VoteController {

    private final PollService service;

    public VoteController(PollService service) {
        this.service = service;
    }

    /** The question and options of the poll this token votes in, and whether the token has been used. */
    @GetMapping("/{token}")
    public VoterPollResponse getPoll(@PathVariable UUID token) {
        return service.getPollByToken(token);
    }

    @PostMapping("/{token}")
    @ResponseStatus(HttpStatus.CREATED)
    public VoteResponse cast(@PathVariable UUID token, @Valid @RequestBody CastVoteRequest body) {
        return service.castVote(token, body);
    }
}
