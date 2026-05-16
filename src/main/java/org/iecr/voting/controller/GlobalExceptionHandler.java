package org.iecr.voting.controller;

import org.iecr.voting.dto.ApiError;
import org.iecr.voting.exception.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.LocalDateTime;
import java.util.stream.Collectors;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler({
            GatheringNotFoundException.class,
            VoterNotFoundException.class,
            VotingItemNotFoundException.class,
            VotingOptionNotFoundException.class
    })
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ApiError handleNotFound(RuntimeException ex) {
        return new ApiError(404, "Not Found", ex.getMessage(), LocalDateTime.now());
    }

    @ExceptionHandler({
            AlreadyVotedException.class,
            VoterAlreadyCheckedInException.class
    })
    @ResponseStatus(HttpStatus.CONFLICT)
    public ApiError handleConflict(RuntimeException ex) {
        return new ApiError(409, "Conflict", ex.getMessage(), LocalDateTime.now());
    }

    @ExceptionHandler({
            VotingNotOpenException.class,
            InvalidGatheringStateException.class,
            QuorumNotMetException.class,
            IllegalStateException.class
    })
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiError handleBadRequest(RuntimeException ex) {
        return new ApiError(400, "Bad Request", ex.getMessage(), LocalDateTime.now());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiError handleValidation(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(fe -> fe.getDefaultMessage())
                .collect(Collectors.joining("; "));
        return new ApiError(400, "Bad Request", message, LocalDateTime.now());
    }
}
