package com.interview.app.poll;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

/**
 * MODEL: one {@code Option} = one row in {@code poll_options}; each choice of a poll is its own row.
 * <pre>
 *   CREATE TABLE poll_options (
 *     id      BIGINT AUTO_INCREMENT PRIMARY KEY,
 *     poll_id BIGINT       NOT NULL REFERENCES polls(id) ON DELETE CASCADE,
 *     text    VARCHAR(200) NOT NULL
 *   );
 * </pre>
 */
@Entity
@Table(name = "poll_options",
        indexes = @Index(name = "ix_poll_options_poll_id", columnList = "poll_id"))
public class Option {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Deleting a poll deletes its options. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "poll_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Poll poll;

    @NotBlank
    @Column(nullable = false, length = 200)
    private String text;

    protected Option() { }

    public Option(Poll poll, String text) {
        this.poll = poll;
        this.text = text;
    }

    public Long getId() { return id; }
    public Poll getPoll() { return poll; }
    public String getText() { return text; }
}
