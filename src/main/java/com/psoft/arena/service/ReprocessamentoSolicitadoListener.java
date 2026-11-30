package com.psoft.arena.service;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Component
public class ReprocessamentoSolicitadoListener {

    private final NotificacaoService notificacaoService;
    private final ProcessarSubmissaoService processarService;
    private final ThreadPoolTaskExecutor executor;

    public ReprocessamentoSolicitadoListener(
            NotificacaoService notificacaoService,
            ProcessarSubmissaoService processarService,
            @Qualifier("filaSubmissaoExecutor") ThreadPoolTaskExecutor executor) {
        this.notificacaoService = notificacaoService;
        this.processarService = processarService;
        this.executor = executor;
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void aoSolicitarReprocessamento(ReprocessamentoSolicitadoEvent evento) {
        notificacaoService.registrar(
                evento.estudanteId(),
                evento.submissaoId(),
                "A submissão " + evento.submissaoId()
                        + " foi adicionada à fila para reprocessamento.");

        executor.execute(() ->
                processarService.processarReprocessamento(evento.submissaoId()));
    }
}
