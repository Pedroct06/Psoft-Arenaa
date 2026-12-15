package com.psoft.arena.atividade;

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
import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
                "spring.datasource.url=jdbc:h2:mem:us15;DB_CLOSE_DELAY=-1",
                "spring.jpa.hibernate.ddl-auto=create-drop",
                "arena.llm.chave-mestra=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="
})
@AutoConfigureMockMvc
class DesempenhoAtividadeIntegrationTest {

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

        private Estudante ana;
        private Estudante bia;
        private Estudante carlos;
        private Estudante foraDaTurma;
        private Atividade atividade;

        @BeforeEach
        void preparar() {
                ana = estudantes.save(new Estudante("Ana", UUID.randomUUID().toString(), "ana@x.com"));
                bia = estudantes.save(new Estudante("Bia", UUID.randomUUID().toString(), "bia@x.com"));
                carlos = estudantes.save(new Estudante("Carlos", UUID.randomUUID().toString(), "carlos@x.com"));
                foraDaTurma = estudantes.save(new Estudante("Duda", UUID.randomUUID().toString(), "duda@x.com"));

                Turma turma = new Turma("Psoft Turma 1", UUID.randomUUID().toString(), "2026.2", "Prof");
                turma.adicionarEstudante(ana);
                turma.adicionarEstudante(bia);
                turma.adicionarEstudante(carlos);
                turma = turmas.save(turma);

                Problema problema = problemas.save(new Problema("Problema", "Descrição", "RF", "RP"));
                Estrategia estrategia = estrategias.save(new Estrategia(
                                "Estratégia", TipoEstrategia.CODE_SMELLS, "Descrição", "prompt-secreto"));
                ConfiguracaoLlm llm = new ConfiguracaoLlm("modelo", "https://api.exemplo.com/v1",
                                "chave-cifrada-secreta");

                atividade = atividades.save(new Atividade(
                                "Atividade US15",
                                "Resolva o problema",
                                OffsetDateTime.parse("2026-12-10T23:59:00-03:00"),
                                turma,
                                problema,
                                estrategia,
                                llm));
        }

        private MockHttpServletRequestBuilder consultarComoProfessor(String url) {
                return get(url).param("professor", "Prof");
        }

        private Submissao registrarSubmissaoConcluida(Long estudanteId, int versao, double nota, String justificativa) {
                Submissao s = new Submissao(estudanteId, atividade.getId(), versao, "public class Solucao {}");
                s.alterarStatus(StatusSubmissao.EM_FILA);
                s.alterarStatus(StatusSubmissao.PROCESSANDO);
                s.alterarStatus(StatusSubmissao.CONCLUIDA);
                s = submissoes.save(s);

                ResultadoModelo rm = ResultadoModelo.sucesso(
                                s.getId(), "modelo",
                                new RespostaLlm(nota, justificativa, List.of("Evidência " + versao)));
                avaliacoes.save(Avaliacao.compor(s.getId(), List.of(rm)));
                return s;
        }

        @Test
        void recusaDesempenhoDeAtividadeAberta409() throws Exception {
                mvc.perform(consultarComoProfessor("/atividades/" + atividade.getId() + "/desempenho"))
                                .andExpect(status().isConflict())
                                .andExpect(jsonPath("$.erro")
                                                .value("Somente atividades concluídas podem ter seu desempenho consultado."));

                mvc.perform(consultarComoProfessor("/atividades/" + atividade.getId() + "/desempenho/estudantes"))
                                .andExpect(status().isConflict());

                mvc.perform(consultarComoProfessor(
                                "/atividades/" + atividade.getId() + "/desempenho/estudantes/" + ana.getId()))
                                .andExpect(status().isConflict());

                mvc.perform(consultarComoProfessor("/atividades/" + atividade.getId()
                                + "/desempenho/estudantes/matricula/" + ana.getMatricula()))
                                .andExpect(status().isConflict());
        }

        @Test
        void retorna404ParaAtividadeInexistente() throws Exception {
                mvc.perform(consultarComoProfessor("/atividades/999999/desempenho"))
                                .andExpect(status().isNotFound());
        }

        @Test
        void retorna400ParaIdNaoNumerico() throws Exception {
                mvc.perform(consultarComoProfessor("/atividades/abc/desempenho"))
                                .andExpect(status().isBadRequest());
        }

        @Test
        void retornaDesempenhoCompletoAposEncerrarAtividade() throws Exception {
                registrarSubmissaoConcluida(ana.getId(), 1, 6.0, "Versão inicial");
                Submissao anaV2 = registrarSubmissaoConcluida(ana.getId(), 2, 9.0, "Código bem modularizado");
                registrarSubmissaoConcluida(bia.getId(), 1, 7.0, "Bom trabalho");

                Submissao carlosFalha = new Submissao(carlos.getId(), atividade.getId(), 1, "public class Carlos {}");
                carlosFalha.alterarStatus(StatusSubmissao.EM_FILA);
                carlosFalha.alterarStatus(StatusSubmissao.PROCESSANDO);
                carlosFalha.alterarStatus(StatusSubmissao.FALHA);
                submissoes.save(carlosFalha);

                mvc.perform(patch("/atividades/" + atividade.getId() + "/encerrar"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.status").value("CONCLUIDA"));

                mvc.perform(consultarComoProfessor("/atividades/" + atividade.getId() + "/desempenho"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.atividadeId").value(atividade.getId()))
                                .andExpect(jsonPath("$.tituloAtividade").value("Atividade US15"))
                                .andExpect(jsonPath("$.statusAtividade").value("CONCLUIDA"))
                                .andExpect(jsonPath("$.quantidadeEstudantes").value(3))
                                .andExpect(jsonPath("$.quantidadeEstudantesComSubmissao").value(3))
                                .andExpect(jsonPath("$.quantidadeAvaliacoesConcluidas").value(3))
                                .andExpect(jsonPath("$.mediaNotas").value(8.0))
                                .andExpect(jsonPath("$.maiorNota").value(9.0))
                                .andExpect(jsonPath("$.menorNota").value(7.0))
                                .andExpect(jsonPath("$.estudantes.length()").value(3))
                                .andExpect(jsonPath("$.estudantes[0].nome").value("Ana"))
                                .andExpect(jsonPath("$.estudantes[0].nota").value(9.0))
                                .andExpect(jsonPath("$.estudantes[0].versaoAvaliada").value(2))
                                .andExpect(jsonPath("$.estudantes[0].resultadoAvaliacao.submissaoId")
                                                .value(anaV2.getId()))
                                .andExpect(jsonPath("$.estudantes[0].resultadoAvaliacao.justificativa")
                                                .value("Código bem modularizado"))
                                .andExpect(jsonPath("$.estudantes[0].resultadoAvaliacao.evidencias[0]")
                                                .value("Evidência 2"))
                                .andExpect(jsonPath("$.estudantes[1].nome").value("Bia"))
                                .andExpect(jsonPath("$.estudantes[1].nota").value(7.0))
                                .andExpect(jsonPath("$.estudantes[2].nome").value("Carlos"))
                                .andExpect(jsonPath("$.estudantes[2].avaliacaoConcluida").value(false))
                                .andExpect(jsonPath("$.estudantes[2].statusUltimaSubmissao").value("FALHA"))
                                .andExpect(jsonPath("$.estudantes[2].nota").value(Matchers.nullValue()))
                                .andExpect(content().string(Matchers.not(Matchers.containsString("prompt-secreto"))))
                                .andExpect(content().string(
                                                Matchers.not(Matchers.containsString("chave-cifrada-secreta"))));

                mvc.perform(consultarComoProfessor("/atividades/" + atividade.getId() + "/desempenho/estudantes"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.length()").value(3))
                                .andExpect(jsonPath("$[0].nota").value(9.0));
        }

        @Test
        void consultaDesempenhoIndividualPorIdEMatricula() throws Exception {
                registrarSubmissaoConcluida(bia.getId(), 1, 8.5, "Coesão adequada");
                atividade.encerrar();
                atividades.save(atividade);

                mvc.perform(consultarComoProfessor(
                                "/atividades/" + atividade.getId() + "/desempenho/estudantes/" + bia.getId()))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.estudanteId").value(bia.getId()))
                                .andExpect(jsonPath("$.matricula").value(bia.getMatricula()))
                                .andExpect(jsonPath("$.nota").value(8.5))
                                .andExpect(jsonPath("$.resultadoAvaliacao.justificativa").value("Coesão adequada"));

                mvc.perform(consultarComoProfessor("/atividades/" + atividade.getId()
                                + "/desempenho/estudantes/matricula/" + bia.getMatricula()))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.estudanteId").value(bia.getId()))
                                .andExpect(jsonPath("$.nota").value(8.5));

                mvc.perform(consultarComoProfessor(
                                "/atividades/" + atividade.getId() + "/desempenho/estudantes/" + carlos.getId()))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.realizouSubmissao").value(false))
                                .andExpect(jsonPath("$.nota").value(Matchers.nullValue()))
                                .andExpect(jsonPath("$.resultadoAvaliacao").value(Matchers.nullValue()));

                mvc.perform(consultarComoProfessor(
                                "/atividades/" + atividade.getId() + "/desempenho/estudantes/" + foraDaTurma.getId()))
                                .andExpect(status().isNotFound());

                mvc.perform(consultarComoProfessor("/atividades/" + atividade.getId()
                                + "/desempenho/estudantes/matricula/" + foraDaTurma.getMatricula()))
                                .andExpect(status().isNotFound());
        }

        @Test
        void atividadeConcluidaSemSubmissoesRetornaMetricasZeradasENotasNulas() throws Exception {
                atividade.encerrar();
                atividades.save(atividade);

                mvc.perform(consultarComoProfessor("/atividades/" + atividade.getId() + "/desempenho"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.quantidadeEstudantes").value(3))
                                .andExpect(jsonPath("$.quantidadeEstudantesComSubmissao").value(0))
                                .andExpect(jsonPath("$.quantidadeAvaliacoesConcluidas").value(0))
                                .andExpect(jsonPath("$.mediaNotas").value(Matchers.nullValue()))
                                .andExpect(jsonPath("$.maiorNota").value(Matchers.nullValue()))
                                .andExpect(jsonPath("$.menorNota").value(Matchers.nullValue()));
        }

        @Test
        void recusaProfessorDeOutraTurmaNasQuatroConsultas() throws Exception {
                atividade.encerrar();
                atividades.save(atividade);

                String base = "/atividades/" + atividade.getId() + "/desempenho";
                List<String> urls = List.of(
                                base,
                                base + "/estudantes",
                                base + "/estudantes/" + ana.getId(),
                                base + "/estudantes/matricula/" + ana.getMatricula());

                for (String url : urls) {
                        mvc.perform(get(url).param("professor", "Outro Professor"))
                                        .andExpect(status().isForbidden());
                }
        }

        @Test
        void consideraSomenteEstudantesDaTurmaNasMetricas() throws Exception {
                registrarSubmissaoConcluida(ana.getId(), 1, 8.0, "Avaliação da Ana");
                registrarSubmissaoConcluida(foraDaTurma.getId(), 1, 2.0, "Avaliação externa");

                atividade.encerrar();
                atividades.save(atividade);

                mvc.perform(consultarComoProfessor(
                                "/atividades/" + atividade.getId() + "/desempenho"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.quantidadeEstudantes").value(3))
                                .andExpect(jsonPath("$.quantidadeEstudantesComSubmissao").value(1))
                                .andExpect(jsonPath("$.quantidadeAvaliacoesConcluidas").value(1))
                                .andExpect(jsonPath("$.mediaNotas").value(8.0))
                                .andExpect(jsonPath("$.maiorNota").value(8.0))
                                .andExpect(jsonPath("$.menorNota").value(8.0));
        }
}
