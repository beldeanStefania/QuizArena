package com.quizarena.platform;

import org.springframework.http.HttpStatus;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.server.ResponseStatusException;

public final class Membership {
    private final RestClient client = RestClient.create(ApiAuthFilter.required("GAME_SERVICE_URL"));

    public void require(String gameId, String userId) {
        try {
            client.get().uri("/internal/games/{gameId}/membership?userId={userId}", gameId, userId)
                    .header("X-Internal-Service-Token", ApiAuthFilter.required("INTERNAL_SERVICE_TOKEN"))
                    .retrieve().toBodilessEntity();
        } catch (RestClientResponseException exception) {
            if (exception.getStatusCode().value() == 403 || exception.getStatusCode().value() == 404) {
                throw new ResponseStatusException(exception.getStatusCode(), "Game access denied", exception);
            }
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Membership check failed", exception);
        } catch (ResourceAccessException exception) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Game service unavailable", exception);
        }
    }
}
