package com.interview.app.poll;

import com.interview.app.exception.ConflictException;
import com.interview.app.exception.NotFoundException;
import com.interview.app.poll.PollDtos.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.IntStream;

/** SERVICE: business rules and transaction boundaries for polls. */
@Service
public class PollService {

    private final PollRepository polls;
    private final OptionRepository options;
    private final VoteLinkRepository links;
    private final ResultRepository results;

    public PollService(PollRepository polls, OptionRepository options, VoteLinkRepository links,
                       ResultRepository results) {
        this.polls = polls;
        this.options = options;
        this.links = links;
        this.results = results;
    }

    /**
     * Creates {@code count} voting links for a poll, each with its own random token; 404 if the poll doesn't exist.
     * The range check (1..100) is on the DTO. Token uniqueness is guaranteed by the DB unique constraint.
     */
    @Transactional
    public List<VoteLinkResponse> createLinks(Long pollId, CreateLinksRequest req) {
        Poll poll = polls.findById(pollId)
                .orElseThrow(() -> new NotFoundException("Poll " + pollId + " not found"));
        List<VoteLink> created = IntStream.range(0, req.count()).mapToObj(i -> new VoteLink(poll)).toList();
        return links.saveAllAndFlush(created).stream().map(VoteLinkResponse::from).toList();
    }

    /**
     * Creates a poll and its options in one transaction. Options are trimmed; two options that are equal ignoring
     * case and surrounding whitespace are duplicates and the whole request is rejected with 409.
     */
    @Transactional
    public PollResponse create(CreatePollRequest req) {
        List<String> texts = req.options().stream().map(String::trim).toList();
        rejectDuplicates(texts);

        Poll poll = polls.saveAndFlush(new Poll(req.question().trim()));
        List<Option> saved = options.saveAllAndFlush(texts.stream().map(t -> new Option(poll, t)).toList());
        return PollResponse.from(poll, saved);
    }

    /**
     * The question and options behind a voting link; 404 if the token is unknown. Runs in one read-only
     * transaction so the lazy {@code link.getPoll()} is loaded before the DTO leaves the service.
     */
    @Transactional(readOnly = true)
    public VotePageResponse getByToken(String token) {
        VoteLink link = links.findByToken(token)
                .orElseThrow(() -> new NotFoundException("Voting link not found"));
        return VotePageResponse.from(link, options.findByPoll_IdOrderByIdAsc(link.getPoll().getId()));
    }

    /**
     * Records one vote for the link's poll.
     * <ul>
     *   <li>404 if the token is unknown, or the option doesn't exist or belongs to a different poll.</li>
     *   <li>409 if the link was already used. There is no read-then-check: the unique constraint on
     *       {@code poll_results.vote_link_id} rejects the second insert, so simultaneous votes on one link can't
     *       both succeed.</li>
     * </ul>
     * {@code has_voted} is a convenience flag for the vote page, set in the same transaction, so it is rolled back
     * together with a rejected vote and can never disagree with {@code poll_results}.
     */
    @Transactional
    public VoteResponse vote(String token, SubmitVoteRequest req) {
        VoteLink link = links.findByToken(token)
                .orElseThrow(() -> new NotFoundException("Voting link not found"));
        Poll poll = link.getPoll();
        Option option = options.findByIdAndPoll_Id(req.optionId(), poll.getId())
                .orElseThrow(() -> new NotFoundException("Option " + req.optionId() + " not found for this poll"));

        link.markVoted();
        try {
            results.saveAndFlush(new Result(poll, link, option));
        } catch (DataIntegrityViolationException e) {
            // Link and option were just loaded, so the only constraint this insert can break is the unique link.
            throw new ConflictException("This link has already been used to vote");
        }
        return VoteResponse.from(option);
    }

    /** Votes per option for a poll; 404 if the poll doesn't exist. Both reads share one consistent snapshot. */
    @Transactional(readOnly = true)
    public PollResultsResponse results(Long pollId) {
        Poll poll = polls.findById(pollId)
                .orElseThrow(() -> new NotFoundException("Poll " + pollId + " not found"));
        return PollResultsResponse.from(poll, options.countVotesByPoll(pollId));
    }

    private static void rejectDuplicates(List<String> texts) {
        Set<String> seen = new HashSet<>();
        Set<String> duplicates = new LinkedHashSet<>();
        for (String t : texts) {
            if (!seen.add(t.toLowerCase(Locale.ROOT))) {
                duplicates.add(t);
            }
        }
        if (!duplicates.isEmpty()) {
            throw new ConflictException("Duplicate options: " + String.join(", ", duplicates));
        }
    }
}
