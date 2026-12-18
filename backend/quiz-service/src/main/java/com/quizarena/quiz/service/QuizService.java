package com.quizarena.quiz.service;

import com.quizarena.quiz.dto.AnswerOptionDto;
import com.quizarena.quiz.dto.QuestionDto;
import com.quizarena.quiz.model.AnswerOption;
import com.quizarena.quiz.model.Question;
import com.quizarena.quiz.model.Quiz;
import com.quizarena.quiz.repository.QuestionRepository;
import com.quizarena.quiz.repository.QuizRepository;
import com.quizarena.quiz.repository.AnswerOptionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class QuizService {

    private final QuizRepository quizRepository;
    private final QuestionRepository questionRepository;
    private final AnswerOptionRepository answerOptionRepository;


    public QuizService(QuizRepository quizRepository, QuestionRepository questionRepository,
                       AnswerOptionRepository answerOptionRepository) {
        this.quizRepository = quizRepository;
        this.questionRepository = questionRepository;
        this.answerOptionRepository = answerOptionRepository;
    }

    @Transactional
    public List<Quiz> findAll() {
        return quizRepository.findAll();
    }

    @Transactional
    public Optional<Quiz> findById(String id) {
        return quizRepository.findById(id);
    }

    @Transactional
    public Quiz create(String title, String description, String ownerId, String status) {
        validateQuiz(title, status);
        return quizRepository.save(new Quiz(title, description, ownerId, status));
    }

    @Transactional
    public Optional<Quiz> update(String id, String title, String description, String ownerId, String status) {
        validateQuiz(title, status);
        return quizRepository.findById(id).map(quiz -> {
            quiz.setTitle(title);
            quiz.setDescription(description);
            quiz.setOwnerId(ownerId);
            quiz.setStatus(status);
            return quizRepository.save(quiz);
        });
    }

    private void validateQuiz(String title, String status) {
        if (title == null || title.isBlank() || title.length() > 200) {
            throw new IllegalArgumentException("Quiz title must contain 1 to 200 characters");
        }
        if (status == null || !java.util.Set.of("DRAFT", "PUBLISHED", "ARCHIVED").contains(status)) {
            throw new IllegalArgumentException("Quiz status must be DRAFT, PUBLISHED or ARCHIVED");
        }
    }

    @Transactional
    public boolean delete(String id) {
        Optional<Quiz> quiz = quizRepository.findById(id);
        if (quiz.isEmpty()) {
            return false;
        }

        List<Question> questions = questionRepository.findAllByQuizId(id);
        if (!questions.isEmpty()) {
            List<String> questionIds = questions.stream().map(Question::getId).toList();
            answerOptionRepository.deleteAll(answerOptionRepository.findAllByQuestionIdIn(questionIds));
            questionRepository.deleteAll(questions);
        }
        quizRepository.delete(quiz.get());
        return true;
    }

    @Transactional
    public Question addQuestionToQuiz(String quizId, QuestionDto question) {
        if (quizId == null || quizId.isBlank()) {
            throw new IllegalArgumentException("Quiz ID must not be blank");
        }
        if (question == null || question.getText() == null || question.getText().isBlank()) {
            throw new IllegalArgumentException("Question text must not be blank");
        }
        List<AnswerOptionDto> options = question.getOptions();
        if (options == null || options.size() != 4) {
            throw new IllegalArgumentException("A question must have exactly four options");
        }
        for (AnswerOptionDto option : options) {
            if (option == null || option.getText() == null || option.getText().isBlank()) {
                throw new IllegalArgumentException("Option text must not be blank");
            }
        }
        if (options.stream().filter(AnswerOptionDto::isCorrect).count() != 1) {
            throw new IllegalArgumentException("A question must have exactly one correct option");
        }
        quizRepository.findById(quizId)
                .orElseThrow(() -> new IllegalArgumentException("Quiz not found: " + quizId));

        Question savedQuestion = questionRepository.save(new Question(question.getText(), quizId));
        List<AnswerOption> answerOptions = options.stream()
                .map(option -> new AnswerOption(option.getText(), option.isCorrect(), savedQuestion.getId()))
                .toList();
        answerOptionRepository.saveAll(answerOptions);
        return savedQuestion;
    }

}
