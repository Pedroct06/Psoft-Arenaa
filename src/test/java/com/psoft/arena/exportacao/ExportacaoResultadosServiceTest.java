package com.psoft.arena.exportacao;

import com.psoft.arena.exception.AcessoNegadoException;
import com.psoft.arena.exception.ConflitoException;
import com.psoft.arena.exception.RecursoNaoEncontradoException;
import com.psoft.arena.model.Atividade;
import com.psoft.arena.model.Avaliacao;
import com.psoft.arena.model.ConfiguracaoLlm;
import com.psoft.arena.model.Estrategia;
import com.psoft.arena.model.Estudante;
import com.psoft.arena.model.Problema;
import com.psoft.arena.model.ResultadoModelo;
import com.psoft.arena.model.StatusAtividade;
import com.psoft.arena.model.StatusSubmissao;
import com.psoft.arena.model.Submissao;
import com.psoft.arena.model.TipoEstrategia;
import com.psoft.arena.model.Turma;
import com.psoft.arena.repository.AtividadeRepository;
import com.psoft.arena.repository.AvaliacaoRepository;
import com.psoft.arena.repository.SubmissaoRepository;
import com.psoft.arena.repository.TurmaRepository;
import com.psoft.arena.service.ExportacaoResultadosService;
import com.psoft.arena.service.llm.RespostaLlm;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ExportacaoResultadosServiceTest {

    @Mock
    private AtividadeRepository atividadeRepository;

    @Mock
    private TurmaRepository turmaRepository;

    @Mock
    private SubmissaoRepository submissaoRepository;

    @Mock
    private AvaliacaoRepository avaliacaoRepository;

    @InjectMocks
    private ExportacaoResultadosService service;

    private Turma turma;
    private Estudante ana;
    private Estudante bia;
    private Atividade atividade1;
    private Atividade atividade2;

    @BeforeEach
    void preparar() {
        ana = criarEstudante(1L, "Ana Silva", "2026001", "ana@ufcg.edu.br");
        bia = criarEstudante(2L, "Bia, Costa", "2026002", "bia@ufcg.edu.br");

        turma = new Turma("Projeto de Software", "PSOFT-01", "2026.2", "Prof. Dalton");
        ReflectionTestUtils.setField(turma, "id", 5L);
        turma.adicionarEstudante(ana);
        turma.adicionarEstudante(bia);

        atividade1 = criarAtividade(10L, "Atividade 1", turma, true);
        atividade2 = criarAtividade(20L, "Atividade 2", turma, true);
    }

    private Estudante criarEstudante(Long id, String nome, String matricula, String email) {
        Estudante e = new Estudante(nome, matricula, email);
        ReflectionTestUtils.setField(e, "id", id);
        return e;
    }

    private Atividade criarAtividade(Long id, String titulo, Turma turma, boolean encerrada) {
        Atividade a = new Atividade(
                titulo,
                "Descrição",
                OffsetDateTime.parse("2026-12-10T23:59:00-03:00"),
                turma,
                new Problema("Prob", "Desc", "RF", "RP"),
                new Estrategia("Estr", TipoEstrategia.CODE_SMELLS, "Desc", "Prompt"),
                new ConfiguracaoLlm("grok-3", "https://api.x.ai/v1", "cifrada"));
        ReflectionTestUtils.setField(a, "id", id);
        if (encerrada) {
            a.encerrar();
        }
        return a;
    }

    private Submissao criarSubmissao(Long id, Long estudanteId, Long atividadeId, int versao, StatusSubmissao status) {
        Submissao s = new Submissao(estudanteId, atividadeId, versao, "public class Main {}");
        ReflectionTestUtils.setField(s, "id", id);
        if (status != StatusSubmissao.SUBMETIDA) {
            s.alterarStatus(StatusSubmissao.EM_FILA);
        }
        if (status == StatusSubmissao.PROCESSANDO
                || status == StatusSubmissao.CONCLUIDA
                || status == StatusSubmissao.FALHA) {
            s.alterarStatus(StatusSubmissao.PROCESSANDO);
        }
        if (status == StatusSubmissao.CONCLUIDA || status == StatusSubmissao.FALHA) {
            s.alterarStatus(status);
        }
        return s;
    }

    private Avaliacao criarAvaliacao(Long submissaoId, double nota) {
        ResultadoModelo rm = ResultadoModelo.sucesso(
                submissaoId, "grok-3", new RespostaLlm(nota, "Justificativa", List.of("Evidência")));
        return Avaliacao.compor(submissaoId, List.of(rm));
    }

    @Test
    void exportaCsvPorAtividadeComColunasMinimasEEscapamento() {
        Submissao anaV1 = criarSubmissao(101L, 1L, 10L, 1, StatusSubmissao.CONCLUIDA);
        Submissao anaV2 = criarSubmissao(102L, 1L, 10L, 2, StatusSubmissao.CONCLUIDA);

        when(atividadeRepository.findComTurmaEEstudantesById(10L)).thenReturn(Optional.of(atividade1));
        when(submissaoRepository.findByAtividadeIdInOrderByVersaoAsc(List.of(10L)))
                .thenReturn(List.of(anaV1, anaV2));
        when(avaliacaoRepository.findBySubmissaoIdIn(anyCollection()))
                .thenReturn(List.of(criarAvaliacao(101L, 6.0), criarAvaliacao(102L, 9.25)));

        String csv = service.exportarPorAtividade(10L, "Prof. Dalton");
        String[] linhas = csv.split("\n");

        assertEquals(3, linhas.length);
        assertEquals("estudante,matricula,atividade,quantidade_submissoes,ultima_submissao,status,nota", linhas[0]);
        assertTrue(linhas[1].startsWith("Ana Silva,2026001,Atividade 1,2,"));
        assertTrue(linhas[1].endsWith(",CONCLUIDA,9.25"));
        assertEquals("\"Bia, Costa\",2026002,Atividade 1,0,,SEM_SUBMISSAO,", linhas[2]);
    }

    @Test
    void exportaCsvPorTurmaConsolidandoAtividadesConcluidas() {
        Submissao anaAtiv1 = criarSubmissao(101L, 1L, 10L, 1, StatusSubmissao.CONCLUIDA);
        Submissao biaAtiv2 = criarSubmissao(102L, 2L, 20L, 1, StatusSubmissao.FALHA);

        when(turmaRepository.findComEstudantesByCodigo("PSOFT-01")).thenReturn(Optional.of(turma));
        when(atividadeRepository.findByTurmaIdAndStatusOrderByPrazoSubmissaoAscIdAsc(5L, StatusAtividade.CONCLUIDA))
                .thenReturn(List.of(atividade1, atividade2));
        when(submissaoRepository.findByAtividadeIdInOrderByVersaoAsc(List.of(10L, 20L)))
                .thenReturn(List.of(anaAtiv1, biaAtiv2));
        when(avaliacaoRepository.findBySubmissaoIdIn(anyCollection()))
                .thenReturn(List.of(criarAvaliacao(101L, 8.0)));

        String csv = service.exportarPorTurma("PSOFT-01", "Prof. Dalton");
        String[] linhas = csv.split("\n");

        assertEquals(5, linhas.length);
        assertTrue(linhas[1].startsWith("Ana Silva,2026001,Atividade 1,1,"));
        assertTrue(linhas[1].endsWith(",CONCLUIDA,8.00"));
        assertEquals("\"Bia, Costa\",2026002,Atividade 1,0,,SEM_SUBMISSAO,", linhas[2]);
        assertEquals("Ana Silva,2026001,Atividade 2,0,,SEM_SUBMISSAO,", linhas[3]);
        assertTrue(linhas[4].startsWith("\"Bia, Costa\",2026002,Atividade 2,1,"));
        assertTrue(linhas[4].endsWith(",FALHA,"));
    }

    @Test
    void validaErrosDeAutorizacaoEstadoERecursoInexistente() {
        when(atividadeRepository.findComTurmaEEstudantesById(99L)).thenReturn(Optional.empty());
        assertThrows(RecursoNaoEncontradoException.class,
                () -> service.exportarPorAtividade(99L, "Prof. Dalton"));

        when(atividadeRepository.findComTurmaEEstudantesById(10L)).thenReturn(Optional.of(atividade1));
        assertThrows(AcessoNegadoException.class,
                () -> service.exportarPorAtividade(10L, "Outro Professor"));

        Atividade aberta = criarAtividade(11L, "Aberta", turma, false);
        when(atividadeRepository.findComTurmaEEstudantesById(11L)).thenReturn(Optional.of(aberta));
        assertThrows(ConflitoException.class,
                () -> service.exportarPorAtividade(11L, "Prof. Dalton"));

        when(turmaRepository.findComEstudantesByCodigo("PSOFT-01")).thenReturn(Optional.of(turma));
        when(atividadeRepository.findByTurmaIdAndStatusOrderByPrazoSubmissaoAscIdAsc(5L, StatusAtividade.CONCLUIDA))
                .thenReturn(List.of());
        assertThrows(ConflitoException.class,
                () -> service.exportarPorTurma("PSOFT-01", "Prof. Dalton"));
    }
}