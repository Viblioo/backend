package com.revibe.backend.infrastructure.adapters.input.rest.logging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.servlet.ServletException;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class RequestLoggingFilterTest {

    private final RequestLoggingFilter filter = new RequestLoggingFilter();

    @Test
    void generatesARequestIdVisibleDuringTheRequestAndReturnsIt() throws Exception {
        var seen = new AtomicReference<String>();
        var response = new MockHttpServletResponse();

        filter.doFilter(new MockHttpServletRequest("GET", "/api/v1/events"), response,
                new MockFilterChain(new jakarta.servlet.http.HttpServlet() {
                }, (req, res, chain) -> seen.set(MDC.get(LogContext.REQUEST_ID))));

        assertThat(seen.get()).matches("[0-9a-f]{16}");
        assertThat(response.getHeader(RequestLoggingFilter.REQUEST_ID_HEADER)).isEqualTo(seen.get());
    }

    @Test
    void reusesAReasonableIncomingRequestId() throws Exception {
        var request = new MockHttpServletRequest("GET", "/api/v1/events");
        request.addHeader(RequestLoggingFilter.REQUEST_ID_HEADER, "app-1234abcd");
        var response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertThat(response.getHeader(RequestLoggingFilter.REQUEST_ID_HEADER)).isEqualTo("app-1234abcd");
    }

    @Test
    void ignoresAnIncomingRequestIdThatCouldForgeLogLines() throws Exception {
        var request = new MockHttpServletRequest("GET", "/api/v1/events");
        request.addHeader(RequestLoggingFilter.REQUEST_ID_HEADER, "x\nINFO falso");
        var response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertThat(response.getHeader(RequestLoggingFilter.REQUEST_ID_HEADER)).matches("[0-9a-f]{16}");
    }

    @Test
    void clearsTheLogContextAfterwardsEvenIfTheRequestFails() {
        var request = new MockHttpServletRequest("POST", "/api/v1/events");

        assertThatThrownBy(() -> filter.doFilter(request, new MockHttpServletResponse(), (req, res) -> {
            LogContext.setUser(UUID.randomUUID());
            throw new ServletException("boom");
        })).isInstanceOf(ServletException.class);

        assertThat(MDC.get(LogContext.REQUEST_ID)).isNull();
        assertThat(MDC.get(LogContext.USER_ID)).isNull();
    }
}
