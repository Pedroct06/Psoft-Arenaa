package com.psoft.arena.feedback;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.psoft.arena.model.*;
import com.psoft.arena.repository.*;
import com.psoft.arena.service.llm.RespostaLlm;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:us19;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "arena.llm.chave-mestra=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="
})
@AutoConfigureMockMvc
class FeedbackIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired FeedbackRepository feedbacks;
    @Autowired SubmissaoRepository submissoes;
    @Autowired AvaliacaoRepository avaliacoes;
    @Autowired AtividadeRepository atividades;
    @Autowired TurmaRepository turmas;
    @Autowired EstudanteRepository estudantes;
    @Autowired ProblemaRepository problemas;
    @Autowired EstrategiaRepository estrategias;

    Estudante ana;
    Estudante bia;
    Turma turma;
    Turma outraTurma;
    Atividade atividade;
    Atividade segundaAtividade;
    Atividade atividadeDeOutraTurma;
    Submissao concluidaDeAna;
    Submissao pendenteDeAna;
    Avaliacao avaliacaoDeAna;

    @BeforeEach
    void preparar() {
        ana = estudantes.save(new Estudante("Ana", UUID.randomUUID().toString(), "ana@x.com"));
        bia = estudantes.save(new Estudante("Bia", UUID.randomUUID().toString(), "bia@x.com"));

        Turma nova = new Turma("Psoft A", UUID.randomUUID().toString(), "2026.2", "Fabio");
        nova.adicionarEstudante(ana);
        nova.adicionarEstudante(bia);
        turma = turmas.save(nova);
        outraTurma = turmas.save(new Turma("Psoft B", UUID.randomUUID().toString(), "2026.2", "Giovanni"));

        Problema problema = problemas.save(new Problema("Problema", "Descrição", "RF", "RP"));
        Estrategia estrategia = estrategias.save(
                new Estrategia("Estratégia", TipoEstrategia.CODE_SMELLS, "D", "prompt"));
        ConfiguracaoLlm llm = new ConfiguracaoLlm("modelo", "https://api.exemplo.com/v1", "chave-cifrada");
        OffsetDateTime prazo = OffsetDateTime.now().plusDays(5);
        atividade = atividades.save(new Atividade("Ativ 1", "Resolva", prazo, turma, problema, estrategia, llm));
        segundaAtividade = atividades.save(
                new Atividade("Ativ 2", "Resolva", prazo, turma, problema, estrategia, llm));
        atividadeDeOutraTurma = atividades.save(
                new Atividade("Ativ B", "Resolva", prazo, outraTurma, problema, estrategia, llm));

        concluidaDeAna = salvarConcluida(ana, atividade);
        avaliacaoDeAna = avaliacoes.findBySubmissaoId(concluidaDeAna.getId()).orElseThrow();
        pendenteDeAna = submissoes.save(new Submissao(ana.getId(), atividade.getId(), 2, "class Pendente {}"));
    }

    private Submissao salvarConcluida(Estudante estudante, Atividade daAtividade) {
        Submissao submissao = new Submissao(estudante.getId(), daAtividade.getId(), 1, "class Solucao {}");
        submissao.alterarStatus(StatusSubmissao.EM_FILA);
        submissao.alterarStatus(StatusSubmissao.PROCESSANDO);
        submissao.alterarStatus(StatusSubmissao.CONCLUIDA);
        submissao = submissoes.save(submissao);
        avaliacoes.save(Avaliacao.compor(submissao.getId(), List.of(ResultadoModelo.sucesso(
                submissao.getId(), "modelo", new RespostaLlm(7.0, "Justificativa.", List.of("Evidência"))))));
        return submissao;
    }

    private String rota(Atividade daAtividade, Submissao submissao) {
        return "/api/atividades/" + daAtividade.getId() + "/submissoes/" + submissao.getId() + "/feedbacks";
    }

    private ResultActions enviar(Atividade daAtividade, Submissao submissao, Estudante estudante,
                                 String comentario, Boolean concorda) throws Exception {
        ObjectNode corpo = mapper.createObjectNode();
        if (comentario != null) {
            corpo.put("comentario", comentario);
        }
        if (concorda != null) {
            corpo.put("concorda", concorda);
        }
        return mvc.perform(post(rota(daAtividade, submissao))
                .param("estudanteId", estudante.getId().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(corpo.toString()));
    }

    @Test
    void estudanteEnviaFeedbackDaAvaliacaoConcluida() throws Exception {
        enviar(atividade, concluidaDeAna, ana, "A nota ficou baixa demais.", false)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.avaliacaoId").value(avaliacaoDeAna.getId()))
                .andExpect(jsonPath("$.submissaoId").value(concluidaDeAna.getId()))
                .andExpect(jsonPath("$.nomeEstudante").value("Ana"))
                .andExpect(jsonPath("$.comentario").value("A nota ficou baixa demais."))
                .andExpect(jsonPath("$.concorda").value(false))
                .andExpect(jsonPath("$.dataHora").exists());
    }

    @Test
    void novoFeedbackNaoApagaOAnterior() throws Exception {
        enviar(atividade, concluidaDeAna, ana, "Discordo.", false).andExpect(status().isCreated());
        enviar(atividade, concluidaDeAna, ana, "Reli a justificativa e concordo.", true)
                .andExpect(status().isCreated());

        mvc.perform(get(rota(atividade, concluidaDeAna)).param("estudanteId", ana.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].comentario").value("Reli a justificativa e concordo."))
                .andExpect(jsonPath("$[0].concorda").value(true))
                .andExpect(jsonPath("$[1].comentario").value("Discordo."))
                .andExpect(jsonPath("$[1].concorda").value(false));

        assertEquals(2, feedbacks.findBySubmissaoIdOrderByDataHoraDescIdDesc(concluidaDeAna.getId()).size());
    }

    @Test
    void recusaFeedbackDeSubmissaoAindaNaoAvaliada() throws Exception {
        enviar(atividade, pendenteDeAna, ana, "Comentário", true)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.erro").exists());
    }

    @Test
    void estudanteNaoEnviaNemConsultaFeedbackDaSubmissaoDeOutro() throws Exception {
        enviar(atividade, concluidaDeAna, bia, "Comentário", true).andExpect(status().isNotFound());

        mvc.perform(get(rota(atividade, concluidaDeAna)).param("estudanteId", bia.getId().toString()))
                .andExpect(status().isNotFound());
    }

    @Test
    void recusaComentarioVazioOuSemConcordancia() throws Exception {
        enviar(atividade, concluidaDeAna, ana, "   ", true).andExpect(status().isBadRequest());
        enviar(atividade, concluidaDeAna, ana, "Comentário", null).andExpect(status().isBadRequest());
        enviar(atividade, concluidaDeAna, ana, null, true).andExpect(status().isBadRequest());
    }

    @Test
    void professorConsultaOsFeedbacksDaTurma() throws Exception {
        Submissao concluidaDeBia = salvarConcluida(bia, segundaAtividade);
        enviar(atividade, concluidaDeAna, ana, "Feedback da Ana.", true).andExpect(status().isCreated());
        enviar(segundaAtividade, concluidaDeBia, bia, "Feedback da Bia.", false).andExpect(status().isCreated());

        mvc.perform(get("/api/turmas/" + turma.getId() + "/feedbacks").param("professor", "Fabio"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[?(@.nomeEstudante == 'Ana')].comentario").value("Feedback da Ana."))
                .andExpect(jsonPath("$[?(@.nomeEstudante == 'Ana')].matricula").value(ana.getMatricula()))
                .andExpect(jsonPath("$[?(@.nomeEstudante == 'Bia')].concorda").value(false));
    }

    @Test
    void professorFiltraOsFeedbacksPorAtividade() throws Exception {
        Submissao concluidaDeBia = salvarConcluida(bia, segundaAtividade);
        enviar(atividade, concluidaDeAna, ana, "Feedback da Ana.", true).andExpect(status().isCreated());
        enviar(segundaAtividade, concluidaDeBia, bia, "Feedback da Bia.", false).andExpect(status().isCreated());

        mvc.perform(get("/api/turmas/" + turma.getId() + "/feedbacks")
                        .param("professor", "Fabio")
                        .param("atividadeId", segundaAtividade.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].nomeEstudante").value("Bia"));
    }

    @Test
    void filtroComAtividadeDeOutraTurmaRetorna404() throws Exception {
        mvc.perform(get("/api/turmas/" + turma.getId() + "/feedbacks")
                        .param("professor", "Fabio")
                        .param("atividadeId", atividadeDeOutraTurma.getId().toString()))
                .andExpect(status().isNotFound());
    }

    @Test
    void professorQueNaoEhResponsavelRecebe403() throws Exception {
        mvc.perform(get("/api/turmas/" + turma.getId() + "/feedbacks").param("professor", "Giovanni"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.erro").value("O professor não é responsável por esta turma."));
    }

    @Test
    void turmaInexistenteOuSemProfessorInformado() throws Exception {
        mvc.perform(get("/api/turmas/999999/feedbacks").param("professor", "Fabio"))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/turmas/" + turma.getId() + "/feedbacks"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void turmaSemFeedbacksRetornaListaVazia() throws Exception {
        mvc.perform(get("/api/turmas/" + outraTurma.getId() + "/feedbacks").param("professor", "Giovanni"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }
}
