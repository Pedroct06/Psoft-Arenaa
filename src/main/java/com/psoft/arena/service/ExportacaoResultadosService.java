package com.psoft.arena.service;

import com.psoft.arena.dto.LinhaResultadoCsvDTO;
import com.psoft.arena.exception.AcessoNegadoException;
import com.psoft.arena.exception.ConflitoException;
import com.psoft.arena.exception.RecursoNaoEncontradoException;
import com.psoft.arena.model.Atividade;
import com.psoft.arena.model.Avaliacao;
import com.psoft.arena.model.Estudante;
import com.psoft.arena.model.StatusAtividade;
import com.psoft.arena.model.Submissao;
import com.psoft.arena.model.Turma;
import com.psoft.arena.repository.AtividadeRepository;
import com.psoft.arena.repository.AvaliacaoRepository;
import com.psoft.arena.repository.SubmissaoRepository;
import com.psoft.arena.repository.TurmaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class ExportacaoResultadosService {

    private static final String CABECALHO_CSV = "estudante,matricula,atividade,quantidade_submissoes,ultima_submissao,status,nota";
    private static final String STATUS_SEM_SUBMISSAO = "SEM_SUBMISSAO";
    private static final DateTimeFormatter FORMATO_DATA_HORA = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    private final AtividadeRepository atividadeRepository;
    private final TurmaRepository turmaRepository;
    private final SubmissaoRepository submissaoRepository;
    private final AvaliacaoRepository avaliacaoRepository;

    public ExportacaoResultadosService(
            AtividadeRepository atividadeRepository,
            TurmaRepository turmaRepository,
            SubmissaoRepository submissaoRepository,
            AvaliacaoRepository avaliacaoRepository) {
        this.atividadeRepository = atividadeRepository;
        this.turmaRepository = turmaRepository;
        this.submissaoRepository = submissaoRepository;
        this.avaliacaoRepository = avaliacaoRepository;
    }

    public String exportarPorAtividade(Long atividadeId, String professor) {
        validarProfessorInformado(professor);

        Atividade atividade = atividadeRepository.findComTurmaEEstudantesById(atividadeId)
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Atividade com ID " + atividadeId + " não encontrada."));

        Turma turma = atividade.getTurma();
        if (!turma.ehResponsavel(professor)) {
            throw new AcessoNegadoException(
                    "O professor não é responsável pela turma desta atividade.");
        }

        if (!atividade.isConcluida()) {
            throw new ConflitoException(
                    "Somente atividades concluídas podem ter seus resultados exportados.");
        }

        List<Estudante> estudantesOrdenados = ordenarEstudantes(turma);
        List<LinhaResultadoCsvDTO> linhas = gerarLinhasParaAtividades(
                estudantesOrdenados, List.of(atividade));

        return formatarCsv(linhas);
    }

    public String exportarPorTurma(String codigoTurma, String professor) {
        validarProfessorInformado(professor);

        String codigoNormalizado = codigoTurma == null ? "" : codigoTurma.trim();
        Turma turma = turmaRepository.findComEstudantesByCodigo(codigoNormalizado)
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Turma com código " + codigoTurma + " não encontrada."));

        if (!turma.ehResponsavel(professor)) {
            throw new AcessoNegadoException(
                    "O professor não é responsável por esta turma.");
        }

        List<Atividade> atividadesConcluidas = atividadeRepository
                .findByTurmaIdAndStatusOrderByPrazoSubmissaoAscIdAsc(
                        turma.getId(), StatusAtividade.CONCLUIDA);

        if (atividadesConcluidas.isEmpty()) {
            throw new ConflitoException(
                    "A turma não possui atividades concluídas para exportação.");
        }

        List<Estudante> estudantesOrdenados = ordenarEstudantes(turma);
        List<LinhaResultadoCsvDTO> linhas = gerarLinhasParaAtividades(
                estudantesOrdenados, atividadesConcluidas);

        return formatarCsv(linhas);
    }

    private void validarProfessorInformado(String professor) {
        if (professor == null || professor.isBlank()) {
            throw new IllegalArgumentException("O nome do professor responsável deve ser informado.");
        }
    }

    private List<Estudante> ordenarEstudantes(Turma turma) {
        return turma.getEstudantes().stream()
                .sorted(Comparator.comparing(Estudante::getNome, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(Estudante::getMatricula))
                .toList();
    }

    private List<LinhaResultadoCsvDTO> gerarLinhasParaAtividades(
            List<Estudante> estudantes, List<Atividade> atividades) {

        Set<Long> idsEstudantes = estudantes.stream()
                .map(Estudante::getId)
                .collect(Collectors.toSet());

        List<Long> idsAtividades = atividades.stream()
                .map(Atividade::getId)
                .toList();

        List<Submissao> submissoes = submissaoRepository
                .findByAtividadeIdInOrderByVersaoAsc(idsAtividades)
                .stream()
                .filter(s -> idsEstudantes.contains(s.getEstudanteId()))
                .toList();

        Map<Long, Avaliacao> avaliacoesPorSubmissao = mapearAvaliacoes(submissoes);

        Map<Long, Map<Long, List<Submissao>>> submissoesPorAtividadeEEstudante = submissoes.stream()
                .collect(Collectors.groupingBy(
                        Submissao::getAtividadeId,
                        Collectors.groupingBy(Submissao::getEstudanteId)));

        List<LinhaResultadoCsvDTO> linhas = new ArrayList<>();

        for (Atividade atividade : atividades) {
            Map<Long, List<Submissao>> porEstudante = submissoesPorAtividadeEEstudante
                    .getOrDefault(atividade.getId(), Map.of());

            for (Estudante estudante : estudantes) {
                List<Submissao> subs = porEstudante.getOrDefault(estudante.getId(), List.of());
                linhas.add(montarLinha(estudante, atividade, subs, avaliacoesPorSubmissao));
            }
        }

        return linhas;
    }

    private Map<Long, Avaliacao> mapearAvaliacoes(List<Submissao> submissoes) {
        List<Long> ids = submissoes.stream()
                .map(Submissao::getId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        return avaliacaoRepository.findBySubmissaoIdIn(ids).stream()
                .collect(Collectors.toMap(Avaliacao::getSubmissaoId, Function.identity()));
    }

    private LinhaResultadoCsvDTO montarLinha(
            Estudante estudante,
            Atividade atividade,
            List<Submissao> submissoes,
            Map<Long, Avaliacao> avaliacoesPorSubmissao) {

        if (submissoes.isEmpty()) {
            return new LinhaResultadoCsvDTO(
                    estudante.getNome(),
                    estudante.getMatricula(),
                    atividade.getTitulo(),
                    0,
                    null,
                    STATUS_SEM_SUBMISSAO,
                    null);
        }

        Submissao ultimaSubmissao = submissoes.stream()
                .max(Comparator.comparingInt(Submissao::getVersao))
                .orElseThrow();

        Submissao ultimaAvaliada = submissoes.stream()
                .filter(s -> s.resultadoDisponivel() && avaliacoesPorSubmissao.containsKey(s.getId()))
                .max(Comparator.comparingInt(Submissao::getVersao))
                .orElse(null);

        Double nota = ultimaAvaliada != null
                ? avaliacoesPorSubmissao.get(ultimaAvaliada.getId()).getNota()
                : null;

        return new LinhaResultadoCsvDTO(
                estudante.getNome(),
                estudante.getMatricula(),
                atividade.getTitulo(),
                submissoes.size(),
                ultimaSubmissao.getDataHoraSubmissao(),
                ultimaSubmissao.getStatus().name(),
                nota);
    }

    private String formatarCsv(List<LinhaResultadoCsvDTO> linhas) {
        StringBuilder sb = new StringBuilder();
        sb.append(CABECALHO_CSV).append("\n");

        for (LinhaResultadoCsvDTO linha : linhas) {
            sb.append(escaparCsv(linha.estudante())).append(",")
                    .append(escaparCsv(linha.matricula())).append(",")
                    .append(escaparCsv(linha.atividade())).append(",")
                    .append(linha.quantidadeSubmissoes()).append(",")
                    .append(linha.ultimaSubmissao() == null ? "" : linha.ultimaSubmissao().format(FORMATO_DATA_HORA))
                    .append(",")
                    .append(escaparCsv(linha.status())).append(",")
                    .append(linha.nota() == null ? "" : String.format(Locale.US, "%.2f", linha.nota()))
                    .append("\n");
        }

        return sb.toString();
    }

    private String escaparCsv(String valor) {
        if (valor == null) {
            return "";
        }
        boolean precisaAspas = valor.contains(",") || valor.contains("\"")
                || valor.contains("\n") || valor.contains("\r");
        if (!precisaAspas) {
            return valor;
        }
        return "\"" + valor.replace("\"", "\"\"") + "\"";
    }
}