package com.psoft.arena.repository;

import com.psoft.arena.model.Feedback;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface FeedbackRepository extends JpaRepository<Feedback, Long> {

    // Do mais recente para o mais antigo (o id desempata)
    List<Feedback> findBySubmissaoIdOrderByDataHoraDescIdDesc(Long submissaoId);

    List<Feedback> findByAtividadeIdInOrderByDataHoraDescIdDesc(Collection<Long> atividadeIds);
}
