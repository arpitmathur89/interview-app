package com.interview.app.poll;

import jakarta.persistence.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.Instant;
import java.util.UUID;

/**
 * MODEL: one {@code Vote} = one row in {@code votes}: the option chosen with one vote-link token.
 * <pre>
 *   CREATE TABLE votes (
 *     id         BIGINT AUTO_INCREMENT PRIMARY KEY,
 *     token      UUID      NOT NULL UNIQUE,
 *     poll_id    BIGINT    NOT NULL REFERENCES polls(id)        ON DELETE CASCADE,
 *     option_id  BIGINT    NOT NULL REFERENCES poll_options(id) ON DELETE CASCADE,
 *     created_at TIMESTAMP NOT NULL
 *   );
 * </pre>
 * <b>One vote per token</b>, enforced by the database: UNIQUE on {@code token} rejects a second vote, even when
 * two requests race ({@code DataIntegrityViolationException}, mapped to 409 by {@code ApiExceptionHandler}).
 */
@Entity
@Table(name = "votes",
        uniqueConstraints = @UniqueConstraint(name = "uk_votes_token", columnNames = "token"),
        indexes = @Index(name = "ix_votes_poll_id", columnList = "poll_id"))
public class Vote {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** The vote-link token used to cast this vote. */
    @Column(nullable = false, updatable = false)
    private UUID token;

    /** Poll voted in (FK {@code poll_id}). {@code @OnDelete(CASCADE)}: deleting a poll deletes its votes. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "poll_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Poll poll;

    /** Option chosen (FK {@code option_id}); always one of {@link #poll}'s options (checked by the service). */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "option_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Option option;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    /** Empty constructor required by JPA. */
    protected Vote() { }

    public Vote(UUID token, Poll poll, Option option) {
        this.token = token;
        this.poll = poll;
        this.option = option;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public UUID getToken() { return token; }
    public Poll getPoll() { return poll; }
    public Option getOption() { return option; }
    public Instant getCreatedAt() { return createdAt; }
}
