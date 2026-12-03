package com.psoft.arena.submissao;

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

import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:us14;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "arena.llm.chave-mestra=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="
})
@AutoConfigureMockMvc
class SubmissoesAtividadeIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired SubmissaoRepository submissoes;
    @Autowired AvaliacaoRepository avaliacoes;
    @Autowired AtividadeRepository atividades;
    @Autowired TurmaRepository turmas;
    @Autowired EstudanteRepository estudantes;
    @Autowired ProblemaRepository problemas;
    @Autowired EstrategiaRepository estrategias;

    Estudante ana;
    Estudante bia;
    Atividade atividade;
    Atividade outraAtividade;
    Submissao pendenteDeAna;
    Submissao concluidaDeBia;

    @BeforeEach
    void preparar() {
        ana = estudantes.save(new Estudante("Ana", UUID.randomUUID().toString(), "ana@x.com"));
        bia = estudantes.save(new Estudante("Bia", UUID.randomUUID().toString(), "bia@x.com"));

        Turma turma = new Turma("Psoft A", UUID.randomUUID().toString(), "2026.2", "Fabio");
        turma.adicionarEstudante(ana);
        turma.adicionarEstudante(bia);
        turma = turmas.save(turma);
        Turma outraTurma = turmas.save(new Turma("Psoft B", UUID.randomUUID().toString(), "2026.2", "Giovanni"));

        Problema problema = problemas.save(new Problema("Problema", "Descrição", "RF", "RP"));
        Estrategia estrategia = estrategias.save(
                new Estrategia("Estratégia", TipoEstrategia.CODE_SMELLS, "D", "prompt"));
        ConfiguracaoLlm llm = new ConfiguracaoLlm("modelo", "https://api.exemplo.com/v1", "chave-cifrada");
        OffsetDateTime prazo = OffsetDateTime.now().plusDays(5);
        atividade = atividades.save(new Atividade("Ativ A", "Resolva", prazo, turma, problema, estrategia, llm));
        outraAtividade = atividades.save(
                new Atividade("Ativ B", "Resolva", prazo, outraTurma, problema, estrategia, llm));

        pendenteDeAna = submissoes.save(new Submissao(ana.getId(), atividade.getId(), 1, "class Ana {}"));

        Submissao concluida = new Submissao(bia.getId(), atividade.getId(), 1, "class Bia {}");
        concluida.alterarStatus(StatusSubmissao.EM_FILA);
        concluida.alterarStatus(StatusSubmissao.PROCESSANDO);
        concluida.alterarStatus(StatusSubmissao.CONCLUIDA);
        concluidaDeBia = submissoes.save(concluida);
        avaliacoes.save(Avaliacao.compor(concluidaDeBia.getId(), List.of(ResultadoModelo.sucesso(
                concluidaDeBia.getId(), "modelo", new RespostaLlm(9.0, "Bom código.", List.of("Classe coesa"))))));
    }

    private String rota() {
        return "/api/atividades/" + atividade.getId() + "/submissoes";
    }

    @Test
    void professorListaAsSubmissoesDaAtividade() throws Exception {
        mvc.perform(get(rota()).param("professor", "Fabio"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[?(@.nomeEstudante == 'Ana')].status").value("SUBMETIDA"))
                .andExpect(jsonPath("$[?(@.nomeEstudante == 'Ana')].matricula").value(ana.getMatricula()))
                .andExpect(jsonPath("$[?(@.nomeEstudante == 'Ana')].versao").value(1))
                .andExpect(jsonPath("$[?(@.nomeEstudante == 'Bia')].status").value("CONCLUIDA"))
                .andExpect(jsonPath("$[?(@.nomeEstudante == 'Bia')].nota").value(9.0));
    }

    @Test
    void filtraAsSubmissoesPorStatus() throws Exception {
        mvc.perform(get(rota()).param("professor", "Fabio").param("status", "CONCLUIDA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].nomeEstudante").value("Bia"))
                .andExpect(jsonPath("$[0].dataHora").exists());

        mvc.perform(get(rota()).param("professor", "Fabio").param("status", "FALHA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void submissaoSemResultadoVemSemNota() throws Exception {
        mvc.perform(get(rota()).param("professor", "Fabio").param("status", "SUBMETIDA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nota").value(nullValue()));
    }

    @Test
    void detalhaSubmissaoConcluidaComOResultado() throws Exception {
        mvc.perform(get(rota() + "/" + concluidaDeBia.getId()).param("professor", "Fabio"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resumo.nomeEstudante").value("Bia"))
                .andExpect(jsonPath("$.codigoFonte").value("class Bia {}"))
                .andExpect(jsonPath("$.acompanhamento.statusAtual").exists())
                .andExpect(jsonPath("$.resultado.nota").value(9.0))
                .andExpect(jsonPath("$.resultado.justificativa").value("Bom código."))
                .andExpect(jsonPath("$.resultado.evidencias[0]").value("Classe coesa"));
    }

    @Test
    void detalheDeSubmissaoPendenteVemSemResultado() throws Exception {
        mvc.perform(get(rota() + "/" + pendenteDeAna.getId()).param("professor", "Fabio"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codigoFonte").value("class Ana {}"))
                .andExpect(jsonPath("$.resultado").value(nullValue()));
    }

    @Test
    void professorQueNaoEhResponsavelRecebe403() throws Exception {
        mvc.perform(get(rota()).param("professor", "Giovanni"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.erro").value("O professor não é responsável pela turma desta atividade."));

        mvc.perform(get(rota() + "/" + pendenteDeAna.getId()).param("professor", "Giovanni"))
                .andExpect(status().isForbidden());
    }

    @Test
    void atividadeOuSubmissaoInexistente404() throws Exception {
        mvc.perform(get("/api/atividades/999999/submissoes").param("professor", "Fabio"))
                .andExpect(status().isNotFound());
        mvc.perform(get(rota() + "/999999").param("professor", "Fabio"))
                .andExpect(status().isNotFound());
    }

    @Test
    void submissaoDeOutraAtividadeNaoAparece() throws Exception {
        mvc.perform(get("/api/atividades/" + outraAtividade.getId() + "/submissoes/" + pendenteDeAna.getId())
                        .param("professor", "Giovanni"))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/atividades/" + outraAtividade.getId() + "/submissoes").param("professor", "Giovanni"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void semProfessorOuComStatusInvalido400() throws Exception {
        mvc.perform(get(rota())).andExpect(status().isBadRequest());
        mvc.perform(get(rota()).param("professor", "Fabio").param("status", "QUALQUER"))
                .andExpect(status().isBadRequest());
    }
}
