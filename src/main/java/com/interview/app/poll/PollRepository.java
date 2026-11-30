package com.interview.app.poll;

import org.springframework.data.jpa.repository.JpaRepository;

/** REPOSITORY: the only code that talks to the {@code polls} table. */
public interface PollRepository extends JpaRepository<Poll, Long> {
}
