package com.psoft.arena.service;

import com.psoft.arena.dto.DesempenhoAtividadeResponseDTO;
import com.psoft.arena.dto.DesempenhoEstudanteResponseDTO;
import com.psoft.arena.dto.ResultadoAvaliacaoResponseDTO;
import com.psoft.arena.exception.ConflitoException;
import com.psoft.arena.exception.RecursoNaoEncontradoException;
import com.psoft.arena.model.Atividade;
import com.psoft.arena.model.Avaliacao;
import com.psoft.arena.model.Estudante;
import com.psoft.arena.model.Submissao;
import com.psoft.arena.repository.AtividadeRepository;
import com.psoft.arena.repository.AvaliacaoRepository;
import com.psoft.arena.repository.SubmissaoRepository;
import com.psoft.arena.service.desempenho.EstatisticasNotas;
import com.psoft.arena.service.desempenho.ResumoEstudanteAtividade;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.psoft.arena.exception.AcessoNegadoException;
import java.util.Set;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class DesempenhoAtividadeService {

        private final AtividadeRepository atividadeRepository;
        private final SubmissaoRepository submissaoRepository;
        private final AvaliacaoRepository avaliacaoRepository;

        public DesempenhoAtividadeService(
                        AtividadeRepository atividadeRepository,
                        SubmissaoRepository submissaoRepository,
                        AvaliacaoRepository avaliacaoRepository) {
                this.atividadeRepository = atividadeRepository;
                this.submissaoRepository = submissaoRepository;
                this.avaliacaoRepository = avaliacaoRepository;
        }

        public DesempenhoAtividadeResponseDTO consultarDesempenho(
                        Long atividadeId, String professor) {

                Atividade atividade = carregarAtividadeConcluida(atividadeId, professor);
                List<Estudante> estudantesTurma = ordenarEstudantes(atividade);

                Set<Long> idsDaTurma = estudantesTurma.stream()
                                .map(Estudante::getId)
                                .collect(Collectors.toSet());

                List<Submissao> submissoes = submissaoRepository
                                .findByAtividadeIdOrderByVersaoAsc(atividadeId)
                                .stream()
                                .filter(submissao -> idsDaTurma.contains(submissao.getEstudanteId()))
                                .toList();

                Map<Long, Avaliacao> avaliacoesPorSubmissao = mapearAvaliacoes(submissoes);

                Map<Long, List<Submissao>> submissoesPorEstudante = submissoes.stream()
                                .collect(Collectors.groupingBy(Submissao::getEstudanteId));

                List<DesempenhoEstudanteResponseDTO> desempenhos = estudantesTurma.stream()
                                .map(estudante -> montarDesempenhoEstudante(
                                                estudante,
                                                submissoesPorEstudante.getOrDefault(estudante.getId(), List.of()),
                                                avaliacoesPorSubmissao))
                                .toList();

                int quantidadeEstudantesComSubmissao = (int) desempenhos.stream()
                                .filter(DesempenhoEstudanteResponseDTO::realizouSubmissao)
                                .count();

                int quantidadeAvaliacoesConcluidas = (int) submissoes.stream()
                                .filter(submissao -> submissao.resultadoDisponivel()
                                                && avaliacoesPorSubmissao.containsKey(submissao.getId()))
                                .count();

                EstatisticasNotas estatisticas = EstatisticasNotas.de(
                                desempenhos.stream().map(DesempenhoEstudanteResponseDTO::nota).toList());

                return new DesempenhoAtividadeResponseDTO(
                                atividade.getId(),
                                atividade.getTitulo(),
                                atividade.getTurma().getCodigo(),
                                atividade.getTurma().getNome(),
                                atividade.getStatus(),
                                estudantesTurma.size(),
                                quantidadeEstudantesComSubmissao,
                                quantidadeAvaliacoesConcluidas,
                                estatisticas.media(),
                                estatisticas.maior(),
                                estatisticas.menor(),
                                desempenhos);
        }

        public List<DesempenhoEstudanteResponseDTO> listarDesempenhoEstudantes(
                        Long atividadeId, String professor) {

                return consultarDesempenho(atividadeId, professor).estudantes();
        }

        public DesempenhoEstudanteResponseDTO consultarDesempenhoEstudantePorMatricula(
                        Long atividadeId, String matricula, String professor) {

                Atividade atividade = carregarAtividadeConcluida(atividadeId, professor);
                String matriculaNormalizada = matricula == null ? "" : matricula.trim();

                Estudante estudante = atividade.getTurma().getEstudantes().stream()
                                .filter(e -> e.getMatricula().equals(matriculaNormalizada))
                                .findFirst()
                                .orElseThrow(() -> new RecursoNaoEncontradoException(
                                                "Estudante com matrícula " + matricula
                                                                + " não encontrado na turma desta atividade."));

                return consultarDesempenhoDoEstudante(atividadeId, estudante);
        }

        public DesempenhoEstudanteResponseDTO consultarDesempenhoEstudante(
                        Long atividadeId, Long estudanteId, String professor) {

                Atividade atividade = carregarAtividadeConcluida(atividadeId, professor);

                Estudante estudante = atividade.getTurma().getEstudantes().stream()
                                .filter(e -> Objects.equals(e.getId(), estudanteId))
                                .findFirst()
                                .orElseThrow(() -> new RecursoNaoEncontradoException(
                                                "Estudante com ID " + estudanteId
                                                                + " não encontrado na turma desta atividade."));

                return consultarDesempenhoDoEstudante(atividadeId, estudante);
        }

        private Atividade carregarAtividadeConcluida(Long atividadeId, String professor) {
                Atividade atividade = atividadeRepository.findComTurmaEEstudantesById(atividadeId)
                                .orElseThrow(() -> new RecursoNaoEncontradoException(
                                                "Atividade com ID " + atividadeId + " não encontrada."));

                if (!atividade.getTurma().ehResponsavel(professor)) {
                        throw new AcessoNegadoException(
                                        "O professor não é responsável pela turma desta atividade.");
                }

                if (!atividade.isConcluida()) {
                        throw new ConflitoException(
                                        "Somente atividades concluídas podem ter seu desempenho consultado.");
                }

                return atividade;
        }

        private List<Estudante> ordenarEstudantes(Atividade atividade) {
                return atividade.getTurma().getEstudantes().stream()
                                .sorted(Comparator.comparing(Estudante::getNome, String.CASE_INSENSITIVE_ORDER)
                                                .thenComparing(Estudante::getMatricula))
                                .toList();
        }

        private Map<Long, Avaliacao> mapearAvaliacoes(List<Submissao> submissoes) {
                if (submissoes.isEmpty()) {
                        return Map.of();
                }
                List<Long> submissaoIds = submissoes.stream()
                                .map(Submissao::getId)
                                .filter(Objects::nonNull)
                                .distinct()
                                .toList();
                if (submissaoIds.isEmpty()) {
                        return Map.of();
                }
                return avaliacaoRepository.findBySubmissaoIdIn(submissaoIds).stream()
                                .collect(Collectors.toMap(Avaliacao::getSubmissaoId, Function.identity()));
        }

        private DesempenhoEstudanteResponseDTO montarDesempenhoEstudante(
                        Estudante estudante,
                        List<Submissao> submissoes,
                        Map<Long, Avaliacao> avaliacoesPorSubmissao) {
                // A regra da nota final do estudante na atividade fica em ResumoEstudanteAtividade
                ResumoEstudanteAtividade resumo = ResumoEstudanteAtividade.de(submissoes, avaliacoesPorSubmissao);

                ResultadoAvaliacaoResponseDTO resultado = null;
                if (resumo.avaliacaoConcluida()) {
                        Avaliacao avaliacao = resumo.avaliacao();
                        resultado = new ResultadoAvaliacaoResponseDTO(
                                        resumo.submissaoAvaliada().getId(),
                                        avaliacao.getNota(),
                                        avaliacao.getJustificativa(),
                                        avaliacao.getEvidencias(),
                                        resumo.submissaoAvaliada().getStatus());
                }

                return new DesempenhoEstudanteResponseDTO(
                                estudante.getId(),
                                estudante.getNome(),
                                estudante.getMatricula(),
                                estudante.getEmail(),
                                resumo.realizouSubmissao(),
                                resumo.quantidadeSubmissoes(),
                                resumo.versaoAvaliada(),
                                resumo.statusUltimaSubmissao(),
                                resumo.avaliacaoConcluida(),
                                resumo.notaFinal(),
                                resultado);
        }

        private DesempenhoEstudanteResponseDTO consultarDesempenhoDoEstudante(
                        Long atividadeId, Estudante estudante) {

                List<Submissao> submissoes = submissaoRepository
                                .findByEstudanteIdAndAtividadeIdOrderByVersaoAsc(
                                                estudante.getId(), atividadeId);

                Map<Long, Avaliacao> avaliacoesPorSubmissao = mapearAvaliacoes(submissoes);

                return montarDesempenhoEstudante(
                                estudante, submissoes, avaliacoesPorSubmissao);
        }
}
