package com.psoft.arena.avaliacao;

import com.psoft.arena.model.Avaliacao;
import com.psoft.arena.model.Notificacao;
import com.psoft.arena.model.ResultadoModelo;
import com.psoft.arena.model.StatusSubmissao;
import com.psoft.arena.model.Submissao;
import com.psoft.arena.repository.AvaliacaoRepository;
import com.psoft.arena.repository.NotificacaoRepository;
import com.psoft.arena.repository.SubmissaoRepository;
import com.psoft.arena.service.AcompanhamentoSubmissaoService;
import com.psoft.arena.service.llm.RespostaLlm;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:resultadoUS11",
        "arena.llm.chave-mestra=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="
})
@AutoConfigureMockMvc
class ResultadoAvaliacaoIntegrationTest {

    @Autowired
    MockMvc api;

    @Autowired
    SubmissaoRepository submissoes;

    @Autowired
    AvaliacaoRepository avaliacoes;

    @Autowired
    NotificacaoRepository notificacoes;

    @Autowired
    AcompanhamentoSubmissaoService acompanhamento;

    @BeforeEach
    void limparNotificacoes() {
        notificacoes.deleteAll();
    }

    private ResultActions consultar(
            long atividadeId, long submissaoId, long estudanteId) throws Exception {
        return api.perform(get(
                "/api/atividades/{atividadeId}/submissoes/{submissaoId}/resultado",
                atividadeId, submissaoId)
                .param("estudanteId", Long.toString(estudanteId)));
    }

    @Test
    void liberaResultadoAoTitularSomenteDepoisDeConcluir() throws Exception {
        long id = submissoes.save(
                new Submissao(5L, 8L, 1, "class Exemplo {}")
        ).getId();

        assertTrue(notificacoes.findByEstudanteIdOrderByDataHoraDesc(5L).isEmpty());

        consultar(8, id, 5).andExpect(status().isConflict());

        acompanhamento.alterarStatus(id, StatusSubmissao.EM_FILA);

        consultar(8, id, 5).andExpect(status().isConflict());

        acompanhamento.alterarStatus(id, StatusSubmissao.PROCESSANDO);

        ResultadoModelo resultado = ResultadoModelo.sucesso(
                id,
                "modelo",
                new RespostaLlm(
                        8.5,
                        "Boa coesão",
                        List.of("Classe com uma responsabilidade"))
        );

        avaliacoes.save(Avaliacao.compor(id, List.of(resultado)));

        consultar(8, id, 5)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.nota").doesNotExist());

        assertTrue(notificacoes.findByEstudanteIdOrderByDataHoraDesc(5L).isEmpty());

        acompanhamento.alterarStatus(id, StatusSubmissao.CONCLUIDA);

        List<Notificacao> notificacoesDoEstudante =
                notificacoes.findByEstudanteIdOrderByDataHoraDesc(5L);

        assertEquals(1, notificacoesDoEstudante.size());
        assertEquals(id, notificacoesDoEstudante.get(0).getSubmissaoId());
        assertEquals(5L, notificacoesDoEstudante.get(0).getEstudanteId());
        assertEquals(
                "O resultado da submissão " + id + " está disponível.",
                notificacoesDoEstudante.get(0).getMensagem());
        assertFalse(notificacoesDoEstudante.get(0).isLida());

        consultar(8, id, 5)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.submissaoId").value(id))
                .andExpect(jsonPath("$.situacao").value("CONCLUIDA"))
                .andExpect(jsonPath("$.nota").value(8.5))
                .andExpect(jsonPath("$.justificativa").value("Boa coesão"))
                .andExpect(jsonPath("$.evidencias[0]")
                        .value("Classe com uma responsabilidade"));

        consultar(8, id, 6)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.nota").doesNotExist());

        consultar(7, id, 5)
                .andExpect(status().isNotFound());
    }

    @Test
    void falhaNaoDisponibilizaResultado() throws Exception {
        long id = submissoes.save(
                new Submissao(5L, 8L, 2, "class Falha {}")
        ).getId();

        acompanhamento.alterarStatus(id, StatusSubmissao.EM_FILA);
        acompanhamento.alterarStatus(id, StatusSubmissao.PROCESSANDO);
        acompanhamento.alterarStatus(id, StatusSubmissao.FALHA);

        consultar(8, id, 5)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.nota").doesNotExist());

        assertTrue(notificacoes.findByEstudanteIdOrderByDataHoraDesc(5L).isEmpty());
    }
}
