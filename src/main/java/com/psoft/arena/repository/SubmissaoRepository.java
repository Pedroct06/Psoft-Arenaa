package com.psoft.arena.repository;

import com.psoft.arena.model.StatusSubmissao;
import com.psoft.arena.model.Submissao;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface SubmissaoRepository extends JpaRepository<Submissao, Long> {

    int countByEstudanteIdAndAtividadeId(Long estudanteId, Long atividadeId);

    List<Submissao> findByEstudanteIdAndAtividadeIdOrderByVersaoAsc(Long estudanteId, Long atividadeId);

    List<Submissao> findByAtividadeIdOrderByVersaoAsc(Long atividadeId);

    // US16: submissões do estudante em várias atividades de uma vez
    List<Submissao> findByEstudanteIdAndAtividadeIdInOrderByVersaoAsc(
            Long estudanteId, Collection<Long> atividadeIds);

    Optional<Submissao> findByIdAndEstudanteIdAndAtividadeId(Long id, Long estudanteId, Long atividadeId);

    List<Submissao> findByStatus(StatusSubmissao status);

    // US13: histórico do estudante, da mais recente para a mais antiga
    List<Submissao> findByEstudanteIdOrderByDataHoraSubmissaoDescIdDesc(Long estudanteId);

    List<Submissao> findByEstudanteIdAndAtividadeIdOrderByDataHoraSubmissaoDescIdDesc(
            Long estudanteId, Long atividadeId);

    Optional<Submissao> findByIdAndEstudanteId(Long id, Long estudanteId);

    // US14: submissões de uma atividade, vistas pelo professor
    List<Submissao> findByAtividadeIdOrderByDataHoraSubmissaoDescIdDesc(Long atividadeId);

    List<Submissao> findByAtividadeIdAndStatusOrderByDataHoraSubmissaoDescIdDesc(
            Long atividadeId, StatusSubmissao status);

    Optional<Submissao> findByIdAndAtividadeId(Long id, Long atividadeId);

    List<Submissao> findByAtividadeIdInOrderByVersaoAsc(Collection<Long> atividadeIds);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM Submissao s WHERE s.id = :id AND s.atividadeId = :atividadeId")
    Optional<Submissao> buscarParaReprocessamento(
            @Param("id") Long id,
            @Param("atividadeId") Long atividadeId
    );

    List<Submissao> findByAtividadeIdIn(Collection<Long> atividadeIds);
}
