package com.gymflex.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

import jakarta.servlet.FilterChain;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class CorrelationIdFilterTest {
    private final CorrelationIdFilter filter = new CorrelationIdFilter();

    @Test
    void echoesSafeIdAndRemovesItFromMdcAfterTheRequest() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(CorrelationIdFilter.HEADER, "request-123");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = (req, res) -> assertEquals("request-123", MDC.get("correlationId"));

        filter.doFilterInternal(request, response, chain);

        assertEquals("request-123", response.getHeader(CorrelationIdFilter.HEADER));
        assertNull(MDC.get("correlationId"));
    }

    @Test
    void replacesUnsafeIdsWithGeneratedUuid() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(CorrelationIdFilter.HEADER, "bad id");
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilterInternal(request, response, (req, res) -> {});

        String id = (String) response.getHeader(CorrelationIdFilter.HEADER);
        UUID.fromString(id);
        assertFalse(id.isBlank());
        assertNull(MDC.get("correlationId"));
    }
}
