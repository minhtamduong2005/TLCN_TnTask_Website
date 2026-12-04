package com.tntask.common.ratelimit;

import com.tntask.common.exception.AppException;
import lombok.Getter;
import org.springframework.http.HttpStatus;

/** Vượt giới hạn tần suất: 429 kèm header {@code Retry-After}. */
@Getter
public class TooManyRequestsException extends AppException {

    private final long retryAfterSeconds;

    public TooManyRequestsException(String message, long retryAfterSeconds) {
        super(message, HttpStatus.TOO_MANY_REQUESTS);
        this.retryAfterSeconds = retryAfterSeconds;
    }
}
