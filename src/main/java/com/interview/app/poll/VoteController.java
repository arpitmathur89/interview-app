package com.interview.app.poll;

import com.interview.app.poll.PollDtos.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/**
 * CONTROLLER: the voter-facing side of polls, addressed by link token instead of poll id.
 * <pre>
 *   GET  /api/vote/{token}   question + options   200 | 404
 *   POST /api/vote/{token}   submit one vote      201 | 400 | 404 (token or option) | 409 (already voted)
 * </pre>
 */
@RestController
@RequestMapping("/api/vote")
public class VoteController {

    private final PollService service;

    public VoteController(PollService service) {
        this.service = service;
    }

    @GetMapping("/{token}")
    public VotePageResponse get(@PathVariable String token) {
        return service.getByToken(token);
    }

    @PostMapping("/{token}")
    @ResponseStatus(HttpStatus.CREATED)
    public VoteResponse vote(@PathVariable String token, @Valid @RequestBody SubmitVoteRequest body) {
        return service.vote(token, body);
    }
}
