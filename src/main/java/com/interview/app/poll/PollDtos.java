package com.interview.app.poll;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * DTOs: the JSON shapes the poll API accepts and returns.
 * Requests have no ids, so clients can't set them (mass-assignment guard).
 */
public final class PollDtos {

    private PollDtos() { }

    /**
     * Body of {@code POST /api/polls}. Example:
     * {@code {"question":"Favourite language?","options":["Java","Kotlin","Go"]}}
     * Needs 2 to 20 non-blank options; duplicates (after trimming) are a 409.
     */
    public record CreatePollRequest(
            @NotBlank @Size(max = 500) String question,
            @NotNull @Size(min = 2, max = 20) List<@NotBlank @Size(max = 200) String> options) { }

    /** What the API returns for a poll: its options in the order they were sent. */
    public record PollResponse(Long id, String question, List<OptionResponse> options) {

        public static PollResponse from(Poll p, List<Option> options) {
            return new PollResponse(p.getId(), p.getQuestion(), options.stream().map(OptionResponse::from).toList());
        }
    }

    /** One option inside {@link PollResponse}. */
    public record OptionResponse(Long id, String text) {

        public static OptionResponse from(Option o) {
            return new OptionResponse(o.getId(), o.getText());
        }
    }

    /** Body of {@code POST /api/polls/{pollId}/links}. Example: {@code {"count":5}}. 1 to 100 links per call. */
    public record GenerateLinksRequest(@NotNull @Min(1) @Max(100) Integer count) { }

    /**
     * What {@code GET /api/votes/{token}} returns: the poll plus whether this token has already been used.
     * {@code hasVoted} is derived (a vote row exists for the token), not stored.
     */
    public record VoterPollResponse(Long id, String question, List<OptionResponse> options, boolean hasVoted) {

        public static VoterPollResponse from(Poll p, List<Option> options, boolean hasVoted) {
            return new VoterPollResponse(p.getId(), p.getQuestion(),
                    options.stream().map(OptionResponse::from).toList(), hasVoted);
        }
    }

    /** What {@code GET /api/polls/{pollId}/results} returns: every option with its vote count, plus the total. */
    public record PollResultsResponse(Long pollId, String question, long totalVotes, List<OptionResult> results) {

        public static PollResultsResponse from(Poll p, List<VoteRepository.OptionVoteCount> counts) {
            List<OptionResult> results = counts.stream()
                    .map(c -> new OptionResult(c.getOptionId(), c.getText(), c.getVotes())).toList();
            return new PollResultsResponse(p.getId(), p.getQuestion(),
                    results.stream().mapToLong(OptionResult::votes).sum(), results);
        }
    }

    /** One option inside {@link PollResultsResponse}. */
    public record OptionResult(Long optionId, String text, long votes) { }

    /** Body of {@code POST /api/votes/{token}}. Example: {@code {"optionId":3}}. */
    public record CastVoteRequest(@NotNull Long optionId) { }

    /** What the vote API returns. The token is not echoed back. */
    public record VoteResponse(Long id, Long pollId, Long optionId, Instant createdAt) {

        public static VoteResponse from(Vote v) {
            return new VoteResponse(v.getId(), v.getPoll().getId(), v.getOption().getId(), v.getCreatedAt());
        }
    }

    /** What the generate-links API returns: the new tokens, one per link. */
    public record GenerateLinksResponse(Long pollId, List<UUID> tokens) {

        public static GenerateLinksResponse from(Long pollId, List<VoteLink> links) {
            return new GenerateLinksResponse(pollId, links.stream().map(VoteLink::getToken).toList());
        }
    }
}
