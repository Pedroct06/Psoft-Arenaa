package com.psoft.arena.service;

import com.psoft.arena.dto.ResultadoAvaliacaoResponseDTO;
import com.psoft.arena.dto.SubmissaoAtividadeDetalheResponseDTO;
import com.psoft.arena.dto.SubmissaoAtividadeResponseDTO;
import com.psoft.arena.exception.AcessoNegadoException;
import com.psoft.arena.exception.RecursoNaoEncontradoException;
import com.psoft.arena.model.Atividade;
import com.psoft.arena.model.Avaliacao;
import com.psoft.arena.model.Estudante;
import com.psoft.arena.model.StatusSubmissao;
import com.psoft.arena.model.Submissao;
import com.psoft.arena.repository.AtividadeRepository;
import com.psoft.arena.repository.AvaliacaoRepository;
import com.psoft.arena.repository.EstudanteRepository;
import com.psoft.arena.repository.SubmissaoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

// US14: o professor consulta as submissões de uma atividade da sua turma
@Service
public class SubmissoesAtividadeService {

    private final SubmissaoRepository submissaoRepository;
    private final AtividadeRepository atividadeRepository;
    private final EstudanteRepository estudanteRepository;
    private final AvaliacaoRepository avaliacaoRepository;
    private final AcompanhamentoSubmissaoService acompanhamentoService;

    public SubmissoesAtividadeService(
            SubmissaoRepository submissaoRepository,
            AtividadeRepository atividadeRepository,
            EstudanteRepository estudanteRepository,
            AvaliacaoRepository avaliacaoRepository,
            AcompanhamentoSubmissaoService acompanhamentoService) {
        this.submissaoRepository = submissaoRepository;
        this.atividadeRepository = atividadeRepository;
        this.estudanteRepository = estudanteRepository;
        this.avaliacaoRepository = avaliacaoRepository;
        this.acompanhamentoService = acompanhamentoService;
    }

    // O status é opcional: sem ele, vêm todas as submissões da atividade
    @Transactional(readOnly = true)
    public List<SubmissaoAtividadeResponseDTO> listar(Long atividadeId, String professor, StatusSubmissao status) {
        validarProfessor(atividadeId, professor);

        List<Submissao> submissoes = status == null
                ? submissaoRepository.findByAtividadeIdOrderByDataHoraSubmissaoDescIdDesc(atividadeId)
                : submissaoRepository.findByAtividadeIdAndStatusOrderByDataHoraSubmissaoDescIdDesc(
                        atividadeId, status);
        if (submissoes.isEmpty()) {
            return List.of();
        }

        // Busca estudantes e avaliações de uma vez, para não consultar o banco a cada linha
        Map<Long, Estudante> estudantes = estudanteRepository
                .findAllById(submissoes.stream().map(Submissao::getEstudanteId).distinct().toList()).stream()
                .collect(Collectors.toMap(Estudante::getId, Function.identity()));
        Map<Long, Avaliacao> avaliacoes = avaliacaoRepository
                .findBySubmissaoIdIn(submissoes.stream().map(Submissao::getId).toList()).stream()
                .collect(Collectors.toMap(Avaliacao::getSubmissaoId, Function.identity()));

        return submissoes.stream()
                .map(s -> montar(s, estudantes.get(s.getEstudanteId()), avaliacoes.get(s.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public SubmissaoAtividadeDetalheResponseDTO detalhar(Long atividadeId, String professor, Long submissaoId) {
        validarProfessor(atividadeId, professor);

        Submissao submissao = submissaoRepository.findByIdAndAtividadeId(submissaoId, atividadeId)
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Submissão com ID " + submissaoId + " não encontrada nesta atividade."));
        Long estudanteId = submissao.getEstudanteId();

        Estudante estudante = estudanteRepository.findById(estudanteId).orElse(null);
        Avaliacao avaliacao = avaliacaoRepository.findBySubmissaoId(submissaoId).orElse(null);
        ResultadoAvaliacaoResponseDTO resultado = submissao.resultadoDisponivel()
                ? acompanhamentoService.consultarResultado(submissaoId, estudanteId, atividadeId)
                : null;

        return new SubmissaoAtividadeDetalheResponseDTO(
                montar(submissao, estudante, avaliacao),
                submissao.getCodigoFonte(),
                acompanhamentoService.consultarAcompanhamento(submissaoId, estudanteId, atividadeId),
                resultado);
    }

    private void validarProfessor(Long atividadeId, String professor) {
        Atividade atividade = atividadeRepository.findById(atividadeId)
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Atividade com ID " + atividadeId + " não encontrada."));
        if (!atividade.getTurma().ehResponsavel(professor)) {
            throw new AcessoNegadoException("O professor não é responsável pela turma desta atividade.");
        }
    }

    private SubmissaoAtividadeResponseDTO montar(Submissao submissao, Estudante estudante, Avaliacao avaliacao) {
        Double nota = submissao.resultadoDisponivel() && avaliacao != null ? avaliacao.getNota() : null;
        return new SubmissaoAtividadeResponseDTO(
                submissao.getId(),
                submissao.getEstudanteId(),
                estudante == null ? null : estudante.getNome(),
                estudante == null ? null : estudante.getMatricula(),
                submissao.getVersao(),
                submissao.getDataHoraSubmissao(),
                submissao.getStatus(),
                nota);
    }
}
