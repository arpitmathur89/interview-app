package com.interview.app.spotify;

import com.interview.app.spotify.SongDtos.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/**
 * CONTROLLER: HTTP in/out only; delegates to {@link SongService}.
 * <pre>
 *   POST   /api/songs        create   201 | 400 | 422
 *   DELETE /api/songs/{id}   delete   204 | 400 | 404
 * </pre>
 */
@RestController
@RequestMapping("/api/songs")
public class SongController {

    private final SongService service;

    public SongController(SongService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SongResponse create(@Valid @RequestBody CreateSongRequest body) {
        return service.create(body);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
