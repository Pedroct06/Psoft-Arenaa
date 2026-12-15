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
        "spring.datasource.url=jdbc:h2:mem:us17;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "arena.llm.chave-mestra=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="
})
@AutoConfigureMockMvc
class RankingIntegrationTest {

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
    void rankingAtividadeConsideraQuemSubmeteuEUmaNotaPorAluno() throws Exception {
        concluirComNota(salvar(ana, ativ1, 1), 4);
        concluirComNota(salvar(ana, ativ1, 2), 9);
        salvar(bia, ativ1, 1);
        mvc.perform(get("/api/atividades/{id}/ranking", ativ1.getId()).param("professor", "Prof"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].pontuacao").value(9))
                .andExpect(jsonPath("$[1].nome").value("Bia"))
                .andExpect(jsonPath("$[1].pontuacao").isEmpty());
        mvc.perform(get("/api/atividades/{id}/ranking", ativ2.getId()).param("professor", "Prof"))
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void rankingTurmaCalculaMediaEEmpates() throws Exception {
        Estudante caio = estudantes.save(new Estudante("Caio", UUID.randomUUID().toString(), "caio@x.com"));
        turma.adicionarEstudante(caio);
        turmas.save(turma);
        concluirComNota(salvar(ana, ativ1, 1), 8);
        concluirComNota(salvar(ana, ativ2, 1), 10);
        concluirComNota(salvar(bia, ativ1, 1), 9);
        mvc.perform(get("/api/turmas/{id}/ranking", turma.getId()).param("estudanteId", ana.getId().toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].nome").value("Ana")).andExpect(jsonPath("$[0].pontuacao").value(9))
                .andExpect(jsonPath("$[0].posicao").value(1)).andExpect(jsonPath("$[1].posicao").value(1))
                .andExpect(jsonPath("$[2].posicao").value(3)).andExpect(jsonPath("$[2].pontuacao").isEmpty());
    }

    @Test
void validaSolicitanteNosDoisRankings() throws Exception {

    for (String rota : rotasRanking()) {

        mvc.perform(get(rota))
                .andExpect(status().isBadRequest());

        mvc.perform(get(rota)
                .param("professor", "Prof")
                .param("estudanteId", ana.getId().toString()))
                .andExpect(status().isBadRequest());

        mvc.perform(get(rota)
                .param("professor", "Outro"))
                .andExpect(status().isForbidden());

        mvc.perform(get(rota)
                .param("estudanteId", "-1"))
                .andExpect(status().isForbidden());

        mvc.perform(get(rota)
                .param("professor", "Prof"))
                .andExpect(status().isOk());

        mvc.perform(get(rota)
                .param("estudanteId", bia.getId().toString()))
                .andExpect(status().isOk());
    }
}
    private List<String> rotasRanking() {
    return List.of(
            "/api/atividades/" + ativ1.getId() + "/ranking",
            "/api/turmas/" + turma.getId() + "/ranking");
}
@Test
void estudanteDeOutraTurmaRecebe403NosDoisRankings()
        throws Exception {

    Estudante carla = estudantes.save(
            new Estudante(
                    "Carla",
                    UUID.randomUUID().toString(),
                    "carla@x.com"));

    Turma outra = new Turma(
            "Psoft B",
            UUID.randomUUID().toString(),
            "2026.2",
            "Outro");

    outra.adicionarEstudante(carla);
    turmas.save(outra);

    for (String rota : rotasRanking()) {

        mvc.perform(get(rota)
                .param("estudanteId", carla.getId().toString()))
                .andExpect(status().isForbidden());
    }
}
@Test
void turmaInexistenteRetorna404() throws Exception {

    mvc.perform(get(
            "/api/turmas/{id}/ranking",
            Long.MAX_VALUE)
            .param("professor", "Prof"))
            .andExpect(status().isNotFound());
}
@Test
void atividadeInexistenteRetorna404() throws Exception {

    mvc.perform(get(
            "/api/atividades/{id}/ranking",
            Long.MAX_VALUE)
            .param("professor", "Prof"))
            .andExpect(status().isNotFound());
}
@Test
void empateEmSegundoLugarMantemQuartaPosicaoNosDoisRankings()
        throws Exception {

    Estudante caio = estudantes.save(
            new Estudante(
                    "Caio",
                    UUID.randomUUID().toString(),
                    "caio@x.com"));

    Estudante duda = estudantes.save(
            new Estudante(
                    "Duda",
                    UUID.randomUUID().toString(),
                    "duda@x.com"));

    turma.adicionarEstudante(caio);
    turma.adicionarEstudante(duda);
    turmas.save(turma);

    concluirComNota(salvar(ana, ativ1, 1), 10);
    concluirComNota(salvar(bia, ativ1, 1), 8);
    concluirComNota(salvar(caio, ativ1, 1), 8);
    concluirComNota(salvar(duda, ativ1, 1), 6);

    for (String rota : rotasRanking()) {

        mvc.perform(get(rota)
                .param("professor", "Prof"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[0].posicao").value(1))
                .andExpect(jsonPath("$[1].posicao").value(2))
                .andExpect(jsonPath("$[2].posicao").value(2))
                .andExpect(jsonPath("$[3].posicao").value(4))
                .andExpect(jsonPath("$[1].nome").value("Bia"))
                .andExpect(jsonPath("$[2].nome").value("Caio"));
    }
}
@Test
void professorVazioOuComEspacosRetorna400()
        throws Exception {

    for (String rota : rotasRanking()) {

        mvc.perform(get(rota)
                .param("professor", ""))
                .andExpect(status().isBadRequest());

        mvc.perform(get(rota)
                .param("professor", "   "))
                .andExpect(status().isBadRequest());
    }
}
}
