package com.revibe.backend.infrastructure.adapters.input.rest;

import static org.assertj.core.api.Assertions.assertThat;

import com.revibe.backend.infrastructure.adapters.input.rest.logging.LogContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;

class GlobalExceptionHandlerTest {

    @AfterEach
    void clear() {
        MDC.clear();
    }

    @Test
    void unexpectedErrorsBecomeAGeneric500WithTheRequestId() {
        MDC.put(LogContext.REQUEST_ID, "abcd1234abcd1234");

        var problem = new GlobalExceptionHandler().handleUnexpected(
                new IllegalStateException("detalle interno que no debe salir"),
                new MockHttpServletRequest("GET", "/api/v1/events"));

        assertThat(problem.getStatus()).isEqualTo(500);
        assertThat(problem.getDetail()).doesNotContain("detalle interno");
        assertThat(problem.getProperties()).containsEntry("requestId", "abcd1234abcd1234");
    }
}
