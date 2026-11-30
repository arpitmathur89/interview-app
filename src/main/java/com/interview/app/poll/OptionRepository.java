package com.interview.app.poll;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/** REPOSITORY: the only code that talks to the {@code poll_options} table. */
public interface OptionRepository extends JpaRepository<Option, Long> {

    /** The option only if it belongs to the given poll. */
    Optional<Option> findByIdAndPoll_Id(Long id, Long pollId);

    /** A poll's options in the order they were created. */
    List<Option> findByPoll_IdOrderByIdAsc(Long pollId);
}
