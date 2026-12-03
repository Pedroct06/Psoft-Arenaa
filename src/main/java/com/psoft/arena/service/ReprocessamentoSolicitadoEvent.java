package com.psoft.arena.service;

public record ReprocessamentoSolicitadoEvent(
        Long submissaoId,
        Long estudanteId
) {
}
