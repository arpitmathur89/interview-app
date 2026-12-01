package com.interview.app.poll;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;

/**
 * MODEL: one {@code Poll} = one row in {@code polls}.
 * <pre>
 *   CREATE TABLE polls (
 *     id       BIGINT AUTO_INCREMENT PRIMARY KEY,
 *     question VARCHAR(200) NOT NULL
 *   );
 * </pre>
 * {@code @NotBlank} is checked by Hibernate Validator before insert/update, so a blank question never reaches the DB.
 */
@Entity
@Table(name = "polls")
public class Poll {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Column(nullable = false, length = 200)
    private String question;

    protected Poll() { }

    public Poll(String question) {
        this.question = question;
    }

    public Long getId() { return id; }
    public String getQuestion() { return question; }
}
