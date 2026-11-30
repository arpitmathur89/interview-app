package com.interview.app.poll;

import com.interview.app.poll.PollDtos.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

/**
 * CONTROLLER: HTTP in/out only; every method delegates to {@link PollService}.
 * <pre>
 *   POST /api/polls                  create           201 | 400 | 409 | 422
 *   POST /api/polls/{pollId}/links   generate links   201 | 400 | 404 | 422
 *   GET  /api/polls/{pollId}/results results          200 | 400 | 404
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

    /** Generates {@code count} unique vote-link tokens for the poll. */
    @PostMapping("/{pollId}/links")
    @ResponseStatus(HttpStatus.CREATED)
    public GenerateLinksResponse generateLinks(@PathVariable Long pollId,
                                               @Valid @RequestBody GenerateLinksRequest body) {
        return service.generateLinks(pollId, body);
    }

    /** Vote count for every option of the poll, plus the total. */
    @GetMapping("/{pollId}/results")
    public PollResultsResponse results(@PathVariable Long pollId) {
        return service.getResults(pollId);
    }
}
