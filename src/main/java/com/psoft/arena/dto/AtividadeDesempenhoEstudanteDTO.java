package com.psoft.arena.dto;

import com.psoft.arena.model.StatusAtividade;
import com.psoft.arena.model.StatusSubmissao;

import java.time.OffsetDateTime;

// Situação do estudante em uma atividade da turma (US16).
// Sem submissão: quantidadeSubmissoes = 0 e statusUltimaSubmissao nulo.
// A nota só vem preenchida quando há resultado de avaliação disponível.
public record AtividadeDesempenhoEstudanteDTO(
        Long atividadeId,
        String tituloAtividade,
        StatusAtividade statusAtividade,
        OffsetDateTime prazoSubmissao,
        int quantidadeSubmissoes,
        StatusSubmissao statusUltimaSubmissao,
        Double nota) {
}
