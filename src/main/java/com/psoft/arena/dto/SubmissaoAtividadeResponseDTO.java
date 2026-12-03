package com.psoft.arena.dto;

import com.psoft.arena.model.StatusSubmissao;

import java.time.LocalDateTime;

// Uma submissão na consulta do professor (US14). A nota fica nula enquanto não houver resultado.
public record SubmissaoAtividadeResponseDTO(
        Long submissaoId,
        Long estudanteId,
        String nomeEstudante,
        String matricula,
        int versao,
        LocalDateTime dataHora,
        StatusSubmissao status,
        Double nota) {
}
