package com.psoft.arena.atividade;

import com.psoft.arena.dto.DesempenhoAtividadeResponseDTO;
import com.psoft.arena.dto.DesempenhoEstudanteResponseDTO;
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
import com.psoft.arena.service.DesempenhoAtividadeService;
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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DesempenhoAtividadeServiceTest {

    @Mock
    private AtividadeRepository atividadeRepository;

    @Mock
    private SubmissaoRepository submissaoRepository;

    @Mock
    private AvaliacaoRepository avaliacaoRepository;

    @InjectMocks
    private DesempenhoAtividadeService service;

    private Estudante ana;
    private Estudante bia;
    private Estudante carlos;
    private Estudante foraDaTurma;
    private Atividade atividade;

    @BeforeEach
    void preparar() {
        ana = criarEstudante(1L, "Ana", "2026001", "ana@x.com");
        bia = criarEstudante(2L, "Bia", "2026002", "bia@x.com");
        carlos = criarEstudante(3L, "Carlos", "2026003", "carlos@x.com");
        foraDaTurma = criarEstudante(99L, "Duda", "2026099", "duda@x.com");

        Turma turma = new Turma("Psoft", "T1", "2026.2", "Prof");
        turma.adicionarEstudante(ana);
        turma.adicionarEstudante(bia);
        turma.adicionarEstudante(carlos);

        atividade = new Atividade(
                "Ativ 1",
                "Resolva",
                OffsetDateTime.parse("2026-12-10T23:59:00-03:00"),
                turma,
                new Problema("Prob", "Desc", "RF", "RP"),
                new Estrategia("Estr", TipoEstrategia.CODE_SMELLS, "D", "prompt"),
                new ConfiguracaoLlm("modelo", "https://api.exemplo.com/v1", "cifrada"));
        ReflectionTestUtils.setField(atividade, "id", 10L);
        atividade.encerrar();
    }

    private Estudante criarEstudante(Long id, String nome, String matricula, String email) {
        Estudante e = new Estudante(nome, matricula, email);
        ReflectionTestUtils.setField(e, "id", id);
        return e;
    }

    private Submissao criarSubmissao(Long id, Long estudanteId, int versao, StatusSubmissao statusFinal) {
        Submissao s = new Submissao(estudanteId, 10L, versao, "public class Solucao {}");
        ReflectionTestUtils.setField(s, "id", id);
        if (statusFinal != StatusSubmissao.SUBMETIDA) {
            s.alterarStatus(StatusSubmissao.EM_FILA);
        }
        if (statusFinal == StatusSubmissao.PROCESSANDO
                || statusFinal == StatusSubmissao.CONCLUIDA
                || statusFinal == StatusSubmissao.FALHA) {
            s.alterarStatus(StatusSubmissao.PROCESSANDO);
        }
        if (statusFinal == StatusSubmissao.CONCLUIDA || statusFinal == StatusSubmissao.FALHA) {
            s.alterarStatus(statusFinal);
        }
        return s;
    }

    private Avaliacao criarAvaliacao(Long submissaoId, double nota, String justificativa, List<String> evidencias) {
        ResultadoModelo resultado = ResultadoModelo.sucesso(
                submissaoId, "modelo", new RespostaLlm(nota, justificativa, evidencias));
        return Avaliacao.compor(submissaoId, List.of(resultado));
    }

    @Test
    void recusaConsultaQuandoAtividadeNaoExiste() {
        when(atividadeRepository.findComTurmaEEstudantesById(10L)).thenReturn(Optional.empty());

        assertThrows(RecursoNaoEncontradoException.class, () -> service.consultarDesempenho(10L, "Prof"));
        verifyNoInteractions(submissaoRepository, avaliacaoRepository);
    }

    @Test
    void recusaConsultaQuandoAtividadeAindaEstaAberta() {
        Turma turma = atividade.getTurma();
        Atividade aberta = new Atividade(
                "Aberta",
                "Desc",
                OffsetDateTime.parse("2026-12-10T23:59:00-03:00"),
                turma,
                atividade.getProblema(),
                atividade.getEstrategia(),
                atividade.getConfiguracaoLlm());
        ReflectionTestUtils.setField(aberta, "id", 11L);

        when(atividadeRepository.findComTurmaEEstudantesById(11L)).thenReturn(Optional.of(aberta));

        assertThrows(ConflitoException.class, () -> service.consultarDesempenho(11L, "Prof"));
        assertThrows(ConflitoException.class, () -> service.consultarDesempenhoEstudante(11L, 1L, "Prof"));
        verifyNoInteractions(submissaoRepository, avaliacaoRepository);
    }

    @Test
    void calculaEstatisticasEDesempenhoIndividualComMultiplasVersoes() {
        Submissao anaV1 = criarSubmissao(101L, 1L, 1, StatusSubmissao.CONCLUIDA);
        Submissao anaV2 = criarSubmissao(102L, 1L, 2, StatusSubmissao.CONCLUIDA);
        Submissao biaV1 = criarSubmissao(103L, 2L, 1, StatusSubmissao.CONCLUIDA);

        Avaliacao avAnaV1 = criarAvaliacao(101L, 5.0, "Faltou coesão", List.of("Classe longa"));
        Avaliacao avAnaV2 = criarAvaliacao(102L, 9.0, "Excelente refatoração", List.of("Métodos curtos"));
        Avaliacao avBiaV1 = criarAvaliacao(103L, 7.0, "Boa estrutura", List.of("Poucos smells"));

        when(atividadeRepository.findComTurmaEEstudantesById(10L)).thenReturn(Optional.of(atividade));
        when(submissaoRepository.findByAtividadeIdOrderByVersaoAsc(10L))
                .thenReturn(List.of(anaV1, anaV2, biaV1));
        when(avaliacaoRepository.findBySubmissaoIdIn(anyCollection()))
                .thenReturn(List.of(avAnaV1, avAnaV2, avBiaV1));

        DesempenhoAtividadeResponseDTO desempenho = service.consultarDesempenho(10L, "Prof");

        assertEquals(10L, desempenho.atividadeId());
        assertEquals("Ativ 1", desempenho.tituloAtividade());
        assertEquals("T1", desempenho.codigoTurma());
        assertEquals(StatusAtividade.CONCLUIDA, desempenho.statusAtividade());
        assertEquals(3, desempenho.quantidadeEstudantes());
        assertEquals(2, desempenho.quantidadeEstudantesComSubmissao());
        assertEquals(3, desempenho.quantidadeAvaliacoesConcluidas());
        assertEquals(8.0, desempenho.mediaNotas());
        assertEquals(9.0, desempenho.maiorNota());
        assertEquals(7.0, desempenho.menorNota());

        assertEquals(3, desempenho.estudantes().size());

        DesempenhoEstudanteResponseDTO dAna = desempenho.estudantes().get(0);
        assertEquals("Ana", dAna.nome());
        assertTrue(dAna.realizouSubmissao());
        assertEquals(2, dAna.quantidadeSubmissoes());
        assertEquals(2, dAna.versaoAvaliada());
        assertEquals(9.0, dAna.nota());
        assertNotNull(dAna.resultadoAvaliacao());
        assertEquals(102L, dAna.resultadoAvaliacao().getSubmissaoId());
        assertEquals("Excelente refatoração", dAna.resultadoAvaliacao().getJustificativa());

        DesempenhoEstudanteResponseDTO dBia = desempenho.estudantes().get(1);
        assertEquals("Bia", dBia.nome());
        assertEquals(7.0, dBia.nota());

        DesempenhoEstudanteResponseDTO dCarlos = desempenho.estudantes().get(2);
        assertEquals("Carlos", dCarlos.nome());
        assertFalse(dCarlos.realizouSubmissao());
        assertEquals(0, dCarlos.quantidadeSubmissoes());
        assertFalse(dCarlos.avaliacaoConcluida());
        assertNull(dCarlos.nota());
        assertNull(dCarlos.resultadoAvaliacao());
    }

    @Test
    void retornaNotasNulasQuandoNenhumaAvaliacaoFoiConcluida() {
        Submissao anaFalha = criarSubmissao(101L, 1L, 1, StatusSubmissao.FALHA);

        when(atividadeRepository.findComTurmaEEstudantesById(10L)).thenReturn(Optional.of(atividade));
        when(submissaoRepository.findByAtividadeIdOrderByVersaoAsc(10L)).thenReturn(List.of(anaFalha));
        when(avaliacaoRepository.findBySubmissaoIdIn(anyCollection())).thenReturn(List.of());

        DesempenhoAtividadeResponseDTO desempenho = service.consultarDesempenho(10L, "Prof");

        assertEquals(3, desempenho.quantidadeEstudantes());
        assertEquals(1, desempenho.quantidadeEstudantesComSubmissao());
        assertEquals(0, desempenho.quantidadeAvaliacoesConcluidas());
        assertNull(desempenho.mediaNotas());
        assertNull(desempenho.maiorNota());
        assertNull(desempenho.menorNota());

        DesempenhoEstudanteResponseDTO dAna = desempenho.estudantes().get(0);
        assertTrue(dAna.realizouSubmissao());
        assertEquals(StatusSubmissao.FALHA, dAna.statusUltimaSubmissao());
        assertFalse(dAna.avaliacaoConcluida());
        assertNull(dAna.nota());
        assertNull(dAna.resultadoAvaliacao());
    }

    @Test
    void preservaUltimaAvaliacaoConcluidaQuandoNovaVersaoFalha() {
        Submissao anaV1 = criarSubmissao(101L, 1L, 1, StatusSubmissao.CONCLUIDA);
        Submissao anaV2 = criarSubmissao(102L, 1L, 2, StatusSubmissao.FALHA);
        Avaliacao avAnaV1 = criarAvaliacao(101L, 8.5, "Bom código", List.of("Coeso"));

        when(atividadeRepository.findComTurmaEEstudantesById(10L)).thenReturn(Optional.of(atividade));
        when(submissaoRepository.findByEstudanteIdAndAtividadeIdOrderByVersaoAsc(1L, 10L))
                .thenReturn(List.of(anaV1, anaV2));
        when(avaliacaoRepository.findBySubmissaoIdIn(anyCollection())).thenReturn(List.of(avAnaV1));

        DesempenhoEstudanteResponseDTO dAna = service.consultarDesempenhoEstudante(10L, 1L, "Prof");

        assertEquals(2, dAna.quantidadeSubmissoes());
        assertEquals(1, dAna.versaoAvaliada());
        assertEquals(StatusSubmissao.FALHA, dAna.statusUltimaSubmissao());
        assertTrue(dAna.avaliacaoConcluida());
        assertEquals(8.5, dAna.nota());
        assertNotNull(dAna.resultadoAvaliacao());
    }

    @Test
    void arredondaMediaNotasParaDuasCasasDecimais() {
        Submissao s1 = criarSubmissao(101L, 1L, 1, StatusSubmissao.CONCLUIDA);
        Submissao s2 = criarSubmissao(102L, 2L, 1, StatusSubmissao.CONCLUIDA);
        Submissao s3 = criarSubmissao(103L, 3L, 1, StatusSubmissao.CONCLUIDA);

        when(atividadeRepository.findComTurmaEEstudantesById(10L)).thenReturn(Optional.of(atividade));
        when(submissaoRepository.findByAtividadeIdOrderByVersaoAsc(10L)).thenReturn(List.of(s1, s2, s3));
        when(avaliacaoRepository.findBySubmissaoIdIn(anyCollection())).thenReturn(List.of(
                criarAvaliacao(101L, 10.0, "Ótimo", List.of("E1")),
                criarAvaliacao(102L, 9.0, "Muito bom", List.of("E2")),
                criarAvaliacao(103L, 8.5, "Bom", List.of("E3"))
        ));

        DesempenhoAtividadeResponseDTO desempenho = service.consultarDesempenho(10L, "Prof");

        assertEquals(9.17, desempenho.mediaNotas());
        assertEquals(10.0, desempenho.maiorNota());
        assertEquals(8.5, desempenho.menorNota());
    }

    @Test
    void consultaDesempenhoIndividualPorMatriculaEValidaEstudanteDaTurma() {
        Submissao s1 = criarSubmissao(101L, 2L, 1, StatusSubmissao.CONCLUIDA);
        Avaliacao av = criarAvaliacao(101L, 7.5, "Adequado", List.of("Baixo acoplamento"));

        when(atividadeRepository.findComTurmaEEstudantesById(10L)).thenReturn(Optional.of(atividade));
        when(submissaoRepository.findByEstudanteIdAndAtividadeIdOrderByVersaoAsc(2L, 10L))
                .thenReturn(List.of(s1));
        when(avaliacaoRepository.findBySubmissaoIdIn(anyCollection())).thenReturn(List.of(av));

        DesempenhoEstudanteResponseDTO dto = service.consultarDesempenhoEstudantePorMatricula(10L, " 2026002 ", "Prof");
        assertEquals("Bia", dto.nome());
        assertEquals(7.5, dto.nota());
        assertEquals(List.of("Baixo acoplamento"), dto.resultadoAvaliacao().getEvidencias());

        assertThrows(RecursoNaoEncontradoException.class,
                () -> service.consultarDesempenhoEstudante(10L, foraDaTurma.getId(), "Prof"));
        assertThrows(RecursoNaoEncontradoException.class,
                () -> service.consultarDesempenhoEstudantePorMatricula(10L, foraDaTurma.getMatricula(), "Prof"));
    }
}
