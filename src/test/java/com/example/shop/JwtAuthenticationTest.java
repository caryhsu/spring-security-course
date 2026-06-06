package com.example.shop;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.*;
import org.springframework.web.client.DefaultResponseErrorHandler;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class JwtAuthenticationTest {

    @LocalServerPort
    private int port;

    private final RestTemplate restTemplate = new RestTemplate();

    {
        restTemplate.setErrorHandler(new DefaultResponseErrorHandler() {
            @Override
            public boolean hasError(HttpStatusCode statusCode) {
                return false;
            }
        });
    }

    private String url(String path) {
        return "http://localhost:" + port + path;
    }

    @Test
    void shouldLoginAndAccessApiWithToken() {
        var loginReq = Map.of("username", "admin", "password", "admin123");
        var headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        var loginEntity = new HttpEntity<>(loginReq, headers);

        var loginResp = restTemplate.exchange(
                url("/api/auth/login"), HttpMethod.POST, loginEntity, Map.class);

        assertThat(loginResp.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(loginResp.getBody()).containsKeys("token", "username", "role");

        String token = (String) loginResp.getBody().get("token");

        var apiHeaders = new HttpHeaders();
        apiHeaders.setBearerAuth(token);
        var apiEntity = new HttpEntity<>(apiHeaders);
        var productsResp = restTemplate.exchange(
                url("/api/products"), HttpMethod.GET, apiEntity, String.class);

        assertThat(productsResp.getStatusCode().is2xxSuccessful()).isTrue();
    }

    @Test
    void shouldRejectInvalidCredentials() {
        var loginReq = Map.of("username", "admin", "password", "wrong");
        var headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        var loginEntity = new HttpEntity<>(loginReq, headers);

        var loginResp = restTemplate.exchange(
                url("/api/auth/login"), HttpMethod.POST, loginEntity, String.class);

        assertThat(loginResp.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }
}