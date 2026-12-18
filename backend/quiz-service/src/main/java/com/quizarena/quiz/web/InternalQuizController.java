package com.quizarena.quiz.web;

import com.quizarena.quiz.dto.AnswerOptionSnapshotDto;
import com.quizarena.quiz.dto.QuestionSnapshotDto;
import com.quizarena.quiz.model.AnswerOption;
import com.quizarena.quiz.model.Question;
import com.quizarena.quiz.repository.AnswerOptionRepository;
import com.quizarena.quiz.repository.QuestionRepository;
import com.quizarena.quiz.repository.QuizRepository;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;

@RestController
public class InternalQuizController {
    private final QuizRepository quizRepository;
    private final QuestionRepository questionRepository;
    private final AnswerOptionRepository answerOptionRepository;
    private final Environment environment;

    public InternalQuizController(QuizRepository quizRepository,
                                  QuestionRepository questionRepository,
                                  AnswerOptionRepository answerOptionRepository,
                                  Environment environment) {
        this.quizRepository = quizRepository;
        this.questionRepository = questionRepository;
        this.answerOptionRepository = answerOptionRepository;
        this.environment = environment;
    }

    @GetMapping("/internal/quizzes/{quizId}/questions")
    public List<QuestionSnapshotDto> getQuestionSnapshots(
            @PathVariable("quizId") String quizId,
            @RequestHeader(value = "X-Internal-Service-Token", required = false) String token) {
        String expectedToken = environment.getRequiredProperty("INTERNAL_SERVICE_TOKEN");
        if (token == null || !MessageDigest.isEqual(
                token.getBytes(StandardCharsets.UTF_8),
                expectedToken.getBytes(StandardCharsets.UTF_8))) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid service token");
        }
        if (!quizRepository.existsById(quizId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Quiz not found: " + quizId);
        }

        List<Question> questions = questionRepository.findAllByQuizIdOrderByIdAsc(quizId);
        if (questions.isEmpty()) {
            return List.of();
        }

        List<String> questionIds = questions.stream().map(Question::getId).toList();
        List<AnswerOption> options = answerOptionRepository.findAllByQuestionIdIn(questionIds);
        return questions.stream().map(question -> new QuestionSnapshotDto(
                question.getId(),
                question.getText(),
                options.stream()
                        .filter(option -> option.getQuestionId().equals(question.getId()))
                        .map(option -> new AnswerOptionSnapshotDto(
                                option.getId(), option.getText(), option.isCorrect()))
                        .toList()
        )).toList();
    }
}
