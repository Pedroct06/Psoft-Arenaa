package com.psoft.arena.dto;

import com.psoft.arena.model.StatusAtividade;

import java.util.List;

// Resumo do desempenho da turma em uma atividade concluída (US15).
// As métricas de notas ficam nulas quando não há nenhuma avaliação concluída.
public record DesempenhoAtividadeResponseDTO(
        Long atividadeId,
        String tituloAtividade,
        String codigoTurma,
        String nomeTurma,
        StatusAtividade statusAtividade,
        int quantidadeEstudantes,
        int quantidadeEstudantesComSubmissao,
        int quantidadeAvaliacoesConcluidas,
        Double mediaNotas,
        Double maiorNota,
        Double menorNota,
        List<DesempenhoEstudanteResponseDTO> estudantes) {
}
