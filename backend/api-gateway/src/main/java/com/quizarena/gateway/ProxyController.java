package com.quizarena.gateway;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import com.quizarena.platform.ApiAuthFilter;

@Controller
public class ProxyController {
    private static final java.util.logging.Logger LOG = java.util.logging.Logger.getLogger(ProxyController.class.getName());
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final Map<String, String> routes = Map.of(
            "quizzes", ApiAuthFilter.required("QUIZ_SERVICE_URL"),
            "games", ApiAuthFilter.required("GAME_SERVICE_URL"),
            "notifications", ApiAuthFilter.required("NOTIFICATION_SERVICE_URL"),
            "analytics", ApiAuthFilter.required("ANALYTICS_SERVICE_URL"));

    @RequestMapping("/api/{*path}")
    public ResponseEntity<StreamingResponseBody> proxy(HttpServletRequest request,
                                                      HttpServletResponse response) throws IOException {
        String path = request.getServletPath();
        String[] parts = path.split("/");
        String upstream = parts.length > 2 ? routes.get(parts[2]) : null;
        if (upstream == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown API route");
        }
        String query = request.getQueryString();
        HttpRequest.Builder builder = HttpRequest.newBuilder(
                        URI.create(upstream + path + (query == null ? "" : "?" + query)))
                .header("Authorization", request.getHeader("Authorization"))
                .timeout(Duration.ofMinutes(31))
                .method(request.getMethod(), HttpRequest.BodyPublishers.ofByteArray(
                        request.getInputStream().readAllBytes()));
        String contentType = request.getContentType();
        if (contentType != null) {
            builder.header("Content-Type", contentType);
        }
        HttpResponse<InputStream> result;
        try {
            result = client.send(builder.build(), HttpResponse.BodyHandlers.ofInputStream());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Upstream interrupted", exception);
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Service unavailable", exception);
        }
        HttpHeaders headers = new HttpHeaders();
        boolean stream = path.startsWith("/api/notifications/");
        if (stream) LOG.fine("Notification upstream connected: " + result.statusCode());
        result.headers().firstValue("content-type").ifPresent(value -> headers.set("Content-Type", value));
        headers.set("Cache-Control", "no-store");
        headers.set("X-Accel-Buffering", "no");
        headers.set("X-Gateway-Instance", System.getenv().getOrDefault("HOSTNAME", "local"));
        StreamingResponseBody body = output -> {
            if (stream) LOG.fine("Notification downstream streaming started");
            try (InputStream input = result.body()) {
                byte[] buffer = new byte[8192];
                int count;
                while ((count = input.read(buffer)) != -1) {
                    output.write(buffer, 0, count);
                    output.flush();
                    response.flushBuffer();
                }
            }
        };
        return new ResponseEntity<>(body, headers, result.statusCode());
    }
}
