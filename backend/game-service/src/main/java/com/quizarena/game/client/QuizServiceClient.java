package com.quizarena.game.client;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Component
public class QuizServiceClient {
    private final RestClient restClient;
    private final String serviceToken;

    public QuizServiceClient(Environment environment) {
        this.restClient = RestClient.create(
                environment.getRequiredProperty("QUIZ_SERVICE_URL"));
        this.serviceToken = environment.getRequiredProperty("INTERNAL_SERVICE_TOKEN");
    }

    public List<QuizQuestionResponse> getQuestionSnapshots(String quizId) {
        List<QuizQuestionResponse> questions;
        try {
            questions = restClient.get()
                    .uri("/internal/quizzes/{quizId}/questions", quizId)
                    .header("X-Internal-Service-Token", serviceToken)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {
                    });
        } catch (RestClientResponseException exception) {
            if (exception.getStatusCode().value() == HttpStatus.NOT_FOUND.value()) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Quiz not found", exception);
            }
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY, "Quiz Service rejected the snapshot request", exception);
        } catch (ResourceAccessException exception) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE, "Quiz Service is unavailable", exception);
        }
        if (questions == null) {
            throw new IllegalStateException("Quiz Service returned an empty response body");
        }
        return questions;
    }
}
