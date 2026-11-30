package com.interview.app.poll;

import jakarta.persistence.*;

/**
 * MODEL: one {@code Poll} = one row in the {@code polls} table. Its choices live in {@link Option}.
 * <pre>
 *   CREATE TABLE polls (
 *     id       BIGINT AUTO_INCREMENT PRIMARY KEY,
 *     question VARCHAR(500) NOT NULL
 *   );
 * </pre>
 */
@Entity
@Table(name = "polls")
public class Poll {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 500)
    private String question;

    /** Empty constructor required by JPA. */
    protected Poll() { }

    public Poll(String question) {
        this.question = question;
    }

    public Long getId() { return id; }
    public String getQuestion() { return question; }
}
