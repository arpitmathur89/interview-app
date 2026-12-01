package com.interview.app.poll;

import jakarta.persistence.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

/**
 * MODEL: one {@code Result} = one vote, a row in {@code poll_results}.
 * <pre>
 *   CREATE TABLE poll_results (
 *     id                 BIGINT AUTO_INCREMENT PRIMARY KEY,
 *     poll_id            BIGINT NOT NULL REFERENCES polls(id)        ON DELETE CASCADE,
 *     vote_link_id       BIGINT NOT NULL REFERENCES vote_links(id)   ON DELETE CASCADE,
 *     selected_option_id BIGINT NOT NULL REFERENCES poll_options(id) ON DELETE CASCADE,
 *     CONSTRAINT uk_poll_results_vote_link UNIQUE (vote_link_id)
 *   );
 * </pre>
 * <b>One vote per link</b>, enforced by the database: the unique constraint on {@code vote_link_id} rejects a
 * second result row for the same link, whichever option it picks and however many requests race. The loser gets
 * {@code DataIntegrityViolationException}, which {@code PollService.vote} turns into a 409.
 */
@Entity
@Table(name = "poll_results",
        uniqueConstraints = @UniqueConstraint(name = "uk_poll_results_vote_link", columnNames = "vote_link_id"),
        indexes = @Index(name = "ix_poll_results_poll_id", columnList = "poll_id"))
public class Result {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "poll_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Poll poll;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "vote_link_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private VoteLink voteLink;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "selected_option_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Option selectedOption;

    protected Result() { }

    public Result(Poll poll, VoteLink voteLink, Option selectedOption) {
        this.poll = poll;
        this.voteLink = voteLink;
        this.selectedOption = selectedOption;
    }

    public Long getId() { return id; }
    public Poll getPoll() { return poll; }
    public VoteLink getVoteLink() { return voteLink; }
    public Option getSelectedOption() { return selectedOption; }
}
