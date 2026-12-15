package com.psoft.arena.dto;

import java.time.LocalDateTime;

public record FeedbackResponseDTO(
        Long id,
        Long avaliacaoId,
        Long submissaoId,
        Long atividadeId,
        Long estudanteId,
        String nomeEstudante,
        String matricula,
        String comentario,
        boolean concorda,
        LocalDateTime dataHora) {
}
