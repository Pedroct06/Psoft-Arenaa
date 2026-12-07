package com.psoft.arena.service;

import com.psoft.arena.dto.*;
import com.psoft.arena.model.*;
import com.psoft.arena.repository.AtividadeRepository;
import com.psoft.arena.repository.ModeloLlmRepository;
import com.psoft.arena.exception.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AtividadeService {
    private final AtividadeRepository repository;
    private final ModeloLlmRepository modeloLlmRepository;
    private final TurmaService turmaService;
    private final ProblemaService problemaService;
    private final EstrategiaService estrategiaService;

    public AtividadeService(AtividadeRepository repository, ModeloLlmRepository modeloLlmRepository,
            TurmaService turmaService, ProblemaService problemaService,
            EstrategiaService estrategiaService) {
        this.repository = repository;
        this.modeloLlmRepository = modeloLlmRepository;
        this.turmaService = turmaService;
        this.problemaService = problemaService;
        this.estrategiaService = estrategiaService;
    }

    @Transactional
    public AtividadeResponseDTO cadastrar(AtividadeRequestDTO dto) {
        Turma turma = turmaService.garantirTurmaAtiva(dto.codigoTurma());
        Estrategia estrategia = estrategiaService.buscarPorId(dto.estrategiaId());
        Problema problema = problemaService.utilizar(dto.problemaId());
        ModeloLlm modeloPadrao = modeloLlmRepository.findById(dto.modeloPadraoId())
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Modelo LLM com ID " + dto.modeloPadraoId() + " não encontrado."));

        Atividade atividade = new Atividade(dto.titulo().trim(), dto.descricao().trim(),
                dto.prazoSubmissao(), turma, problema, estrategia, modeloPadrao);

        return new AtividadeResponseDTO(repository.save(atividade));
    }

    private Atividade carregar(Long id) {
        return repository.findById(id).orElseThrow(() ->
                new RecursoNaoEncontradoException("Atividade com ID " + id + " não encontrada."));
    }

    @Transactional
    public void adicionarModeloAdicional(Long atividadeId, Long modeloId) {
        Atividade atividade = carregar(atividadeId);
        ModeloLlm modelo = modeloLlmRepository.findById(modeloId)
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Modelo LLM com ID " + modeloId + " não encontrado."));

        if (atividade.ehModeloPadrao(modeloId)) {
            throw new ConflitoException("O modelo padrão já está associado à atividade.");
        }
        if (atividade.possuiModeloAdicional(modeloId)) {
            throw new ConflitoException("O modelo já está associado à atividade como adicional.");
        }

        atividade.adicionarModeloAdicional(modelo);
        repository.save(atividade);
    }

    @Transactional
    public void removerModeloAdicional(Long atividadeId, Long modeloId) {
        Atividade atividade = carregar(atividadeId);
        if (!atividade.possuiModeloAdicional(modeloId)) {
            throw new RecursoNaoEncontradoException(
                    "Modelo LLM com ID " + modeloId + " não está associado à atividade como adicional.");
        }
        atividade.removerModeloAdicional(modeloId);
        repository.save(atividade);
    }

    @Transactional(readOnly = true)
    public Atividade buscarEntidadePorId(Long id) {
        return carregar(id);
    }

    @Transactional(readOnly = true)
    public AtividadeResponseDTO buscarPorId(Long id) {
        return new AtividadeResponseDTO(carregar(id));
    }

    @Transactional(readOnly = true)
    public List<AtividadeResponseDTO> listar() {
        return repository.findAll().stream().map(AtividadeResponseDTO::new).toList();
    }

    @Transactional
    public AtividadeResponseDTO encerrar(Long id) {
        Atividade atividade = carregar(id);
        atividade.encerrar();
        return new AtividadeResponseDTO(repository.save(atividade));
    }

    @Transactional(readOnly = true)
    public Atividade garantirAtividadeAberta(Long id) {
        Atividade atividade = carregar(id);
        if (!atividade.isAberta()) {
            throw new ConflitoException("Atividade concluída não aceita novas submissões.");
        }
        return atividade;
    }
}
