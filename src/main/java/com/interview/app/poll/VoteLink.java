package com.interview.app.poll;

import jakarta.persistence.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.util.UUID;

/**
 * MODEL: one {@code VoteLink} = one row in {@code vote_links}; each voting link of a poll is its own row.
 * <pre>
 *   CREATE TABLE vote_links (
 *     id        BIGINT AUTO_INCREMENT PRIMARY KEY,
 *     poll_id   BIGINT      NOT NULL REFERENCES polls(id) ON DELETE CASCADE,
 *     token     VARCHAR(36) NOT NULL UNIQUE,   -- the random part of the link URL
 *     has_voted BOOLEAN     NOT NULL DEFAULT FALSE
 *   );
 * </pre>
 * The token is a random UUID, so links can't be guessed by incrementing an id.
 */
@Entity
@Table(name = "vote_links",
        indexes = @Index(name = "ix_vote_links_poll_id", columnList = "poll_id"))
public class VoteLink {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Deleting a poll deletes its links. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "poll_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Poll poll;

    @Column(nullable = false, unique = true, length = 36, updatable = false)
    private String token;

    @Column(name = "has_voted", nullable = false)
    private boolean hasVoted = false;

    protected VoteLink() { }

    public VoteLink(Poll poll) {
        this.poll = poll;
        this.token = UUID.randomUUID().toString();
    }

    public Long getId() { return id; }
    public Poll getPoll() { return poll; }
    public String getToken() { return token; }
    public boolean isHasVoted() { return hasVoted; }
    public void markVoted() { this.hasVoted = true; }
}
