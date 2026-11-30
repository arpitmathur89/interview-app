package com.interview.app.poll;

import com.interview.app.exception.ConflictException;
import com.interview.app.exception.NotFoundException;
import com.interview.app.poll.PollDtos.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

/**
 * SERVICE: business rules and transaction boundaries for polls.
 * Takes and returns DTOs; entities never leave this class.
 */
@Service
public class PollService {

    private final PollRepository polls;
    private final OptionRepository options;
    private final VoteLinkRepository voteLinks;
    private final VoteRepository votes;

    public PollService(PollRepository polls, OptionRepository options, VoteLinkRepository voteLinks,
                       VoteRepository votes) {
        this.polls = polls;
        this.options = options;
        this.voteLinks = voteLinks;
        this.votes = votes;
    }

    /**
     * Creates a poll and its options in one transaction. A duplicate option violates the
     * {@code (poll_id, option_text)} unique constraint, so the whole create rolls back and the client gets 409.
     */
    @Transactional
    public PollResponse create(CreatePollRequest req) {
        Poll poll = polls.saveAndFlush(new Poll(req.question().trim()));
        List<Option> saved = options.saveAllAndFlush(
                req.options().stream().map(text -> new Option(poll, text.trim())).toList());
        return PollResponse.from(poll, saved);
    }

    /**
     * Generates {@code count} vote links (1 to 100, checked by validation) for a poll; 404 if the poll doesn't exist.
     * All links are saved in one transaction: either every token is created or none is.
     */
    @Transactional
    public GenerateLinksResponse generateLinks(Long pollId, GenerateLinksRequest req) {
        Poll poll = polls.findById(pollId)
                .orElseThrow(() -> new NotFoundException("Poll " + pollId + " not found"));
        List<VoteLink> saved = voteLinks.saveAllAndFlush(
                IntStream.range(0, req.count()).mapToObj(i -> new VoteLink(poll)).toList());
        return GenerateLinksResponse.from(pollId, saved);
    }

    /** Vote counts per option for a poll (options with no votes show 0); 404 if the poll doesn't exist. */
    @Transactional(readOnly = true)
    public PollResultsResponse getResults(Long pollId) {
        Poll poll = polls.findById(pollId)
                .orElseThrow(() -> new NotFoundException("Poll " + pollId + " not found"));
        return PollResultsResponse.from(poll, votes.countByOption(pollId));
    }

    /**
     * The poll (question and options) that a vote-link token belongs to, plus {@code hasVoted}: whether a vote row
     * already exists for the token. 404 if the token isn't a known link.
     * Loads the lazy poll and its options inside this read-only transaction.
     */
    @Transactional(readOnly = true)
    public VoterPollResponse getPollByToken(UUID token) {
        VoteLink link = voteLinks.findByToken(token)
                .orElseThrow(() -> new NotFoundException("Vote link not found"));
        Poll poll = link.getPoll();
        return VoterPollResponse.from(poll, options.findByPoll_IdOrderByIdAsc(poll.getId()),
                votes.existsByToken(token));
    }

    /**
     * Casts one vote with a vote-link token.
     * 404 if the token isn't a known link, or the option isn't one of that link's poll's options.
     * 409 if the token was already used: the UNIQUE constraint on {@code votes.token} rejects the insert,
     * which also covers two requests racing with the same token. The DB error is turned into a
     * {@link ConflictException} so the client gets a clear message instead of the generic constraint one.
     */
    @Transactional
    public VoteResponse castVote(UUID token, CastVoteRequest req) {
        VoteLink link = voteLinks.findByToken(token)
                .orElseThrow(() -> new NotFoundException("Vote link not found"));
        Poll poll = link.getPoll();
        Option option = options.findByIdAndPoll_Id(req.optionId(), poll.getId())
                .orElseThrow(() -> new NotFoundException("Option " + req.optionId() + " not found in this poll"));
        try {
            return VoteResponse.from(votes.saveAndFlush(new Vote(token, poll, option)));
        } catch (DataIntegrityViolationException e) {
            throw new ConflictException("This vote link has already been used");
        }
    }
}
