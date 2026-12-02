package com.psoft.arena.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Component
public class ReprocessamentoSolicitadoListener {

    private static final Logger log = LoggerFactory.getLogger(ReprocessamentoSolicitadoListener.class);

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
        // Se a notificação falhar, a submissão ainda precisa ser enfileirada (senão fica parada em EM_FILA)
        try {
            notificacaoService.registrar(
                    evento.estudanteId(),
                    evento.submissaoId(),
                    "A submissão " + evento.submissaoId()
                            + " foi adicionada à fila para reprocessamento.");
        } catch (RuntimeException ex) {
            log.warn("Não foi possível notificar o reprocessamento da submissão {}: {}",
                    evento.submissaoId(), ex.getMessage());
        }

        executor.execute(() ->
                processarService.processarReprocessamento(evento.submissaoId()));
    }
}
