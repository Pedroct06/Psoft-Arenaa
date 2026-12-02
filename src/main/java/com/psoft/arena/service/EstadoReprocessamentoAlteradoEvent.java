package com.psoft.arena.service;

import com.psoft.arena.model.StatusSubmissao;

public record EstadoReprocessamentoAlteradoEvent(
        Long submissaoId,
        Long estudanteId,
        StatusSubmissao status
) {
}
