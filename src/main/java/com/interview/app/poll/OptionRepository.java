package com.interview.app.poll;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/** REPOSITORY: the only code that talks to the {@code poll_options} table. */
public interface OptionRepository extends JpaRepository<Option, Long> {

    /** A poll's options in the order they were created. */
    List<Option> findByPoll_IdOrderByIdAsc(Long pollId);

    /** The option only if it belongs to the given poll. */
    Optional<Option> findByIdAndPoll_Id(Long id, Long pollId);

    /**
     * Vote count per option of a poll, in option order. LEFT JOIN keeps options with no results, and
     * {@code count(r.id)} counts only matched rows, so those options come back with 0.
     */
    @Query("""
            select o.id as optionId, o.text as text, count(r.id) as votes
            from Option o left join Result r on r.selectedOption = o
            where o.poll.id = :pollId
            group by o.id, o.text
            order by o.id""")
    List<OptionVoteCount> countVotesByPoll(@Param("pollId") Long pollId);

    /** Row shape for {@link #countVotesByPoll}. */
    interface OptionVoteCount {
        Long getOptionId();
        String getText();
        Long getVotes();
    }
}
