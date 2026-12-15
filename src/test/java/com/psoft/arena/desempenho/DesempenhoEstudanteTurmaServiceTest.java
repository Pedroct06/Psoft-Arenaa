package com.psoft.arena.desempenho;

import com.psoft.arena.dto.AtividadeDesempenhoEstudanteDTO;
import com.psoft.arena.dto.DesempenhoEstudanteTurmaResponseDTO;
import com.psoft.arena.exception.AcessoNegadoException;
import com.psoft.arena.exception.RecursoNaoEncontradoException;
import com.psoft.arena.model.*;
import com.psoft.arena.repository.AtividadeRepository;
import com.psoft.arena.repository.AvaliacaoRepository;
import com.psoft.arena.repository.EstudanteRepository;
import com.psoft.arena.repository.SubmissaoRepository;
import com.psoft.arena.repository.TurmaRepository;
import com.psoft.arena.service.DesempenhoEstudanteTurmaService;
import com.psoft.arena.service.llm.RespostaLlm;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DesempenhoEstudanteTurmaServiceTest {

    @Mock EstudanteRepository estudanteRepository;
    @Mock TurmaRepository turmaRepository;
    @Mock AtividadeRepository atividadeRepository;
    @Mock SubmissaoRepository submissaoRepository;
    @Mock AvaliacaoRepository avaliacaoRepository;

    DesempenhoEstudanteTurmaService service;
    Estudante ana;
    Turma turma;

    @BeforeEach
    void preparar() {
        service = new DesempenhoEstudanteTurmaService(estudanteRepository, turmaRepository,
                atividadeRepository, submissaoRepository, avaliacaoRepository);
        ana = new Estudante("Ana", "M1", "ana@x.com");
        ReflectionTestUtils.setField(ana, "id", 10L);
        turma = new Turma("Psoft", "T1", "2026.2", "Prof");
        ReflectionTestUtils.setField(turma, "id", 3L);
        turma.adicionarEstudante(ana);
    }

    private Atividade atividade(long id, String titulo) {
        Atividade a = new Atividade(titulo, "Resolva", OffsetDateTime.parse("2026-12-10T23:59:00-03:00"),
                turma, new Problema("Prob", "Desc", "RF", "RP"),
                new Estrategia("Estr", TipoEstrategia.CODE_SMELLS, "D", "prompt"),
                new ConfiguracaoLlm("m", "https://a.com", "cifrada"));
        ReflectionTestUtils.setField(a, "id", id);
        return a;
    }

    private Submissao submissao(long id, long atividadeId, int versao) {
        Submissao s = new Submissao(10L, atividadeId, versao, "class A {}");
        ReflectionTestUtils.setField(s, "id", id);
        return s;
    }

    private Submissao concluir(Submissao s) {
        s.alterarStatus(StatusSubmissao.EM_FILA);
        s.alterarStatus(StatusSubmissao.PROCESSANDO);
        s.alterarStatus(StatusSubmissao.CONCLUIDA);
        return s;
    }

    private Avaliacao avaliacao(long submissaoId, double nota) {
        return Avaliacao.compor(submissaoId, List.of(ResultadoModelo.sucesso(
                submissaoId, "modelo", new RespostaLlm(nota, "justificativa", List.of("evidência")))));
    }

    @Test
    void estudanteInexistenteLancaNaoEncontrado() {
        when(estudanteRepository.findById(10L)).thenReturn(Optional.empty());

        assertThrows(RecursoNaoEncontradoException.class, () -> service.consultar(10L, 3L));
        verifyNoInteractions(turmaRepository, atividadeRepository, submissaoRepository);
    }

    @Test
    void turmaInexistenteLancaNaoEncontrado() {
        when(estudanteRepository.findById(10L)).thenReturn(Optional.of(ana));
        when(turmaRepository.findById(3L)).thenReturn(Optional.empty());

        assertThrows(RecursoNaoEncontradoException.class, () -> service.consultar(10L, 3L));
        verifyNoInteractions(atividadeRepository, submissaoRepository);
    }

    @Test
    void estudanteForaDaTurmaLancaAcessoNegado() {
        Estudante outro = new Estudante("Bia", "M2", "bia@x.com");
        ReflectionTestUtils.setField(outro, "id", 11L);
        when(estudanteRepository.findById(11L)).thenReturn(Optional.of(outro));
        when(turmaRepository.findById(3L)).thenReturn(Optional.of(turma));

        assertThrows(AcessoNegadoException.class, () -> service.consultar(11L, 3L));
        verifyNoInteractions(atividadeRepository, submissaoRepository);
    }

    @Test
    void turmaSemAtividadesRetornaListaVaziaEIndicadoresNulos() {
        when(estudanteRepository.findById(10L)).thenReturn(Optional.of(ana));
        when(turmaRepository.findById(3L)).thenReturn(Optional.of(turma));
        when(atividadeRepository.findByTurmaIdOrderByPrazoSubmissaoAscIdAsc(3L)).thenReturn(List.of());

        DesempenhoEstudanteTurmaResponseDTO r = service.consultar(10L, 3L);

        assertEquals(0, r.quantidadeAtividades());
        assertEquals(0, r.quantidadeAtividadesAvaliadas());
        assertTrue(r.atividades().isEmpty());
        assertNull(r.mediaNotas());
        assertNull(r.maiorNota());
        assertNull(r.menorNota());
        verifyNoInteractions(submissaoRepository, avaliacaoRepository);
    }

    @Test
    void calculaSituacaoPorAtividadeEIndicadoresGerais() {
        Atividade a1 = atividade(1L, "Ativ 1");
        Atividade a2 = atividade(2L, "Ativ 2");
        Atividade a3 = atividade(3L, "Ativ 3");
        Atividade a4 = atividade(4L, "Ativ 4");

        // a1: duas versões concluídas, vale a de maior versão (nota 9)
        Submissao s11 = concluir(submissao(100L, 1L, 1));
        Submissao s12 = concluir(submissao(101L, 1L, 2));
        // a2: uma concluída (nota 7)
        Submissao s21 = concluir(submissao(102L, 2L, 1));
        // a3: só uma submissão ainda na fila, sem nota
        Submissao s31 = submissao(103L, 3L, 1);
        // a4: sem submissões

        when(estudanteRepository.findById(10L)).thenReturn(Optional.of(ana));
        when(turmaRepository.findById(3L)).thenReturn(Optional.of(turma));
        when(atividadeRepository.findByTurmaIdOrderByPrazoSubmissaoAscIdAsc(3L))
                .thenReturn(List.of(a1, a2, a3, a4));
        when(submissaoRepository.findByEstudanteIdAndAtividadeIdInOrderByVersaoAsc(eq(10L), anyCollection()))
                .thenReturn(List.of(s11, s12, s21, s31));
        when(avaliacaoRepository.findBySubmissaoIdIn(anyCollection()))
                .thenReturn(List.of(avaliacao(100L, 6.0), avaliacao(101L, 9.0), avaliacao(102L, 7.0)));

        DesempenhoEstudanteTurmaResponseDTO r = service.consultar(10L, 3L);

        assertEquals("M1", r.matricula());
        assertEquals("T1", r.codigoTurma());
        assertEquals(4, r.quantidadeAtividades());
        assertEquals(2, r.quantidadeAtividadesAvaliadas());
        assertEquals(8.0, r.mediaNotas());
        assertEquals(9.0, r.maiorNota());
        assertEquals(7.0, r.menorNota());

        List<AtividadeDesempenhoEstudanteDTO> itens = r.atividades();
        assertEquals(4, itens.size());

        assertEquals("Ativ 1", itens.get(0).tituloAtividade());
        assertEquals(2, itens.get(0).quantidadeSubmissoes());
        assertEquals(StatusSubmissao.CONCLUIDA, itens.get(0).statusUltimaSubmissao());
        assertEquals(9.0, itens.get(0).nota());

        assertEquals(7.0, itens.get(1).nota());

        assertEquals(1, itens.get(2).quantidadeSubmissoes());
        assertEquals(StatusSubmissao.SUBMETIDA, itens.get(2).statusUltimaSubmissao());
        assertNull(itens.get(2).nota());

        assertEquals(0, itens.get(3).quantidadeSubmissoes());
        assertNull(itens.get(3).statusUltimaSubmissao());
        assertNull(itens.get(3).nota());
    }

    @Test
    void semNenhumaAvaliacaoOsIndicadoresFicamNulos() {
        Atividade a1 = atividade(1L, "Ativ 1");
        Submissao s = submissao(100L, 1L, 1);

        when(estudanteRepository.findById(10L)).thenReturn(Optional.of(ana));
        when(turmaRepository.findById(3L)).thenReturn(Optional.of(turma));
        when(atividadeRepository.findByTurmaIdOrderByPrazoSubmissaoAscIdAsc(3L)).thenReturn(List.of(a1));
        when(submissaoRepository.findByEstudanteIdAndAtividadeIdInOrderByVersaoAsc(eq(10L), anyCollection()))
                .thenReturn(List.of(s));
        when(avaliacaoRepository.findBySubmissaoIdIn(anyCollection())).thenReturn(List.of());

        DesempenhoEstudanteTurmaResponseDTO r = service.consultar(10L, 3L);

        assertEquals(1, r.quantidadeAtividades());
        assertEquals(0, r.quantidadeAtividadesAvaliadas());
        assertNull(r.mediaNotas());
    }
}
