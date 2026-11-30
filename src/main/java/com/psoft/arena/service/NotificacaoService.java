package com.psoft.arena.service;

import com.psoft.arena.model.Notificacao;
import com.psoft.arena.repository.NotificacaoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class NotificacaoService {

    private final NotificacaoRepository notificacaoRepository;

    public NotificacaoService(NotificacaoRepository notificacaoRepository) {
        this.notificacaoRepository = notificacaoRepository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Notificacao registrar(
            Long estudanteId,
            Long submissaoId,
            String mensagem
    ) {
        Notificacao notificacao = new Notificacao(
                estudanteId,
                submissaoId,
                mensagem
        );

        return notificacaoRepository.save(notificacao);
    }

    @Transactional(readOnly = true)
    public List<Notificacao> consultarPorEstudante(Long estudanteId) {
        return notificacaoRepository
                .findByEstudanteIdOrderByDataHoraDesc(estudanteId);
    }
}
