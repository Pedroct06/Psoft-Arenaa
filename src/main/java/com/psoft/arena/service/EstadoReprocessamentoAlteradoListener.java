package com.psoft.arena.service;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class EstadoReprocessamentoAlteradoListener {

    private final NotificacaoService notificacaoService;

    public EstadoReprocessamentoAlteradoListener(
            NotificacaoService notificacaoService) {
        this.notificacaoService = notificacaoService;
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void aoAlterarEstado(EstadoReprocessamentoAlteradoEvent evento) {
        String mensagem = "A submissão " + evento.submissaoId()
                + " mudou para o estado " + evento.status() + ".";

        notificacaoService.registrar(
                evento.estudanteId(),
                evento.submissaoId(),
                mensagem);
    }
}
