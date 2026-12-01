package com.interview.app.poll;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** DTOs: the JSON shapes the poll API accepts and returns. */
public final class PollDtos {

    private PollDtos() { }

    /**
     * Body of {@code POST /api/polls}. Example:
     * {@code {"question":"Lunch?","options":["Pizza","Sushi"]}}
     * Field rules fail with 400; duplicate options are a business rule checked in the service (409).
     */
    public record CreatePollRequest(
            @NotBlank @Size(max = 200) String question,
            @NotNull @Size(min = 2, max = 20) List<@NotBlank @Size(max = 200) String> options) { }

    /**
     * Body of {@code POST /api/polls/{pollId}/links}: how many voting links to create. Example: {@code {"count":10}}
     * Missing, {@code <= 0} or {@code > 100} fails with 400.
     */
    public record CreateLinksRequest(@NotNull @Min(1) @Max(100) Integer count) { }

    /** One voting link; {@code token} is the random part of the voter's URL. */
    public record VoteLinkResponse(Long id, String token, boolean hasVoted) {

        public static VoteLinkResponse from(VoteLink l) {
            return new VoteLinkResponse(l.getId(), l.getToken(), l.isHasVoted());
        }
    }

    /**
     * What {@code GET /api/vote/{token}} returns: the poll's question and options, plus whether this link has
     * already been used, so the voter page can show "already voted" instead of the form.
     */
    public record VotePageResponse(String question, List<OptionResponse> options, boolean hasVoted) {

        public static VotePageResponse from(VoteLink link, List<Option> options) {
            return new VotePageResponse(link.getPoll().getQuestion(),
                    options.stream().map(OptionResponse::from).toList(), link.isHasVoted());
        }
    }

    /** Body of {@code POST /api/vote/{token}}. Example: {@code {"optionId":2}} */
    public record SubmitVoteRequest(@NotNull Long optionId) { }

    /** What a successful vote returns: the option that was recorded. */
    public record VoteResponse(Long optionId, String optionText) {

        public static VoteResponse from(Option o) {
            return new VoteResponse(o.getId(), o.getText());
        }
    }

    /** What {@code GET /api/polls/{pollId}/results} returns. Every option is listed, with 0 if nobody chose it. */
    public record PollResultsResponse(Long pollId, String question, long totalVotes, List<OptionResult> options) {

        public static PollResultsResponse from(Poll p, List<OptionRepository.OptionVoteCount> counts) {
            List<OptionResult> options = counts.stream()
                    .map(c -> new OptionResult(c.getOptionId(), c.getText(), c.getVotes())).toList();
            long total = options.stream().mapToLong(OptionResult::votes).sum();
            return new PollResultsResponse(p.getId(), p.getQuestion(), total, options);
        }
    }

    public record OptionResult(Long optionId, String text, long votes) { }

    public record OptionResponse(Long id, String text) {

        public static OptionResponse from(Option o) {
            return new OptionResponse(o.getId(), o.getText());
        }
    }

    public record PollResponse(Long id, String question, List<OptionResponse> options) {

        public static PollResponse from(Poll p, List<Option> options) {
            return new PollResponse(p.getId(), p.getQuestion(), options.stream().map(OptionResponse::from).toList());
        }
    }
}
