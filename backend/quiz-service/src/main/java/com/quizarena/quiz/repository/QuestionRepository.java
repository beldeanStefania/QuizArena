package com.quizarena.quiz.repository;

import com.quizarena.quiz.model.Question;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface QuestionRepository extends JpaRepository<Question, String> {
    List<Question> findAllByQuizId(String quizId);

    List<Question> findAllByQuizIdOrderByIdAsc(String quizId);
}
