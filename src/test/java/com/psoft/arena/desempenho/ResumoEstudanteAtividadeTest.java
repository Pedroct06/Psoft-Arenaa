package com.psoft.arena.desempenho;

import com.psoft.arena.model.Avaliacao;
import com.psoft.arena.model.ResultadoModelo;
import com.psoft.arena.model.StatusSubmissao;
import com.psoft.arena.model.Submissao;
import com.psoft.arena.service.desempenho.ResumoEstudanteAtividade;
import com.psoft.arena.service.llm.RespostaLlm;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ResumoEstudanteAtividadeTest {

    private final Map<Long, Avaliacao> avaliacoes = new HashMap<>();

    private Submissao submissao(long id, int versao) {
        Submissao s = new Submissao(10L, 7L, versao, "class A {}");
        ReflectionTestUtils.setField(s, "id", id);
        return s;
    }

    private Submissao concluida(long id, int versao, double nota) {
        Submissao s = submissao(id, versao);
        s.alterarStatus(StatusSubmissao.EM_FILA);
        s.alterarStatus(StatusSubmissao.PROCESSANDO);
        s.alterarStatus(StatusSubmissao.CONCLUIDA);
        avaliacoes.put(id, Avaliacao.compor(id, List.of(ResultadoModelo.sucesso(
                id, "modelo", new RespostaLlm(nota, "justificativa", List.of("evidência"))))));
        return s;
    }

    private Submissao falha(long id, int versao) {
        Submissao s = submissao(id, versao);
        s.alterarStatus(StatusSubmissao.EM_FILA);
        s.alterarStatus(StatusSubmissao.PROCESSANDO);
        s.alterarStatus(StatusSubmissao.FALHA);
        return s;
    }

    @Test
    void semSubmissoesNaoTemNemStatusNemNota() {
        ResumoEstudanteAtividade r = ResumoEstudanteAtividade.de(List.of(), avaliacoes);

        assertEquals(0, r.quantidadeSubmissoes());
        assertFalse(r.realizouSubmissao());
        assertNull(r.statusUltimaSubmissao());
        assertFalse(r.avaliacaoConcluida());
        assertNull(r.notaFinal());
        assertNull(r.versaoAvaliada());
    }

    @Test
    void usaANotaDaSubmissaoConcluida() {
        ResumoEstudanteAtividade r = ResumoEstudanteAtividade.de(List.of(concluida(1, 1, 8.5)), avaliacoes);

        assertEquals(1, r.quantidadeSubmissoes());
        assertTrue(r.realizouSubmissao());
        assertTrue(r.avaliacaoConcluida());
        assertEquals(8.5, r.notaFinal());
        assertEquals(1, r.versaoAvaliada());
        assertEquals(StatusSubmissao.CONCLUIDA, r.statusUltimaSubmissao());
    }

    @Test
    void entreVariasConcluidasVaiAMaiorVersao() {
        ResumoEstudanteAtividade r = ResumoEstudanteAtividade.de(
                List.of(concluida(1, 1, 6.0), concluida(2, 2, 9.0)), avaliacoes);

        assertEquals(9.0, r.notaFinal());
        assertEquals(2, r.versaoAvaliada());
        assertEquals(2L, r.submissaoAvaliada().getId());
    }

    @Test
    void novaVersaoEmAndamentoNaoApagaANotaDaAnterior() {
        ResumoEstudanteAtividade r = ResumoEstudanteAtividade.de(
                List.of(concluida(1, 1, 7.0), submissao(2, 2)), avaliacoes);

        assertEquals(2, r.quantidadeSubmissoes());
        assertEquals(StatusSubmissao.SUBMETIDA, r.statusUltimaSubmissao());
        assertEquals(7.0, r.notaFinal());
        assertEquals(1, r.versaoAvaliada());
    }

    @Test
    void submissaoComFalhaNaoGeraNota() {
        ResumoEstudanteAtividade r = ResumoEstudanteAtividade.de(List.of(falha(1, 1)), avaliacoes);

        assertEquals(StatusSubmissao.FALHA, r.statusUltimaSubmissao());
        assertFalse(r.avaliacaoConcluida());
        assertNull(r.notaFinal());
    }

    @Test
    void concluidaSemAvaliacaoGravadaNaoGeraNota() {
        Submissao s = concluida(1, 1, 8.0);
        avaliacoes.clear();

        ResumoEstudanteAtividade r = ResumoEstudanteAtividade.de(List.of(s), avaliacoes);

        assertFalse(r.avaliacaoConcluida());
        assertNull(r.notaFinal());
    }

    @Test
    void ultimaSubmissaoEhADeMaiorVersaoMesmoForaDeOrdem() {
        ResumoEstudanteAtividade r = ResumoEstudanteAtividade.de(
                List.of(submissao(2, 2), falha(1, 1)), avaliacoes);

        assertEquals(StatusSubmissao.SUBMETIDA, r.statusUltimaSubmissao());
    }
}
