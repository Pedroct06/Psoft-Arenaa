package com.psoft.arena.service;

import com.psoft.arena.model.Atividade;
import com.psoft.arena.model.Avaliacao;
import com.psoft.arena.model.Estudante;
import com.psoft.arena.model.Submissao;
import com.psoft.arena.model.Turma;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

public record ResumoEstudanteAtividade(
        Estudante estudante,
        Atividade atividade,
        int quantidadeSubmissoes,
        LocalDateTime ultimaSubmissao,
        String status,
        Double nota) {

    public static final String STATUS_SEM_SUBMISSAO = "SEM_SUBMISSAO";

    public static ResumoEstudanteAtividade calcular(
            Estudante estudante,
            Atividade atividade,
            List<Submissao> submissoes,
            Map<Long, Avaliacao> avaliacoesPorSubmissao) {

        if (submissoes == null || submissoes.isEmpty()) {
            return new ResumoEstudanteAtividade(
                    estudante,
                    atividade,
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

        return new ResumoEstudanteAtividade(
                estudante,
                atividade,
                submissoes.size(),
                ultimaSubmissao.getDataHoraSubmissao(),
                ultimaSubmissao.getStatus().name(),
                nota);
    }

    public static List<Estudante> ordenarEstudantesDaTurma(Turma turma) {
        return turma.getEstudantes().stream()
                .sorted(Comparator.comparing(Estudante::getNome, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(Estudante::getMatricula))
                .toList();
    }
}