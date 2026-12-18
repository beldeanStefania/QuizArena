package com.quizarena.quiz.repository;

import com.quizarena.quiz.model.AnswerOption;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface AnswerOptionRepository extends JpaRepository<AnswerOption, String> {
    List<AnswerOption> findAllByQuestionIdIn(Collection<String> questionIds);
}
