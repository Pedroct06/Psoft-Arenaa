package com.psoft.arena.dto;

import com.psoft.arena.model.StatusSubmissao;

// Desempenho individual de um estudante em uma atividade concluída (US15).
// Reaproveita ResultadoAvaliacaoResponseDTO quando há avaliação concluída; caso contrário, nota e resultado ficam nulos.
public record DesempenhoEstudanteResponseDTO(
        Long estudanteId,
        String nome,
        String matricula,
        String email,
        boolean realizouSubmissao,
        int quantidadeSubmissoes,
        Integer versaoAvaliada,
        StatusSubmissao statusUltimaSubmissao,
        boolean avaliacaoConcluida,
        Double nota,
        ResultadoAvaliacaoResponseDTO resultadoAvaliacao) {
}
