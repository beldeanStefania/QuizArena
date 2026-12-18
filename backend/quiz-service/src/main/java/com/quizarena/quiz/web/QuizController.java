package com.quizarena.quiz.web;

import com.quizarena.quiz.dto.QuestionDto;
import com.quizarena.quiz.dto.QuizDto;
import com.quizarena.quiz.model.Quiz;
import com.quizarena.quiz.service.QuizService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.security.Principal;

@RestController
public class QuizController {

    private final QuizService quizService;

    public QuizController(QuizService quizService) {
        this.quizService = quizService;
    }

    @GetMapping("/api/quizzes")
    public List<Quiz> getAllQuizzes() {
        return quizService.findAll();
    }

    @GetMapping("/api/quizzes/{quizId}")
    public Quiz getQuizById(@PathVariable("quizId") String quizId) {
        return quizService.findById(quizId)
                .orElseThrow(() -> notFound(quizId));
    }

    @PostMapping("/api/quizzes")
    public Quiz createQuiz(@RequestBody QuizDto quizDto, Principal user) {
        return quizService.create(quizDto.getTitle(), quizDto.getDescription(), user.getName(), quizDto.getStatus());
    }

    @PutMapping("/api/quizzes/{quizId}")
    public Quiz updateQuiz(@PathVariable("quizId") String quizId, @RequestBody QuizDto quizDto, Principal user) {
        requireOwner(quizId, user);
        return quizService.update(quizId, quizDto.getTitle(), quizDto.getDescription(),
                        user.getName(), quizDto.getStatus())
                .orElseThrow(() -> notFound(quizId));
    }

    @DeleteMapping("/api/quizzes/{quizId}")
    public ResponseEntity<Void> deleteQuiz(@PathVariable("quizId") String quizId, Principal user) {
        requireOwner(quizId, user);
        if (!quizService.delete(quizId)) {
            throw notFound(quizId);
        }
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/api/quizzes/{quizId}/questions")
    public void addQuestionToQuiz(@PathVariable("quizId") String quizId, @RequestBody QuestionDto questionDto, Principal user) {
        requireOwner(quizId, user);
        quizService.addQuestionToQuiz(quizId, questionDto);
    }

    private void requireOwner(String quizId, Principal user) {
        Quiz quiz = quizService.findById(quizId).orElseThrow(() -> notFound(quizId));
        if (!quiz.getOwnerId().equals(user.getName())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the quiz owner can modify it");
        }
    }

    private ResponseStatusException notFound(String quizId) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Quiz not found: " + quizId);
    }
}
