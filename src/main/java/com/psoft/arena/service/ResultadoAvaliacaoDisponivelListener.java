package com.psoft.arena.service;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class ResultadoAvaliacaoDisponivelListener {

    private final NotificacaoService notificacaoService;

    public ResultadoAvaliacaoDisponivelListener(
            NotificacaoService notificacaoService
    ) {
        this.notificacaoService = notificacaoService;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void aoDisponibilizarResultado(
            ResultadoAvaliacaoDisponivelEvent evento
    ) {
        notificacaoService.registrar(
                evento.estudanteId(),
                evento.submissaoId(),
                "O resultado da submissão " + evento.submissaoId()
                        + " está disponível."
        );
    }
}
