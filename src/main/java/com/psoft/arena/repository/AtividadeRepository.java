package com.psoft.arena.repository;

import com.psoft.arena.model.Atividade;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AtividadeRepository extends JpaRepository<Atividade, Long> {

    List<Atividade> findByTurmaEstudantesMatriculaOrderByPrazoSubmissaoAsc(String matricula);

    // US16: atividades de uma turma, pelo prazo (id desempata)
    List<Atividade> findByTurmaIdOrderByPrazoSubmissaoAscIdAsc(Long turmaId);

    // Carrega a turma junto: o histórico do estudante mostra o código e o nome da turma
    @EntityGraph(attributePaths = {"turma"})
    List<Atividade> findByIdIn(Collection<Long> ids);

    // Já traz problema, estratégia e os modelos, senão dá LazyInitializationException na thread da fila
    @EntityGraph(attributePaths = {
            "problema",
            "estrategia",
            "modeloPadrao",
            "modelosAdicionais"
    })
    Optional<Atividade> findParaAvaliacaoById(Long id);

    // US15: carrega turma e seus estudantes para cálculo de desempenho sem LazyInitializationException
    @EntityGraph(attributePaths = {"turma", "turma.estudantes"})
    Optional<Atividade> findComTurmaEEstudantesById(Long id);

    boolean existsByModeloPadrao_Id(Long modeloId);

    boolean existsByModelosAdicionais_Id(Long modeloId);
}
