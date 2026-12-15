package com.psoft.arena.exportacao;

import com.psoft.arena.model.Atividade;
import com.psoft.arena.model.Avaliacao;
import com.psoft.arena.model.ConfiguracaoLlm;
import com.psoft.arena.model.Estrategia;
import com.psoft.arena.model.Estudante;
import com.psoft.arena.model.Problema;
import com.psoft.arena.model.ResultadoModelo;
import com.psoft.arena.model.StatusSubmissao;
import com.psoft.arena.model.Submissao;
import com.psoft.arena.model.TipoEstrategia;
import com.psoft.arena.model.Turma;
import com.psoft.arena.repository.AtividadeRepository;
import com.psoft.arena.repository.AvaliacaoRepository;
import com.psoft.arena.repository.EstrategiaRepository;
import com.psoft.arena.repository.EstudanteRepository;
import com.psoft.arena.repository.ProblemaRepository;
import com.psoft.arena.repository.SubmissaoRepository;
import com.psoft.arena.repository.TurmaRepository;
import com.psoft.arena.service.llm.RespostaLlm;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:us20;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "arena.llm.chave-mestra=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="
})
@AutoConfigureMockMvc
class ExportacaoResultadosIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private TurmaRepository turmas;

    @Autowired
    private EstudanteRepository estudantes;

    @Autowired
    private ProblemaRepository problemas;

    @Autowired
    private EstrategiaRepository estrategias;

    @Autowired
    private AtividadeRepository atividades;

    @Autowired
    private SubmissaoRepository submissoes;

    @Autowired
    private AvaliacaoRepository avaliacoes;

    private Turma turma;
    private Estudante ana;
    private Estudante bia;
    private Atividade atividadeConcluida;
    private Atividade atividadeAberta;

    @BeforeEach
    void preparar() {
        ana = estudantes.save(new Estudante("Ana", UUID.randomUUID().toString(), "ana@x.com"));
        bia = estudantes.save(new Estudante("Bia", UUID.randomUUID().toString(), "bia@x.com"));

        turma = new Turma("Psoft Turma A", UUID.randomUUID().toString(), "2026.2", "Prof");
        turma.adicionarEstudante(ana);
        turma.adicionarEstudante(bia);
        turma = turmas.save(turma);

        Problema problema = problemas.save(new Problema("Problema", "Descrição", "RF", "RP"));
        Estrategia estrategia = estrategias.save(new Estrategia(
                "Estratégia", TipoEstrategia.CODE_SMELLS, "Descrição", "Prompt"));
        ConfiguracaoLlm llm = new ConfiguracaoLlm("modelo", "https://api.exemplo.com/v1", "cifrada");

        atividadeConcluida = new Atividade(
                "Atividade 01",
                "Resolva",
                OffsetDateTime.parse("2026-12-10T23:59:00-03:00"),
                turma,
                problema,
                estrategia,
                llm);
        atividadeConcluida.encerrar();
        atividadeConcluida = atividades.save(atividadeConcluida);

        atividadeAberta = atividades.save(new Atividade(
                "Atividade 02",
                "Resolva",
                OffsetDateTime.parse("2026-12-15T23:59:00-03:00"),
                turma,
                problema,
                estrategia,
                llm));

        Submissao sAna = new Submissao(ana.getId(), atividadeConcluida.getId(), 1, "public class Solucao {}");
        sAna.alterarStatus(StatusSubmissao.EM_FILA);
        sAna.alterarStatus(StatusSubmissao.PROCESSANDO);
        sAna.alterarStatus(StatusSubmissao.CONCLUIDA);
        sAna = submissoes.save(sAna);

        ResultadoModelo rm = ResultadoModelo.sucesso(
                sAna.getId(), "modelo", new RespostaLlm(8.5, "Bom código", List.of("Evidência 1")));
        avaliacoes.save(Avaliacao.compor(sAna.getId(), List.of(rm)));
    }

    @Test
    void exportaCsvDaAtividadeComBom() throws Exception {
        MvcResult result = mvc.perform(get("/atividades/" + atividadeConcluida.getId() + "/resultados/exportar")
                .param("professor", "Prof"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, "text/csv;charset=UTF-8"))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        org.hamcrest.Matchers.allOf(
                                org.hamcrest.Matchers.startsWith("attachment;"),
                                org.hamcrest.Matchers.containsString(
                                        "resultados-atividade-" + atividadeConcluida.getId() + ".csv"))))
                .andReturn();

        String conteudo = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertTrue(conteudo.startsWith("\uFEFF"));

        String[] linhas = conteudo.substring(1).split("\n");
        assertEquals(3, linhas.length);
        assertEquals("estudante,matricula,atividade,quantidade_submissoes,ultima_submissao,status,nota",
                linhas[0]);
        assertTrue(linhas[1].startsWith("Ana," + ana.getMatricula() + ",Atividade 01,1,"));
        assertTrue(linhas[1].endsWith(",CONCLUIDA,8.50"));
        assertEquals("Bia," + bia.getMatricula() + ",Atividade 01,0,,SEM_SUBMISSAO,", linhas[2]);
    }

    @Test
    void exportaCsvDaAtividadeAbertaComSucesso() throws Exception {
        MvcResult result = mvc.perform(get("/atividades/" + atividadeAberta.getId() + "/resultados/exportar")
                .param("professor", "Prof"))
                .andExpect(status().isOk())
                .andReturn();

        String conteudo = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        String[] linhas = conteudo.substring(1).split("\n");

        assertEquals(3, linhas.length);
        assertEquals("Ana," + ana.getMatricula() + ",Atividade 02,0,,SEM_SUBMISSAO,", linhas[1]);
        assertEquals("Bia," + bia.getMatricula() + ",Atividade 02,0,,SEM_SUBMISSAO,", linhas[2]);
    }

    @Test
    void exportaCsvDaTurmaComTodasAsAtividades() throws Exception {
        MvcResult result = mvc.perform(get("/turmas/" + turma.getCodigo() + "/resultados/exportar")
                .param("professor", "Prof"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, "text/csv;charset=UTF-8"))
                .andReturn();

        String conteudo = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        String[] linhas = conteudo.substring(1).split("\n");

        assertEquals(5, linhas.length);
        assertTrue(conteudo.contains("Atividade 01"));
        assertTrue(conteudo.contains("Atividade 02"));
    }

    @Test
    void retornaBadRequestQuandoProfessorEmBranco() throws Exception {
        mvc.perform(get("/atividades/" + atividadeConcluida.getId() + "/resultados/exportar")
                .param("professor", " "))
                .andExpect(status().isBadRequest());

        mvc.perform(get("/turmas/" + turma.getCodigo() + "/resultados/exportar")
                .param("professor", ""))
                .andExpect(status().isBadRequest());
    }

    @Test
    void retornaNotFoundQuandoAtividadeOuTurmaInexistente() throws Exception {
        mvc.perform(get("/atividades/999999/resultados/exportar")
                .param("professor", "Prof"))
                .andExpect(status().isNotFound());

        mvc.perform(get("/turmas/TURMA-INEXISTENTE/resultados/exportar")
                .param("professor", "Prof"))
                .andExpect(status().isNotFound());
    }

    @Test
    void retornaForbiddenQuandoProfessorNaoResponsavel() throws Exception {
        mvc.perform(get("/atividades/" + atividadeConcluida.getId() + "/resultados/exportar")
                .param("professor", "Outro"))
                .andExpect(status().isForbidden());

        mvc.perform(get("/turmas/" + turma.getCodigo() + "/resultados/exportar")
                .param("professor", "Outro"))
                .andExpect(status().isForbidden());
    }
}