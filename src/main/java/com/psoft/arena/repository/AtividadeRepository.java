package com.psoft.arena.repository;

import com.psoft.arena.model.Atividade;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AtividadeRepository extends JpaRepository<Atividade, Long> {

    List<Atividade> findByTurmaEstudantesMatriculaOrderByPrazoSubmissaoAsc(String matricula);

    List<Atividade> findByTurmaIdOrderByPrazoSubmissaoAscIdAsc(Long turmaId);

    @EntityGraph(attributePaths = {"turma"})
    List<Atividade> findByIdIn(Collection<Long> ids);

    @EntityGraph(attributePaths = {
            "problema",
            "estrategia",
            "modeloPadrao",
            "modelosAdicionais"
    })
    Optional<Atividade> findParaAvaliacaoById(Long id);

    @EntityGraph(attributePaths = {"turma", "turma.estudantes"})
    Optional<Atividade> findComTurmaEEstudantesById(Long id);

    boolean existsByModeloPadrao_Id(Long modeloId);

    boolean existsByModelosAdicionais_Id(Long modeloId);
}
