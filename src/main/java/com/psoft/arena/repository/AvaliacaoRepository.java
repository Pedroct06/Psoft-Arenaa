package com.psoft.arena.repository;

import com.psoft.arena.model.Avaliacao;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AvaliacaoRepository extends JpaRepository<Avaliacao, Long> {

    Optional<Avaliacao> findBySubmissaoId(Long submissaoId);

    // Busca em lote para o histórico do estudante (evita uma consulta por submissão)
    List<Avaliacao> findBySubmissaoIdIn(Collection<Long> submissaoIds);
}
