package com.psoft.arena.historico;

import com.psoft.arena.model.StatusSubmissao;
import com.psoft.arena.model.Submissao;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

// A decisão "o resultado já pode ser mostrado?" é do estado da submissão (padrão State).
class SubmissaoResultadoDisponivelTest {

    private Submissao nova() {
        return new Submissao(1L, 1L, 1, "public class Main {}");
    }

    @Test
    void resultadoNaoEstaDisponivelEnquantoNaoConcluida() {
        Submissao s = nova();
        assertFalse(s.resultadoDisponivel());

        s.alterarStatus(StatusSubmissao.EM_FILA);
        assertFalse(s.resultadoDisponivel());

        s.alterarStatus(StatusSubmissao.PROCESSANDO);
        assertFalse(s.resultadoDisponivel());
    }

    @Test
    void resultadoFicaDisponivelQuandoConcluida() {
        Submissao s = nova();
        s.alterarStatus(StatusSubmissao.EM_FILA);
        s.alterarStatus(StatusSubmissao.PROCESSANDO);
        s.alterarStatus(StatusSubmissao.CONCLUIDA);

        assertTrue(s.resultadoDisponivel());
    }

    @Test
    void resultadoNaoEstaDisponivelEmFalha() {
        Submissao s = nova();
        s.alterarStatus(StatusSubmissao.EM_FILA);
        s.alterarStatus(StatusSubmissao.PROCESSANDO);
        s.alterarStatus(StatusSubmissao.FALHA);

        assertFalse(s.resultadoDisponivel());
    }
}
