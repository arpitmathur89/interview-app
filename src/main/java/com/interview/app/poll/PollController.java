package com.interview.app.poll;

import com.interview.app.poll.PollDtos.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

/**
 * CONTROLLER: HTTP in/out only; delegates to {@link PollService}.
 * <pre>
 *   POST /api/polls                  create poll    201 | 400 | 409 (duplicate options)
 *   POST /api/polls/{pollId}/links   create links   201 | 400 | 404
 *   GET  /api/polls/{pollId}/results votes/option   200 | 400 | 404
 * </pre>
 */
@RestController
@RequestMapping("/api/polls")
public class PollController {

    private final PollService service;

    public PollController(PollService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<PollResponse> create(@Valid @RequestBody CreatePollRequest body) {
        PollResponse created = service.create(body);
        return ResponseEntity.created(URI.create("/api/polls/" + created.id())).body(created);
    }

    /** Generates {@code count} (1..100) unique voting links for the poll. */
    @PostMapping("/{pollId}/links")
    @ResponseStatus(HttpStatus.CREATED)
    public List<VoteLinkResponse> createLinks(@PathVariable Long pollId,
                                              @Valid @RequestBody CreateLinksRequest body) {
        return service.createLinks(pollId, body);
    }

    /** Votes per option (0 for options nobody chose) and the total. */
    @GetMapping("/{pollId}/results")
    public PollResultsResponse results(@PathVariable Long pollId) {
        return service.results(pollId);
    }
}
