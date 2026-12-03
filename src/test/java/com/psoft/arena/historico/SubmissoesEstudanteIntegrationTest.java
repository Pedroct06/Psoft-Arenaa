package com.psoft.arena.historico;

import com.psoft.arena.model.*;
import com.psoft.arena.repository.*;
import com.psoft.arena.service.llm.RespostaLlm;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:us13;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "arena.llm.chave-mestra=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="
})
@AutoConfigureMockMvc
class SubmissoesEstudanteIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired TurmaRepository turmas;
    @Autowired EstudanteRepository estudantes;
    @Autowired ProblemaRepository problemas;
    @Autowired EstrategiaRepository estrategias;
    @Autowired AtividadeRepository atividades;
    @Autowired SubmissaoRepository submissoes;
    @Autowired AvaliacaoRepository avaliacoes;

    Estudante ana;
    Estudante bia;
    Atividade atividade;
    Atividade outraAtividade;

    @BeforeEach
    void preparar() {
        // Dados novos a cada teste (UUID), sem deleteAll, para não interferir nos outros testes.
        ana = estudantes.save(new Estudante("Ana", UUID.randomUUID().toString(), "ana@x.com"));
        bia = estudantes.save(new Estudante("Bia", UUID.randomUUID().toString(), "bia@x.com"));
        Turma turma = new Turma("Psoft A", UUID.randomUUID().toString(), "2026.2", "Prof");
        turma.adicionarEstudante(ana);
        turma.adicionarEstudante(bia);
        turma = turmas.save(turma);
        Problema p = problemas.save(new Problema("Problema", "Descrição", "RF", "RP"));
        Estrategia e = estrategias.save(new Estrategia("Estratégia", TipoEstrategia.CODE_SMELLS, "D", "prompt"));
        OffsetDateTime prazo = OffsetDateTime.parse("2026-12-10T23:59:00-03:00");
        ConfiguracaoLlm llm = new ConfiguracaoLlm("modelo", "https://api.exemplo.com/v1", "chave-cifrada");
        atividade = atividades.save(new Atividade("Ativ A", "Resolva", prazo, turma, p, e, llm));
        outraAtividade = atividades.save(new Atividade("Ativ B", "Resolva", prazo, turma, p, e, llm));
    }

    private Submissao salvar(Estudante estudante, Atividade ativ, int versao) {
        return submissoes.save(new Submissao(estudante.getId(), ativ.getId(), versao, "class V" + versao + " {}"));
    }

    private Submissao concluirComNota(Submissao s, double nota) {
        s.alterarStatus(StatusSubmissao.EM_FILA);
        s.alterarStatus(StatusSubmissao.PROCESSANDO);
        s.alterarStatus(StatusSubmissao.CONCLUIDA);
        s = submissoes.save(s);
        avaliacoes.save(Avaliacao.compor(s.getId(), List.of(ResultadoModelo.sucesso(
                s.getId(), "modelo", new RespostaLlm(nota, "justificativa", List.of("evidência"))))));
        return s;
    }

    @Test
    void novaVersaoNaoApagaAnterior() throws Exception {
        salvar(ana, atividade, 1);
        salvar(ana, atividade, 2);

        mvc.perform(get("/api/estudantes/" + ana.getId() + "/submissoes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                // mais recente primeiro
                .andExpect(jsonPath("$[0].versao").value(2))
                .andExpect(jsonPath("$[1].versao").value(1))
                .andExpect(jsonPath("$[0].tituloAtividade").value("Ativ A"))
                .andExpect(jsonPath("$[0].nomeTurma").value("Psoft A"))
                .andExpect(jsonPath("$[0].codigoTurma").exists())
                .andExpect(jsonPath("$[0].dataHora").exists())
                .andExpect(jsonPath("$[0].status").value("SUBMETIDA"))
                .andExpect(jsonPath("$[0].nota").doesNotExist());
    }

    @Test
    void mostraNotaSomenteQuandoConcluida() throws Exception {
        concluirComNota(salvar(ana, atividade, 1), 8.5);
        salvar(ana, atividade, 2);

        mvc.perform(get("/api/estudantes/" + ana.getId() + "/submissoes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nota").doesNotExist())
                .andExpect(jsonPath("$[1].status").value("CONCLUIDA"))
                .andExpect(jsonPath("$[1].nota").value(8.5));
    }

    @Test
    void estudanteVeSomenteAsProprias() throws Exception {
        salvar(ana, atividade, 1);
        salvar(bia, atividade, 1);

        mvc.perform(get("/api/estudantes/" + ana.getId() + "/submissoes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void filtraPorAtividade() throws Exception {
        salvar(ana, atividade, 1);
        salvar(ana, outraAtividade, 1);

        mvc.perform(get("/api/estudantes/" + ana.getId() + "/submissoes")
                        .param("atividadeId", atividade.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].tituloAtividade").value("Ativ A"));
    }

    @Test
    void estudanteSemSubmissoesRecebeListaVazia() throws Exception {
        mvc.perform(get("/api/estudantes/" + ana.getId() + "/submissoes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void estudanteInexistenteRetorna404() throws Exception {
        mvc.perform(get("/api/estudantes/999999/submissoes")).andExpect(status().isNotFound());
    }

    @Test
    void detalheDeSubmissaoConcluidaTrazResultadoEHistoricoDeEstados() throws Exception {
        Submissao s = concluirComNota(salvar(ana, atividade, 1), 9.0);

        mvc.perform(get("/api/estudantes/" + ana.getId() + "/submissoes/" + s.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resumo.versao").value(1))
                .andExpect(jsonPath("$.resumo.nota").value(9.0))
                .andExpect(jsonPath("$.codigoFonte").value("class V1 {}"))
                .andExpect(jsonPath("$.acompanhamento.statusAtual").value("CONCLUIDA"))
                .andExpect(jsonPath("$.resultado.nota").value(9.0))
                .andExpect(jsonPath("$.resultado.justificativa").value("justificativa"))
                .andExpect(jsonPath("$.resultado.evidencias[0]").value("evidência"));
    }

    @Test
    void detalheDeSubmissaoNaoConcluidaNaoTemResultado() throws Exception {
        Submissao s = salvar(ana, atividade, 1);

        mvc.perform(get("/api/estudantes/" + ana.getId() + "/submissoes/" + s.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resumo.status").value("SUBMETIDA"))
                .andExpect(jsonPath("$.resultado").doesNotExist());
    }

    @Test
    void detalheDeSubmissaoDeOutroEstudanteRetorna404() throws Exception {
        Submissao daBia = salvar(bia, atividade, 1);

        mvc.perform(get("/api/estudantes/" + ana.getId() + "/submissoes/" + daBia.getId()))
                .andExpect(status().isNotFound());
    }

    @Test
    void detalheInexistenteRetorna404() throws Exception {
        mvc.perform(get("/api/estudantes/" + ana.getId() + "/submissoes/999999"))
                .andExpect(status().isNotFound());
    }
}
