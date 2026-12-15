package com.psoft.arena.service;

import com.psoft.arena.dto.AtividadeDesempenhoEstudanteDTO;
import com.psoft.arena.dto.DesempenhoEstudanteTurmaResponseDTO;
import com.psoft.arena.exception.AcessoNegadoException;
import com.psoft.arena.exception.RecursoNaoEncontradoException;
import com.psoft.arena.model.Atividade;
import com.psoft.arena.model.Avaliacao;
import com.psoft.arena.model.Estudante;
import com.psoft.arena.model.Submissao;
import com.psoft.arena.model.Turma;
import com.psoft.arena.repository.AtividadeRepository;
import com.psoft.arena.repository.AvaliacaoRepository;
import com.psoft.arena.repository.EstudanteRepository;
import com.psoft.arena.repository.SubmissaoRepository;
import com.psoft.arena.repository.TurmaRepository;
import com.psoft.arena.service.desempenho.EstatisticasNotas;
import com.psoft.arena.service.desempenho.ResumoEstudanteAtividade;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

// US16: desempenho do estudante em uma turma. Só leitura. Funciona como uma fachada: junta
// turma, atividades, submissões e avaliações. A regra da nota final por atividade e as
// estatísticas ficam em ResumoEstudanteAtividade e EstatisticasNotas, as mesmas da US15.
@Service
@Transactional(readOnly = true)
public class DesempenhoEstudanteTurmaService {

    private final EstudanteRepository estudanteRepository;
    private final TurmaRepository turmaRepository;
    private final AtividadeRepository atividadeRepository;
    private final SubmissaoRepository submissaoRepository;
    private final AvaliacaoRepository avaliacaoRepository;

    public DesempenhoEstudanteTurmaService(
            EstudanteRepository estudanteRepository,
            TurmaRepository turmaRepository,
            AtividadeRepository atividadeRepository,
            SubmissaoRepository submissaoRepository,
            AvaliacaoRepository avaliacaoRepository) {
        this.estudanteRepository = estudanteRepository;
        this.turmaRepository = turmaRepository;
        this.atividadeRepository = atividadeRepository;
        this.submissaoRepository = submissaoRepository;
        this.avaliacaoRepository = avaliacaoRepository;
    }

    public DesempenhoEstudanteTurmaResponseDTO consultar(Long estudanteId, Long turmaId) {
        Estudante estudante = estudanteRepository.findById(estudanteId)
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Estudante com ID " + estudanteId + " não encontrado."));
        Turma turma = turmaRepository.findById(turmaId)
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Turma com ID " + turmaId + " não encontrada."));

        // O estudante só enxerga o desempenho dele, e só em turma da qual participa
        if (!turma.possuiEstudante(estudante)) {
            throw new AcessoNegadoException("O estudante não participa desta turma.");
        }

        List<Atividade> atividades = atividadeRepository.findByTurmaIdOrderByPrazoSubmissaoAscIdAsc(turmaId);
        Map<Long, List<Submissao>> submissoesPorAtividade = agruparSubmissoes(estudanteId, atividades);
        Map<Long, Avaliacao> avaliacoesPorSubmissao = mapearAvaliacoes(submissoesPorAtividade);

        List<Linha> linhas = atividades.stream()
                .map(a -> new Linha(a, ResumoEstudanteAtividade.de(
                        submissoesPorAtividade.getOrDefault(a.getId(), List.of()), avaliacoesPorSubmissao)))
                .toList();

        List<AtividadeDesempenhoEstudanteDTO> itens = linhas.stream()
                .map(l -> montarItem(l.atividade(), l.resumo()))
                .toList();

        EstatisticasNotas estatisticas = EstatisticasNotas.de(
                linhas.stream().map(l -> l.resumo().notaFinal()).toList());

        return new DesempenhoEstudanteTurmaResponseDTO(
                estudante.getId(),
                estudante.getNome(),
                estudante.getMatricula(),
                turma.getId(),
                turma.getCodigo(),
                turma.getNome(),
                atividades.size(),
                estatisticas.quantidade(),
                estatisticas.media(),
                estatisticas.maior(),
                estatisticas.menor(),
                itens);
    }

    private AtividadeDesempenhoEstudanteDTO montarItem(Atividade atividade, ResumoEstudanteAtividade resumo) {
        return new AtividadeDesempenhoEstudanteDTO(
                atividade.getId(),
                atividade.getTitulo(),
                atividade.getStatus(),
                atividade.getPrazoSubmissao(),
                resumo.quantidadeSubmissoes(),
                resumo.statusUltimaSubmissao(),
                resumo.notaFinal());
    }

    // Uma consulta para todas as atividades da turma, em vez de uma por atividade
    private Map<Long, List<Submissao>> agruparSubmissoes(Long estudanteId, List<Atividade> atividades) {
        if (atividades.isEmpty()) {
            return Map.of();
        }
        List<Long> atividadeIds = atividades.stream().map(Atividade::getId).toList();
        return submissaoRepository
                .findByEstudanteIdAndAtividadeIdInOrderByVersaoAsc(estudanteId, atividadeIds).stream()
                .collect(Collectors.groupingBy(Submissao::getAtividadeId));
    }

    private Map<Long, Avaliacao> mapearAvaliacoes(Map<Long, List<Submissao>> submissoesPorAtividade) {
        List<Long> submissaoIds = submissoesPorAtividade.values().stream()
                .flatMap(List::stream)
                .map(Submissao::getId)
                .toList();
        if (submissaoIds.isEmpty()) {
            return Map.of();
        }
        return avaliacaoRepository.findBySubmissaoIdIn(submissaoIds).stream()
                .collect(Collectors.toMap(Avaliacao::getSubmissaoId, Function.identity()));
    }

    private record Linha(Atividade atividade, ResumoEstudanteAtividade resumo) {
    }
}
