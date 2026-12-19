package com.ato.containment.logging;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RequestLoggingFilterTest {

    @Test
    void safePath_masksUuidPathSegments() {
        String path = "/api/recovery/bed10c3c-4c58-4e18-be88-451423e6ac8e/verify";

        assertThat(RequestLoggingFilter.safePath(path)).isEqualTo("/api/recovery/{id}/verify");
        assertThat(RequestLoggingFilter.safePath(path)).doesNotContain("bed10c3c-4c58-4e18-be88-451423e6ac8e");
    }

    @Test
    void safePath_preservesPathsWithoutIdentifiers() {
        assertThat(RequestLoggingFilter.safePath("/api/health")).isEqualTo("/api/health");
        assertThat(RequestLoggingFilter.safePath(null)).isEmpty();
    }
}
