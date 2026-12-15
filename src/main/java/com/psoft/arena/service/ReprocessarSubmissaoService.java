package com.psoft.arena.service;

import com.psoft.arena.exception.AcessoNegadoException;
import com.psoft.arena.exception.ConflitoException;
import com.psoft.arena.exception.RecursoNaoEncontradoException;
import com.psoft.arena.model.Atividade;
import com.psoft.arena.model.StatusSubmissao;
import com.psoft.arena.model.Submissao;
import com.psoft.arena.repository.AtividadeRepository;
import com.psoft.arena.repository.AvaliacaoRepository;
import com.psoft.arena.repository.SubmissaoRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReprocessarSubmissaoService {

    private final SubmissaoRepository submissaoRepository;
    private final AtividadeRepository atividadeRepository;
    private final AcompanhamentoSubmissaoService acompanhamentoService;
    private final AvaliacaoRepository avaliacaoRepository;
    private final ApplicationEventPublisher eventPublisher;

    public ReprocessarSubmissaoService(
            SubmissaoRepository submissaoRepository,
            AtividadeRepository atividadeRepository,
            AcompanhamentoSubmissaoService acompanhamentoService,
            AvaliacaoRepository avaliacaoRepository,
            ApplicationEventPublisher eventPublisher) {
        this.submissaoRepository = submissaoRepository;
        this.atividadeRepository = atividadeRepository;
        this.acompanhamentoService = acompanhamentoService;
        this.avaliacaoRepository = avaliacaoRepository;
        this.eventPublisher = eventPublisher;
    }

    // US12: quem reprocessa é o professor responsável pela turma da atividade
    @Transactional
    public void executar(Long atividadeId, Long submissaoId, String professor) {
        Atividade atividade = atividadeRepository.findById(atividadeId)
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Atividade com ID " + atividadeId + " não encontrada."));

        if (!atividade.getTurma().ehResponsavel(professor)) {
            throw new AcessoNegadoException(
                    "O professor não é responsável pela turma desta atividade.");
        }

        Submissao submissao = submissaoRepository
                .buscarParaReprocessamento(submissaoId, atividadeId)
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Submissão não encontrada para esta atividade."));

        if (submissao.getStatus() != StatusSubmissao.FALHA) {
            throw new ConflitoException(
                    "Somente submissões com falha podem ser reprocessadas.");
        }

        if (avaliacaoRepository.findBySubmissaoId(submissaoId).isPresent()) {
            throw new ConflitoException(
                    "Esta submissão já possui uma avaliação final.");
        }

        acompanhamentoService.alterarStatus(submissaoId, StatusSubmissao.EM_FILA);

        eventPublisher.publishEvent(new ReprocessamentoSolicitadoEvent(
                submissaoId,
                submissao.getEstudanteId()));
    }
}
