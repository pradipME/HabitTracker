package com.habitflow.habitflow.exception;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerAdviceTest {

    private final GlobalExceptionHandlerAdvice advice = new GlobalExceptionHandlerAdvice();
    private final MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/test");

    @Test
    void responseStatusExceptionReasonIsNotReflectedToTheClient() {
        ResponseEntity<ApiError> response = advice.handleResponseStatusException(
                new ResponseStatusException(HttpStatus.BAD_GATEWAY, "SECRET upstream detail"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_GATEWAY);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().message()).isEqualTo("Request could not be completed");
        assertThat(response.getBody().detail()).doesNotContain("SECRET", "upstream detail");
    }

    @Test
    void upstreamResponseBodyIsNotReflectedToTheClient() {
        HttpClientErrorException upstream = HttpClientErrorException.create(
                HttpStatus.BAD_GATEWAY,
                "SECRET status text",
                new HttpHeaders(),
                "SECRET response body".getBytes(StandardCharsets.UTF_8),
                StandardCharsets.UTF_8
        );

        ResponseEntity<ApiError> response = advice.handleHttpStatusCodeException(upstream, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_GATEWAY);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().message()).isEqualTo("Upstream service error");
        assertThat(response.getBody().detail()).doesNotContain("SECRET", "response body");
    }
}
