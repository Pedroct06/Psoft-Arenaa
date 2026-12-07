package com.psoft.arena.service;

import com.psoft.arena.dto.ModeloLlmRequestDTO;
import com.psoft.arena.exception.ConflitoException;
import com.psoft.arena.exception.RecursoNaoEncontradoException;
import com.psoft.arena.model.ModeloLlm;
import com.psoft.arena.repository.AtividadeRepository;
import com.psoft.arena.repository.ModeloLlmRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.util.List;

@Service
public class ModeloLlmService {

    private final ModeloLlmRepository repository;
    private final AtividadeRepository atividadeRepository;
    private final CriptografiaService criptografia;

    public ModeloLlmService(
            ModeloLlmRepository repository,
            AtividadeRepository atividadeRepository,
            CriptografiaService criptografia) {
        this.repository = repository;
        this.atividadeRepository = atividadeRepository;
        this.criptografia = criptografia;
    }

    @Transactional
    public ModeloLlm cadastrar(ModeloLlmRequestDTO dto) {
        validarUrl(dto.getUrlApi());
        if (dto.getChaveApi() == null || dto.getChaveApi().isBlank()) {
            throw new IllegalArgumentException("Chave da API é obrigatória no cadastro.");
        }

        ModeloLlm modelo = new ModeloLlm(
                dto.getNome().trim(),
                dto.getUrlApi().trim(),
                criptografia.criptografar(dto.getChaveApi())
        );

        return repository.save(modelo);
    }

    @Transactional(readOnly = true)
    public List<ModeloLlm> listar() {
        return repository.findAll();
    }

    @Transactional(readOnly = true)
    public ModeloLlm buscarPorId(Long id) {
        return carregar(id);
    }

    @Transactional
    public ModeloLlm editar(Long id, ModeloLlmRequestDTO dto) {
        validarUrl(dto.getUrlApi());
        ModeloLlm modelo = carregar(id);

        String chaveCriptografada = dto.getChaveApi() == null || dto.getChaveApi().isBlank()
                ? null
                : criptografia.criptografar(dto.getChaveApi());

        modelo.editar(
                dto.getNome().trim(),
                dto.getUrlApi().trim(),
                chaveCriptografada
        );

        return repository.save(modelo);
    }

    @Transactional
    public void remover(Long id) {
        ModeloLlm modelo = carregar(id);

        if (atividadeRepository.existsByModeloPadrao_Id(id)
                || atividadeRepository.existsByModelosAdicionais_Id(id)) {
            throw new ConflitoException(
                    "Modelo LLM com ID " + id
                            + " não pode ser removido, pois está associado a uma ou mais atividades.");
        }

        repository.delete(modelo);
    }

    private ModeloLlm carregar(Long id) {
        return repository.findById(id).orElseThrow(() ->
                new RecursoNaoEncontradoException("Modelo LLM com ID " + id + " não encontrado."));
    }

    private void validarUrl(String texto) {
        try {
            URI uri = URI.create(texto.trim());
            if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null
                    || uri.getUserInfo() != null || uri.getFragment() != null || uri.getQuery() != null) {
                throw new IllegalArgumentException();
            }
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException(
                    "URL da API deve ser HTTPS, com host e sem credenciais, query ou fragmento.");
        }
    }
}
