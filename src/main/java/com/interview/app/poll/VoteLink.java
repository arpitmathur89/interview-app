package com.interview.app.poll;

import jakarta.persistence.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.util.UUID;

/**
 * MODEL: one {@code VoteLink} = one row in {@code vote_links}, a child of {@code polls}.
 * Each row is one voting link, identified by a random UUID token.
 * <pre>
 *   CREATE TABLE vote_links (
 *     id      BIGINT AUTO_INCREMENT PRIMARY KEY,
 *     poll_id BIGINT NOT NULL REFERENCES polls(id) ON DELETE CASCADE,
 *     token   UUID   NOT NULL UNIQUE
 *   );
 * </pre>
 * The token is generated server side and is unique across all polls; the UNIQUE constraint is the guarantee
 * (a collision would be a {@code DataIntegrityViolationException}, mapped to 409).
 */
@Entity
@Table(name = "vote_links",
        indexes = @Index(name = "ix_vote_links_poll_id", columnList = "poll_id"))
public class VoteLink {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Parent poll (FK {@code poll_id}). {@code @OnDelete(CASCADE)}: deleting a poll deletes its links. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "poll_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Poll poll;

    @Column(nullable = false, unique = true, updatable = false)
    private UUID token;

    /** Empty constructor required by JPA. */
    protected VoteLink() { }

    /** New links get a random token; there is no setter, so it can't be changed. */
    public VoteLink(Poll poll) {
        this.poll = poll;
        this.token = UUID.randomUUID();
    }

    public Long getId() { return id; }
    public Poll getPoll() { return poll; }
    public UUID getToken() { return token; }
}
