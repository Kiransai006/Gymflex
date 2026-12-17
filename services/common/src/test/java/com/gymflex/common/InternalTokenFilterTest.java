package com.gymflex.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.servlet.FilterChain;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class InternalTokenFilterTest {
    private static final String TOKEN = "0123456789abcdef01234567";

    @Test
    void rejectsShortConfiguredToken() {
        assertThrows(IllegalStateException.class, () -> new InternalTokenFilter("short"));
    }

    @Test
    void onlyFiltersInternalPaths() {
        InternalTokenFilter filter = new InternalTokenFilter(TOKEN);
        MockHttpServletRequest internal = new MockHttpServletRequest();
        internal.setRequestURI("/internal/gyms");
        MockHttpServletRequest publicRequest = new MockHttpServletRequest();
        publicRequest.setRequestURI("/api/gyms");

        assertFalse(filter.shouldNotFilter(internal));
        assertTrue(filter.shouldNotFilter(publicRequest));
    }

    @Test
    void allowsMatchingToken() throws Exception {
        InternalTokenFilter filter = new InternalTokenFilter(TOKEN);
        MockHttpServletRequest request = internalRequest(TOKEN);
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean continued = new AtomicBoolean();
        FilterChain chain = (req, res) -> continued.set(true);

        filter.doFilterInternal(request, response, chain);

        assertTrue(continued.get());
        assertEquals(200, response.getStatus());
    }

    @Test
    void rejectsMissingOrIncorrectTokenWithoutCallingChain() throws Exception {
        InternalTokenFilter filter = new InternalTokenFilter(TOKEN);
        for (String token : new String[] {null, "incorrect-token-value-123"}) {
            MockHttpServletRequest request = internalRequest(token);
            MockHttpServletResponse response = new MockHttpServletResponse();
            AtomicBoolean continued = new AtomicBoolean();

            filter.doFilterInternal(request, response, (req, res) -> continued.set(true));

            assertEquals(401, response.getStatus());
            assertFalse(continued.get());
        }
    }

    private static MockHttpServletRequest internalRequest(String token) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI("/internal/gyms");
        if (token != null) request.addHeader(InternalTokenFilter.HEADER, token);
        return request;
    }
}
