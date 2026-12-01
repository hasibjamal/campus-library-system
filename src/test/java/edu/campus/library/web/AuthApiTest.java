package edu.campus.library.web;

import edu.campus.library.App;
import edu.campus.library.infra.persistence.InMemoryRepositoryFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;

import static edu.campus.library.TestFixtures.DAY;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Login, logout and protected endpoints over real HTTP. */
class AuthApiTest {
    private final HttpClient http = HttpClient.newHttpClient();
    private ApiServer server;

    @BeforeEach
    void start() {
        server = App.startWeb(new InMemoryRepositoryFactory(), DAY, 0,
                new PrintStream(new ByteArrayOutputStream(), true, StandardCharsets.UTF_8), "memory", "secret-pass");
    }

    @AfterEach
    void stop() {
        server.stop();
    }

    private HttpResponse<String> call(String method, String path, String body, String cookieToken, String bearer) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://localhost:" + server.port() + path));
        if (body != null) {
            b.header("Content-Type", "application/json");
        }
        if (cookieToken != null) {
            b.header("Cookie", ApiServer.SESSION_COOKIE + "=" + cookieToken);
        }
        if (bearer != null) {
            b.header("Authorization", "Bearer " + bearer);
        }
        HttpRequest.BodyPublisher pub = body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body);
        return http.send(b.method(method, pub).build(), HttpResponse.BodyHandlers.ofString());
    }

    private String login() throws Exception {
        HttpResponse<String> r = call("POST", "/api/auth/login", "{\"username\":\"librarian\",\"password\":\"secret-pass\"}", null, null);
        assertEquals(200, r.statusCode());
        return r.body().replaceAll(".*\"token\":\"([^\"]+)\".*", "$1");
    }

    @Test
    void loginSetsAnHttpOnlyCookieAndMeReturnsTheUser() throws Exception {
        HttpResponse<String> bad = call("POST", "/api/auth/login", "{\"username\":\"librarian\",\"password\":\"nope\"}", null, null);
        assertEquals(401, bad.statusCode());
        assertTrue(bad.body().contains("Wrong username or password"));

        HttpResponse<String> ok = call("POST", "/api/auth/login", "{\"username\":\"Librarian\",\"password\":\"secret-pass\"}", null, null);
        assertEquals(200, ok.statusCode());
        String cookie = ok.headers().firstValue("Set-Cookie").orElseThrow();
        assertTrue(cookie.startsWith(ApiServer.SESSION_COOKIE + "=") && cookie.contains("HttpOnly") && cookie.contains("SameSite=Strict"), cookie);

        String token = login();
        assertTrue(call("GET", "/api/auth/me", null, token, null).body().contains("\"username\":\"librarian\""));
        assertTrue(call("GET", "/api/auth/me", null, null, token).body().contains("\"username\":\"librarian\""), "bearer token also works");
        assertEquals(401, call("GET", "/api/auth/me", null, null, null).statusCode());

        assertEquals(204, call("POST", "/api/auth/logout", null, token, null).statusCode());
        assertEquals(401, call("GET", "/api/auth/me", null, token, null).statusCode());
    }

    @Test
    void apiNeedsLoginButHealthAndPagesStayOpen() throws Exception {
        HttpResponse<String> blocked = call("GET", "/api/books", null, null, null);
        assertEquals(401, blocked.statusCode());
        assertTrue(blocked.body().contains("Please log in"));
        assertEquals(401, call("POST", "/api/members", "{\"name\":\"X\",\"email\":\"x@y\",\"type\":\"STUDENT\"}", null, null).statusCode());
        assertEquals(401, call("GET", "/api/books", null, "forged-token", null).statusCode());

        assertEquals(200, call("GET", "/api/health", null, null, null).statusCode());
        assertEquals(200, call("GET", "/api/openapi.json", null, null, null).statusCode(), "the API description is public");
        assertEquals(200, call("GET", "/", null, null, null).statusCode());

        String token = login();
        assertEquals(200, call("GET", "/api/books", null, token, null).statusCode());
        assertEquals(201, call("POST", "/api/members", "{\"name\":\"New Reader\",\"email\":\"n@campus.edu\",\"type\":\"STUDENT\"}", token, null).statusCode());
    }
}
