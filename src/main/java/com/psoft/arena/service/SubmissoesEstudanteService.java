package com.psoft.arena.service;

import com.psoft.arena.dto.AcompanhamentoSubmissaoResponseDTO;
import com.psoft.arena.dto.ResultadoAvaliacaoResponseDTO;
import com.psoft.arena.dto.SubmissaoDetalheResponseDTO;
import com.psoft.arena.dto.SubmissaoResumoResponseDTO;
import com.psoft.arena.exception.RecursoNaoEncontradoException;
import com.psoft.arena.model.Atividade;
import com.psoft.arena.model.Avaliacao;
import com.psoft.arena.model.Submissao;
import com.psoft.arena.repository.AtividadeRepository;
import com.psoft.arena.repository.AvaliacaoRepository;
import com.psoft.arena.repository.EstudanteRepository;
import com.psoft.arena.repository.SubmissaoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

// US13: histórico de submissões do estudante. Só leitura. Funciona como uma fachada: junta
// submissões, atividades, turmas e avaliações para o controller não precisar conhecer cada uma.
@Service
public class SubmissoesEstudanteService {

    private final SubmissaoRepository submissaoRepository;
    private final AtividadeRepository atividadeRepository;
    private final AvaliacaoRepository avaliacaoRepository;
    private final EstudanteRepository estudanteRepository;
    private final AcompanhamentoSubmissaoService acompanhamentoService;
    private final SubmissaoResumoAssembler assembler;

    public SubmissoesEstudanteService(
            SubmissaoRepository submissaoRepository,
            AtividadeRepository atividadeRepository,
            AvaliacaoRepository avaliacaoRepository,
            EstudanteRepository estudanteRepository,
            AcompanhamentoSubmissaoService acompanhamentoService,
            SubmissaoResumoAssembler assembler) {
        this.submissaoRepository = submissaoRepository;
        this.atividadeRepository = atividadeRepository;
        this.avaliacaoRepository = avaliacaoRepository;
        this.estudanteRepository = estudanteRepository;
        this.acompanhamentoService = acompanhamentoService;
        this.assembler = assembler;
    }

    // atividadeId é opcional: se vier, lista só as submissões daquela atividade.
    @Transactional(readOnly = true)
    public List<SubmissaoResumoResponseDTO> listar(Long estudanteId, Long atividadeId) {
        garantirEstudanteExiste(estudanteId);

        List<Submissao> submissoes = atividadeId == null
                ? submissaoRepository.findByEstudanteIdOrderByDataHoraSubmissaoDescIdDesc(estudanteId)
                : submissaoRepository.findByEstudanteIdAndAtividadeIdOrderByDataHoraSubmissaoDescIdDesc(
                        estudanteId, atividadeId);
        if (submissoes.isEmpty()) {
            return List.of();
        }

        // Duas consultas em lote, em vez de uma por linha
        Map<Long, Atividade> atividades = atividadeRepository
                .findByIdIn(ids(submissoes, Submissao::getAtividadeId)).stream()
                .collect(Collectors.toMap(Atividade::getId, Function.identity()));
        Map<Long, Avaliacao> avaliacoes = avaliacaoRepository
                .findBySubmissaoIdIn(ids(submissoes, Submissao::getId)).stream()
                .collect(Collectors.toMap(Avaliacao::getSubmissaoId, Function.identity()));

        return submissoes.stream()
                .map(s -> assembler.montar(s, atividades.get(s.getAtividadeId()), avaliacoes.get(s.getId())))
                .toList();
    }

    // Submissão de outro estudante responde como "não encontrada", para não revelar que ela existe.
    @Transactional(readOnly = true)
    public SubmissaoDetalheResponseDTO detalhar(Long estudanteId, Long submissaoId) {
        garantirEstudanteExiste(estudanteId);

        Submissao submissao = submissaoRepository.findByIdAndEstudanteId(submissaoId, estudanteId)
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Submissão com ID " + submissaoId + " não encontrada para este estudante."));

        Atividade atividade = atividadeRepository.findByIdIn(List.of(submissao.getAtividadeId()))
                .stream().findFirst().orElse(null);
        Avaliacao avaliacao = avaliacaoRepository.findBySubmissaoId(submissaoId).orElse(null);

        AcompanhamentoSubmissaoResponseDTO acompanhamento = acompanhamentoService.consultarAcompanhamento(
                submissaoId, estudanteId, submissao.getAtividadeId());
        // A regra "resultado só depois de concluída" é do estado da submissão (padrão State)
        ResultadoAvaliacaoResponseDTO resultado = submissao.resultadoDisponivel()
                ? acompanhamentoService.consultarResultado(submissaoId, estudanteId, submissao.getAtividadeId())
                : null;

        return new SubmissaoDetalheResponseDTO(
                assembler.montar(submissao, atividade, avaliacao),
                submissao.getCodigoFonte(),
                acompanhamento,
                resultado);
    }

    private void garantirEstudanteExiste(Long estudanteId) {
        if (!estudanteRepository.existsById(estudanteId)) {
            throw new RecursoNaoEncontradoException("Estudante com ID " + estudanteId + " não encontrado.");
        }
    }

    private Collection<Long> ids(List<Submissao> submissoes, Function<Submissao, Long> campo) {
        return submissoes.stream().map(campo).distinct().toList();
    }
}
