package com.psoft.arena.service;

import com.psoft.arena.exception.AcessoNegadoException;
import com.psoft.arena.exception.RecursoNaoEncontradoException;
import com.psoft.arena.model.Atividade;
import com.psoft.arena.model.Avaliacao;
import com.psoft.arena.model.Estudante;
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

    private static final String UTF8_BOM = "\uFEFF";
    private static final String CABECALHO_CSV = "estudante,matricula,atividade,quantidade_submissoes,ultima_submissao,status,nota";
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

        List<Estudante> estudantesOrdenados = ResumoEstudanteAtividade.ordenarEstudantesDaTurma(turma);
        List<ResumoEstudanteAtividade> resumos = gerarResumosParaAtividades(
                estudantesOrdenados, List.of(atividade));

        return formatarCsv(resumos);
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

        List<Atividade> atividadesDaTurma = atividadeRepository
                .findByTurmaIdOrderByPrazoSubmissaoAscIdAsc(turma.getId());

        List<Estudante> estudantesOrdenados = ResumoEstudanteAtividade.ordenarEstudantesDaTurma(turma);
        List<ResumoEstudanteAtividade> resumos = gerarResumosParaAtividades(
                estudantesOrdenados, atividadesDaTurma);

        return formatarCsv(resumos);
    }

    private void validarProfessorInformado(String professor) {
        if (professor == null || professor.isBlank()) {
            throw new IllegalArgumentException("O nome do professor responsável deve ser informado.");
        }
    }

    private List<ResumoEstudanteAtividade> gerarResumosParaAtividades(
            List<Estudante> estudantes, List<Atividade> atividades) {

        if (atividades.isEmpty() || estudantes.isEmpty()) {
            return List.of();
        }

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

        List<ResumoEstudanteAtividade> resumos = new ArrayList<>();

        for (Atividade atividade : atividades) {
            Map<Long, List<Submissao>> porEstudante = submissoesPorAtividadeEEstudante
                    .getOrDefault(atividade.getId(), Map.of());

            for (Estudante estudante : estudantes) {
                List<Submissao> subs = porEstudante.getOrDefault(estudante.getId(), List.of());
                resumos.add(ResumoEstudanteAtividade.calcular(
                        estudante, atividade, subs, avaliacoesPorSubmissao));
            }
        }

        return resumos;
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

    private String formatarCsv(List<ResumoEstudanteAtividade> resumos) {
        StringBuilder sb = new StringBuilder();
        sb.append(UTF8_BOM).append(CABECALHO_CSV).append("\n");

        for (ResumoEstudanteAtividade resumo : resumos) {
            sb.append(escaparCsv(resumo.estudante().getNome())).append(",")
                    .append(escaparCsv(resumo.estudante().getMatricula())).append(",")
                    .append(escaparCsv(resumo.atividade().getTitulo())).append(",")
                    .append(resumo.quantidadeSubmissoes()).append(",")
                    .append(resumo.ultimaSubmissao() == null ? ""
                            : resumo.ultimaSubmissao().format(FORMATO_DATA_HORA))
                    .append(",")
                    .append(escaparCsv(resumo.status())).append(",")
                    .append(resumo.nota() == null ? ""
                            : String.format(Locale.US, "%.2f", resumo.nota()))
                    .append("\n");
        }

        return sb.toString();
    }

    private String escaparCsv(String valor) {
        if (valor == null) {
            return "";
        }

        String sanitizado = protegerContraInjecaoFormula(valor);

        boolean precisaAspas = sanitizado.contains(",") || sanitizado.contains("\"")
                || sanitizado.contains("\n") || sanitizado.contains("\r");
        if (!precisaAspas) {
            return sanitizado;
        }
        return "\"" + sanitizado.replace("\"", "\"\"") + "\"";
    }

    private String protegerContraInjecaoFormula(String valor) {
        String semEspacosEsquerda = valor.stripLeading();
        if (semEspacosEsquerda.isEmpty()) {
            return valor;
        }
        char primeiroCaractere = semEspacosEsquerda.charAt(0);
        if (primeiroCaractere == '=' || primeiroCaractere == '+'
                || primeiroCaractere == '-' || primeiroCaractere == '@') {
            return "'" + valor;
        }
        return valor;
    }
}