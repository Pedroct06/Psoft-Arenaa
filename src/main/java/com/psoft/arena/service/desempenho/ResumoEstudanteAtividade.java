package com.psoft.arena.service.desempenho;

import com.psoft.arena.model.Avaliacao;
import com.psoft.arena.model.StatusSubmissao;
import com.psoft.arena.model.Submissao;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Situação de um estudante em uma atividade, calculada a partir das submissões dele.
 *
 * Esta classe é a única dona da regra "qual é a nota final do estudante na atividade":
 * vale a submissão de maior versão que já tem resultado disponível (estado Concluída do
 * padrão State) e uma avaliação gravada. Submissões em fila, em processamento ou com falha
 * nunca contam como nota. As consultas de desempenho (US15, US16) e as próximas
 * (ranking e exportação) reaproveitam a regra daqui, em vez de repeti-la.
 *
 * É um objeto de valor: imutável e sem acesso a banco.
 */
public final class ResumoEstudanteAtividade {

    private final int quantidadeSubmissoes;
    private final Submissao ultimaSubmissao;
    private final Submissao submissaoAvaliada;
    private final Avaliacao avaliacao;

    private ResumoEstudanteAtividade(int quantidadeSubmissoes, Submissao ultimaSubmissao,
                                     Submissao submissaoAvaliada, Avaliacao avaliacao) {
        this.quantidadeSubmissoes = quantidadeSubmissoes;
        this.ultimaSubmissao = ultimaSubmissao;
        this.submissaoAvaliada = submissaoAvaliada;
        this.avaliacao = avaliacao;
    }

    /**
     * @param submissoes todas as submissões do estudante na atividade (pode ser vazia)
     * @param avaliacoesPorSubmissao avaliações indexadas pelo id da submissão
     */
    public static ResumoEstudanteAtividade de(List<Submissao> submissoes,
                                              Map<Long, Avaliacao> avaliacoesPorSubmissao) {
        Submissao ultima = submissoes.stream()
                .max(Comparator.comparingInt(Submissao::getVersao))
                .orElse(null);

        Submissao avaliada = submissoes.stream()
                .filter(s -> s.resultadoDisponivel() && avaliacoesPorSubmissao.containsKey(s.getId()))
                .max(Comparator.comparingInt(Submissao::getVersao))
                .orElse(null);

        Avaliacao avaliacaoFinal = avaliada == null ? null : avaliacoesPorSubmissao.get(avaliada.getId());
        return new ResumoEstudanteAtividade(submissoes.size(), ultima, avaliada, avaliacaoFinal);
    }

    public int quantidadeSubmissoes() {
        return quantidadeSubmissoes;
    }

    public boolean realizouSubmissao() {
        return quantidadeSubmissoes > 0;
    }

    /** Status da submissão de maior versão, ou null se o estudante nunca submeteu. */
    public StatusSubmissao statusUltimaSubmissao() {
        return ultimaSubmissao == null ? null : ultimaSubmissao.getStatus();
    }

    public boolean avaliacaoConcluida() {
        return avaliacao != null;
    }

    /** Nota final, ou null quando não há avaliação concluída. */
    public Double notaFinal() {
        return avaliacao == null ? null : avaliacao.getNota();
    }

    /** Versão da submissão que gerou a nota final, ou null quando não há avaliação concluída. */
    public Integer versaoAvaliada() {
        return submissaoAvaliada == null ? null : submissaoAvaliada.getVersao();
    }

    /** Submissão que gerou a nota final, ou null. */
    public Submissao submissaoAvaliada() {
        return submissaoAvaliada;
    }

    /** Avaliação da submissão que gerou a nota final, ou null. */
    public Avaliacao avaliacao() {
        return avaliacao;
    }
}
