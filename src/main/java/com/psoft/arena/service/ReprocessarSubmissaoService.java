package com.psoft.arena.service;

import com.psoft.arena.exception.AcessoNegadoException;
import com.psoft.arena.exception.ConflitoException;
import com.psoft.arena.exception.RecursoNaoEncontradoException;
import com.psoft.arena.model.StatusSubmissao;
import com.psoft.arena.model.Submissao;
import com.psoft.arena.repository.AvaliacaoRepository;
import com.psoft.arena.repository.SubmissaoRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReprocessarSubmissaoService {

    private final SubmissaoRepository submissaoRepository;
    private final AcompanhamentoSubmissaoService acompanhamentoService;
    private final AvaliacaoRepository avaliacaoRepository;
    private final ApplicationEventPublisher eventPublisher;

    public ReprocessarSubmissaoService(
            SubmissaoRepository submissaoRepository,
            AcompanhamentoSubmissaoService acompanhamentoService,
            AvaliacaoRepository avaliacaoRepository,
            ApplicationEventPublisher eventPublisher) {
        this.submissaoRepository = submissaoRepository;
        this.acompanhamentoService = acompanhamentoService;
        this.avaliacaoRepository = avaliacaoRepository;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public void executar(Long atividadeId, Long submissaoId, Long estudanteId) {
        Submissao submissao = submissaoRepository
                .buscarParaReprocessamento(submissaoId, atividadeId)
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Submissão não encontrada para esta atividade."));

        if (!submissao.getEstudanteId().equals(estudanteId)) {
            throw new AcessoNegadoException(
                    "Estudante não autorizado a reprocessar esta submissão.");
        }

        if (submissao.getStatus() != StatusSubmissao.FALHA) {
            throw new ConflitoException(
                    "Somente submissões com falha podem ser reprocessadas.");
        }

        if (avaliacaoRepository.findBySubmissaoId(submissaoId).isPresent()) {
            throw new ConflitoException(
                    "Esta submissão já possui uma avaliação final.");
        }

        // Mesmo caminho das outras mudanças: grava o histórico e avisa no terminal (US9)
        acompanhamentoService.alterarStatus(submissaoId, StatusSubmissao.EM_FILA);

        eventPublisher.publishEvent(new ReprocessamentoSolicitadoEvent(
                submissaoId,
                submissao.getEstudanteId()));
    }
}
