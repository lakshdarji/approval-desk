package io.github.lakshdarji.approvals.request;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

/** Errors the caller can act on. Spring turns each into an RFC 9457 problem response. */
abstract class RequestProblem extends ErrorResponseException {
    private RequestProblem(HttpStatus status, String detail) {
        super(status, ProblemDetail.forStatusAndDetail(status, detail), null);
    }

    static class Invalid extends RequestProblem {
        Invalid(String detail) { super(HttpStatus.BAD_REQUEST, detail); }
    }
    static class NotAllowed extends RequestProblem {
        NotAllowed(String detail) { super(HttpStatus.FORBIDDEN, detail); }
    }
    static class NotFound extends RequestProblem {
        NotFound() { super(HttpStatus.NOT_FOUND, "Request not found."); }
    }
    static class Conflict extends RequestProblem {
        Conflict(String detail) { super(HttpStatus.CONFLICT, detail); }
    }
}
