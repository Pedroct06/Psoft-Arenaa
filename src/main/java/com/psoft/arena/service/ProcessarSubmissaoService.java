package com.psoft.arena.service;

import com.psoft.arena.model.StatusSubmissao;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class ProcessarSubmissaoService {

    private static final Logger log = LoggerFactory.getLogger(ProcessarSubmissaoService.class);

    private final AcompanhamentoSubmissaoService acompanhamentoService;
    private final AvaliacaoService avaliacaoService;

    public ProcessarSubmissaoService(
            AcompanhamentoSubmissaoService acompanhamentoService,
            AvaliacaoService avaliacaoService) {
        this.acompanhamentoService = acompanhamentoService;
        this.avaliacaoService = avaliacaoService;
    }

    public void processar(Long submissaoId) {
        executar(submissaoId, false);
    }

    public void processarReprocessamento(Long submissaoId) {
        executar(submissaoId, true);
    }

    
    private void executar(Long submissaoId, boolean reprocessamento) {
        try {
            mudarStatus(submissaoId, StatusSubmissao.PROCESSANDO, reprocessamento);

            avaliacaoService.avaliar(submissaoId);

            acompanhamentoService.alterarStatus(
                    submissaoId,
                    StatusSubmissao.CONCLUIDA);
        } catch (RuntimeException ex) {
            log.warn("Falha ao processar a submissão {}: {}", submissaoId, ex.getMessage());

            try {
                mudarStatus(submissaoId, StatusSubmissao.FALHA, reprocessamento);
            } catch (RuntimeException erroAoRegistrar) {
                log.error("Não foi possível registrar a falha da submissão {}: {}",
                        submissaoId, erroAoRegistrar.getMessage());
            }
        }
    }

    private void mudarStatus(Long submissaoId, StatusSubmissao status, boolean reprocessamento) {
        if (reprocessamento) {
            acompanhamentoService.alterarStatusReprocessamento(submissaoId, status);
        } else {
            acompanhamentoService.alterarStatus(submissaoId, status);
        }
    }
}
