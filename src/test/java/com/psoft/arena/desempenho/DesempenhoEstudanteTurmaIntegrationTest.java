package com.psoft.arena.desempenho;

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
        "spring.datasource.url=jdbc:h2:mem:us16;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "arena.llm.chave-mestra=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="
})
@AutoConfigureMockMvc
class DesempenhoEstudanteTurmaIntegrationTest {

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
    Turma turma;
    Atividade ativ1;
    Atividade ativ2;
    Atividade ativ3;

    @BeforeEach
    void preparar() {
        // Dados novos a cada teste (UUID), sem deleteAll, para não interferir nos outros testes.
        ana = estudantes.save(new Estudante("Ana", UUID.randomUUID().toString(), "ana@x.com"));
        bia = estudantes.save(new Estudante("Bia", UUID.randomUUID().toString(), "bia@x.com"));
        turma = new Turma("Psoft A", UUID.randomUUID().toString(), "2026.2", "Prof");
        turma.adicionarEstudante(ana);
        turma.adicionarEstudante(bia);
        turma = turmas.save(turma);

        Problema p = problemas.save(new Problema("Problema", "Descrição", "RF", "RP"));
        Estrategia e = estrategias.save(new Estrategia("Estratégia", TipoEstrategia.CODE_SMELLS, "D", "prompt"));
        ConfiguracaoLlm llm = new ConfiguracaoLlm("modelo", "https://api.exemplo.com/v1", "chave-cifrada");
        // Prazos diferentes: a lista sai ordenada por prazo
        ativ1 = atividades.save(new Atividade("Ativ 1", "Resolva",
                OffsetDateTime.parse("2026-12-10T23:59:00-03:00"), turma, p, e, llm));
        ativ2 = atividades.save(new Atividade("Ativ 2", "Resolva",
                OffsetDateTime.parse("2026-12-11T23:59:00-03:00"), turma, p, e, llm));
        ativ3 = atividades.save(new Atividade("Ativ 3", "Resolva",
                OffsetDateTime.parse("2026-12-12T23:59:00-03:00"), turma, p, e, llm));
    }

    private String rota(Estudante estudante, Turma t) {
        return "/api/estudantes/" + estudante.getId() + "/turmas/" + t.getId() + "/desempenho";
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
    void listaAsAtividadesDaTurmaComASituacaoEOsIndicadores() throws Exception {
        concluirComNota(salvar(ana, ativ1, 1), 7.0);
        concluirComNota(salvar(ana, ativ2, 1), 8.5);
        // ativ3 sem submissão

        mvc.perform(get(rota(ana, turma)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estudanteId").value(ana.getId().intValue()))
                .andExpect(jsonPath("$.nomeEstudante").value("Ana"))
                .andExpect(jsonPath("$.nomeTurma").value("Psoft A"))
                .andExpect(jsonPath("$.quantidadeAtividades").value(3))
                .andExpect(jsonPath("$.quantidadeAtividadesAvaliadas").value(2))
                .andExpect(jsonPath("$.mediaNotas").value(7.75))
                .andExpect(jsonPath("$.maiorNota").value(8.5))
                .andExpect(jsonPath("$.menorNota").value(7.0))
                .andExpect(jsonPath("$.atividades.length()").value(3))
                .andExpect(jsonPath("$.atividades[0].tituloAtividade").value("Ativ 1"))
                .andExpect(jsonPath("$.atividades[0].quantidadeSubmissoes").value(1))
                .andExpect(jsonPath("$.atividades[0].statusUltimaSubmissao").value("CONCLUIDA"))
                .andExpect(jsonPath("$.atividades[0].nota").value(7.0))
                .andExpect(jsonPath("$.atividades[1].tituloAtividade").value("Ativ 2"))
                .andExpect(jsonPath("$.atividades[1].nota").value(8.5))
                .andExpect(jsonPath("$.atividades[2].tituloAtividade").value("Ativ 3"))
                .andExpect(jsonPath("$.atividades[2].quantidadeSubmissoes").value(0))
                .andExpect(jsonPath("$.atividades[2].statusUltimaSubmissao").doesNotExist())
                .andExpect(jsonPath("$.atividades[2].nota").doesNotExist());
    }

    @Test
    void novaVersaoEmAndamentoMantemANotaDaVersaoAvaliada() throws Exception {
        concluirComNota(salvar(ana, ativ1, 1), 7.0);
        salvar(ana, ativ1, 2); // ainda SUBMETIDA

        mvc.perform(get(rota(ana, turma)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.atividades[0].quantidadeSubmissoes").value(2))
                .andExpect(jsonPath("$.atividades[0].statusUltimaSubmissao").value("SUBMETIDA"))
                .andExpect(jsonPath("$.atividades[0].nota").value(7.0))
                .andExpect(jsonPath("$.quantidadeAtividadesAvaliadas").value(1));
    }

    @Test
    void submissaoSemResultadoNaoGeraNotaNemEntraNosIndicadores() throws Exception {
        salvar(ana, ativ1, 1); // SUBMETIDA

        mvc.perform(get(rota(ana, turma)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.atividades[0].quantidadeSubmissoes").value(1))
                .andExpect(jsonPath("$.atividades[0].nota").doesNotExist())
                .andExpect(jsonPath("$.quantidadeAtividadesAvaliadas").value(0))
                .andExpect(jsonPath("$.mediaNotas").doesNotExist())
                .andExpect(jsonPath("$.maiorNota").doesNotExist())
                .andExpect(jsonPath("$.menorNota").doesNotExist());
    }

    @Test
    void naoMisturaSubmissoesDeOutroEstudante() throws Exception {
        concluirComNota(salvar(bia, ativ1, 1), 10.0);
        concluirComNota(salvar(ana, ativ1, 1), 6.0);

        mvc.perform(get(rota(ana, turma)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.atividades[0].quantidadeSubmissoes").value(1))
                .andExpect(jsonPath("$.atividades[0].nota").value(6.0))
                .andExpect(jsonPath("$.maiorNota").value(6.0));
    }

    @Test
    void ignoraSubmissoesDeAtividadesDeOutraTurma() throws Exception {
        Turma outraTurma = turmas.save(new Turma("Psoft B", UUID.randomUUID().toString(), "2026.2", "Prof"));
        Problema p = problemas.save(new Problema("Problema", "Descrição", "RF", "RP"));
        Estrategia e = estrategias.save(new Estrategia("Estratégia", TipoEstrategia.CODE_SMELLS, "D", "prompt"));
        Atividade deOutraTurma = atividades.save(new Atividade("Ativ B", "Resolva",
                OffsetDateTime.parse("2026-12-10T23:59:00-03:00"), outraTurma, p, e,
                new ConfiguracaoLlm("modelo", "https://api.exemplo.com/v1", "chave-cifrada")));
        concluirComNota(salvar(ana, deOutraTurma, 1), 9.0);

        mvc.perform(get(rota(ana, turma)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantidadeAtividades").value(3))
                .andExpect(jsonPath("$.quantidadeAtividadesAvaliadas").value(0));
    }

    @Test
    void turmaSemAtividadesRetornaListaVazia() throws Exception {
        Turma vazia = new Turma("Vazia", UUID.randomUUID().toString(), "2026.2", "Prof");
        vazia.adicionarEstudante(ana);
        vazia = turmas.save(vazia);

        mvc.perform(get(rota(ana, vazia)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantidadeAtividades").value(0))
                .andExpect(jsonPath("$.atividades.length()").value(0))
                .andExpect(jsonPath("$.mediaNotas").doesNotExist());
    }

    @Test
    void estudanteForaDaTurmaRecebe403() throws Exception {
        Estudante carla = estudantes.save(new Estudante("Carla", UUID.randomUUID().toString(), "carla@x.com"));

        mvc.perform(get(rota(carla, turma))).andExpect(status().isForbidden());
    }

    @Test
    void estudanteInexistenteRetorna404() throws Exception {
        mvc.perform(get("/api/estudantes/999999/turmas/" + turma.getId() + "/desempenho"))
                .andExpect(status().isNotFound());
    }

    @Test
    void turmaInexistenteRetorna404() throws Exception {
        mvc.perform(get("/api/estudantes/" + ana.getId() + "/turmas/999999/desempenho"))
                .andExpect(status().isNotFound());
    }

    @Test
    void identificadorInvalidoRetorna400() throws Exception {
        mvc.perform(get("/api/estudantes/abc/turmas/" + turma.getId() + "/desempenho"))
                .andExpect(status().isBadRequest());
    }
}
