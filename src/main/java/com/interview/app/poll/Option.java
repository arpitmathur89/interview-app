package com.interview.app.poll;

import jakarta.persistence.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

/**
 * MODEL: one {@code Option} = one row in {@code poll_options}, a child of {@code polls}.
 * <pre>
 *   CREATE TABLE poll_options (
 *     id          BIGINT AUTO_INCREMENT PRIMARY KEY,
 *     poll_id     BIGINT       NOT NULL REFERENCES polls(id) ON DELETE CASCADE,
 *     option_text VARCHAR(200) NOT NULL,
 *     UNIQUE (poll_id, option_text)
 *   );
 * </pre>
 * The unique constraint makes a poll's options a set: a duplicate option is rejected by the database
 * ({@code DataIntegrityViolationException}, mapped to 409 by {@code ApiExceptionHandler}).
 */
@Entity
@Table(name = "poll_options",
        uniqueConstraints = @UniqueConstraint(name = "uk_poll_options_poll_text",
                columnNames = {"poll_id", "option_text"}))
public class Option {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Parent poll (FK {@code poll_id}). {@code @OnDelete(CASCADE)}: options have no meaning without their poll,
     * so deleting a poll deletes its options.
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "poll_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Poll poll;

    @Column(name = "option_text", nullable = false, length = 200)
    private String text;

    /** Empty constructor required by JPA. */
    protected Option() { }

    public Option(Poll poll, String text) {
        this.poll = poll;
        this.text = text;
    }

    public Long getId() { return id; }
    public Poll getPoll() { return poll; }
    public String getText() { return text; }
}
