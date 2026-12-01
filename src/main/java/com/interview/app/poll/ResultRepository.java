package com.interview.app.poll;

import org.springframework.data.jpa.repository.JpaRepository;

/** REPOSITORY: the only code that talks to the {@code poll_results} table. */
public interface ResultRepository extends JpaRepository<Result, Long> {
}
