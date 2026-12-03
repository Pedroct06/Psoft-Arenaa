package com.psoft.arena.dto;

import com.psoft.arena.model.StatusSubmissao;

import java.time.LocalDateTime;

// Uma linha do histórico de submissões do estudante (US13).
// A nota só vem preenchida quando o resultado da avaliação está disponível.
public record SubmissaoResumoResponseDTO(
        Long submissaoId,
        Long atividadeId,
        String tituloAtividade,
        String codigoTurma,
        String nomeTurma,
        int versao,
        LocalDateTime dataHora,
        StatusSubmissao status,
        Double nota) {
}
