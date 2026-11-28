package com.psoft.arena.avaliacao;

import com.psoft.arena.model.Avaliacao;
import com.psoft.arena.model.ResultadoModelo;
import com.psoft.arena.model.StatusSubmissao;
import com.psoft.arena.model.Submissao;
import com.psoft.arena.repository.AvaliacaoRepository;
import com.psoft.arena.repository.SubmissaoRepository;
import com.psoft.arena.service.AcompanhamentoSubmissaoService;
import com.psoft.arena.service.llm.RespostaLlm;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:resultadoUS11",
        "arena.llm.chave-mestra=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="
})
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
class ResultadoAvaliacaoIntegrationTest {

    @Autowired
    MockMvc api;

    @Autowired
    SubmissaoRepository submissoes;

    @Autowired
    AvaliacaoRepository avaliacoes;

    @Autowired
    AcompanhamentoSubmissaoService acompanhamento;

    private ResultActions consultar(
            long atividadeId, long submissaoId, long estudanteId) throws Exception {

        return api.perform(get(
                "/api/atividades/{atividadeId}/submissoes/{submissaoId}/resultado",
                atividadeId, submissaoId)
                .param("estudanteId", Long.toString(estudanteId)));
    }

    @Test
    void liberaResultadoAoTitularSomenteDepoisDeConcluir(CapturedOutput saida)
            throws Exception {

        long id = submissoes.save(
                new Submissao(5L, 8L, 1, "class Exemplo {}")
        ).getId();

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

        // A nota já existe, mas a submissão ainda está em PROCESSANDO.
        consultar(8, id, 5)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.nota").doesNotExist());

        String aviso = "Estudante 5: resultado da submissão " + id + " disponível.";
        assertFalse(saida.getOut().contains(aviso));

        acompanhamento.alterarStatus(id, StatusSubmissao.CONCLUIDA);

        assertTrue(saida.getOut().contains(aviso));

        consultar(8, id, 5)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.submissaoId").value(id))
                .andExpect(jsonPath("$.situacao").value("CONCLUIDA"))
                .andExpect(jsonPath("$.nota").value(8.5))
                .andExpect(jsonPath("$.justificativa").value("Boa coesão"))
                .andExpect(jsonPath("$.evidencias[0]")
                        .value("Classe com uma responsabilidade"));

        // Outro estudante tenta consultar a mesma submissão.
        consultar(8, id, 6)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.nota").doesNotExist());

        // O titular informa uma atividade diferente.
        consultar(7, id, 5)
                .andExpect(status().isNotFound());
    }

    @Test
    void falhaNaoDisponibilizaResultado(CapturedOutput saida) throws Exception {
        long id = submissoes.save(
                new Submissao(5L, 8L, 2, "class Falha {}")
        ).getId();

        acompanhamento.alterarStatus(id, StatusSubmissao.EM_FILA);
        acompanhamento.alterarStatus(id, StatusSubmissao.PROCESSANDO);
        acompanhamento.alterarStatus(id, StatusSubmissao.FALHA);

        consultar(8, id, 5)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.nota").doesNotExist());

        assertFalse(saida.getOut().contains(
                "resultado da submissão " + id + " disponível."));
    }
}
