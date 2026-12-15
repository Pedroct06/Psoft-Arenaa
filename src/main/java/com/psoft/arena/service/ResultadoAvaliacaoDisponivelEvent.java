package com.psoft.arena.service;

public record ResultadoAvaliacaoDisponivelEvent(
        Long submissaoId,
        Long estudanteId
) {
}
