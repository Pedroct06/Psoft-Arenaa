package com.psoft.arena.service;

import com.psoft.arena.dto.RankingItemDTO;
import com.psoft.arena.exception.AcessoNegadoException;
import com.psoft.arena.exception.RecursoNaoEncontradoException;
import com.psoft.arena.model.*;
import com.psoft.arena.repository.*;
import com.psoft.arena.service.desempenho.EstatisticasNotas;
import com.psoft.arena.service.desempenho.ResumoEstudanteAtividade;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class RankingService {
    private final TurmaRepository turmas;
    private final AtividadeRepository atividades;
    private final SubmissaoRepository submissoes;
    private final AvaliacaoRepository avaliacoes;

    public RankingService(TurmaRepository turmas, AtividadeRepository atividades,
            SubmissaoRepository submissoes, AvaliacaoRepository avaliacoes) {
        this.turmas = turmas;
        this.atividades = atividades;
        this.submissoes = submissoes;
        this.avaliacoes = avaliacoes;
    }

    public List<RankingItemDTO> porAtividade(
            Long id, Long estudanteId, String professor) {

        Atividade atividade = atividades.findComTurmaEEstudantesById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Atividade não encontrada."));

        Turma turma = atividade.getTurma();
        validarAcesso(turma, estudanteId, professor);

        List<Submissao> envios = submissoes
                .findByAtividadeIdOrderByVersaoAsc(id);

        Set<Long> participantes = envios.stream()
                .map(Submissao::getEstudanteId)
                .collect(Collectors.toSet());

        List<Estudante> estudantes = turma.getEstudantes().stream()
                .filter(e -> participantes.contains(e.getId()))
                .toList();

        return classificar(
                estudantes,
                envios,
                RankingService::notaDaAtividade);
    }

    public List<RankingItemDTO> porTurma(
            Long id, Long estudanteId, String professor) {

        Turma turma = turmas.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Turma não encontrada."));

        validarAcesso(turma, estudanteId, professor);

        List<Long> ids = atividades
                .findByTurmaIdOrderByPrazoSubmissaoAscIdAsc(id)
                .stream()
                .map(Atividade::getId)
                .toList();

        List<Submissao> envios = ids.isEmpty()
                ? List.of()
                : submissoes.findByAtividadeIdIn(ids);

        return classificar(
                turma.getEstudantes(),
                envios,
                RankingService::mediaDaTurma);
    }

    private void validarAcesso(Turma turma, Long estudanteId, String professor) {
        if ((estudanteId == null) == (professor == null) || (professor != null && professor.isBlank())) {
            throw new IllegalArgumentException("Informe estudanteId ou professor, exclusivamente.");
        }
        boolean permitido = professor != null
                ? turma.ehResponsavel(professor)
                : turma.getEstudantes().stream().anyMatch(e -> e.getId().equals(estudanteId));
        if (!permitido) {
            throw new AcessoNegadoException("Solicitante sem acesso ao ranking desta turma.");
        }
    }

    private static Double notaDaAtividade(List<Double> notas) {
        return notas.isEmpty() ? null : notas.get(0);
    }

    private static Double mediaDaTurma(List<Double> notas) {
        return EstatisticasNotas.de(notas).media();
    }

    private record Linha(Estudante estudante, Double pontos) {
    }

    private List<RankingItemDTO> classificar(
        Collection<Estudante> estudantes,
        List<Submissao> envios,
        Function<List<Double>, Double> calcularPontuacao) {

    List<Long> ids = envios.stream()
            .map(Submissao::getId)
            .toList();

    Map<Long, Avaliacao> resultados = ids.isEmpty()
            ? Map.of()
            : avaliacoes.findBySubmissaoIdIn(ids)
                    .stream()
                    .collect(Collectors.toMap(
                            Avaliacao::getSubmissaoId,
                            Function.identity()));

    Map<Long, Map<Long, List<Submissao>>> porEstudante =
            envios.stream()
                    .collect(Collectors.groupingBy(
                            Submissao::getEstudanteId,
                            Collectors.groupingBy(
                                    Submissao::getAtividadeId)));

    List<Linha> linhas = new ArrayList<>();

    for (Estudante estudante : estudantes) {

        List<Double> notas = porEstudante
                .getOrDefault(estudante.getId(), Map.of())
                .values()
                .stream()
                .map(versoes -> ResumoEstudanteAtividade
                        .de(versoes, resultados)
                        .notaFinal())
                .filter(Objects::nonNull)
                .toList();

        Double pontos = calcularPontuacao.apply(notas);

        linhas.add(new Linha(estudante, pontos));
    }

    linhas.sort(
            Comparator.comparing(
                    Linha::pontos,
                    Comparator.nullsLast(Comparator.reverseOrder()))
                    .thenComparing(l -> l.estudante().getId()));

    List<RankingItemDTO> ranking = new ArrayList<>();

    int posicao = 0;

    for (int i = 0; i < linhas.size(); i++) {

        Linha atual = linhas.get(i);

        if (i == 0 || !Objects.equals(
                atual.pontos(),
                linhas.get(i - 1).pontos())) {

            posicao = i + 1;
        }

        ranking.add(new RankingItemDTO(
                posicao,
                atual.estudante().getId(),
                atual.estudante().getNome(),
                atual.pontos()));
    }

    return ranking;
    }
}
