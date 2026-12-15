package com.psoft.arena.repository;

import com.psoft.arena.model.Atividade;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AtividadeRepository extends JpaRepository<Atividade, Long> {

    List<Atividade> findByTurmaEstudantesMatriculaOrderByPrazoSubmissaoAsc(String matricula);

    // Carrega a turma junto: o histórico do estudante mostra o código e o nome da turma
    @EntityGraph(attributePaths = {"turma"})
    List<Atividade> findByIdIn(Collection<Long> ids);

    // Já traz problema e estratégia, senão dá LazyInitializationException na thread da fila
    @EntityGraph(attributePaths = {"problema", "estrategia"})
    Optional<Atividade> findParaAvaliacaoById(Long id);

    // US15: carrega turma e seus estudantes para cálculo de desempenho sem LazyInitializationException
    @EntityGraph(attributePaths = {"turma", "turma.estudantes"})
    Optional<Atividade> findComTurmaEEstudantesById(Long id);

    // US20: busca todas as atividades da turma ordenadas por prazo e identificador
    List<Atividade> findByTurmaIdOrderByPrazoSubmissaoAscIdAsc(Long turmaId);

}