package com.psoft.arena.feedback;

import com.psoft.arena.dto.FeedbackRequestDTO;
import com.psoft.arena.dto.FeedbackResponseDTO;
import com.psoft.arena.exception.AcessoNegadoException;
import com.psoft.arena.exception.ConflitoException;
import com.psoft.arena.exception.RecursoNaoEncontradoException;
import com.psoft.arena.model.*;
import com.psoft.arena.repository.AtividadeRepository;
import com.psoft.arena.repository.AvaliacaoRepository;
import com.psoft.arena.repository.EstudanteRepository;
import com.psoft.arena.repository.FeedbackRepository;
import com.psoft.arena.repository.SubmissaoRepository;
import com.psoft.arena.repository.TurmaRepository;
import com.psoft.arena.service.FeedbackService;
import com.psoft.arena.service.llm.RespostaLlm;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FeedbackServiceTest {

    static final Long ATIVIDADE = 20L;
    static final Long TURMA = 30L;
    static final Long ANA = 1L;

    @Mock FeedbackRepository feedbackRepository;
    @Mock SubmissaoRepository submissaoRepository;
    @Mock AvaliacaoRepository avaliacaoRepository;
    @Mock EstudanteRepository estudanteRepository;
    @Mock TurmaRepository turmaRepository;
    @Mock AtividadeRepository atividadeRepository;
    @InjectMocks FeedbackService service;

    Estudante ana;
    Turma turma;
    Atividade atividade;
    Submissao concluida;
    Submissao pendente;

    @BeforeEach
    void preparar() {
        ana = new Estudante("Ana", "123", "ana@x.com");
        ReflectionTestUtils.setField(ana, "id", ANA);

        turma = new Turma("Psoft", "T1", "2026.2", "Fabio");
        atividade = new Atividade("Ativ", "Resolva", OffsetDateTime.now().plusDays(1), turma,
                new Problema("Prob", "Desc", "RF", "RP"),
                new Estrategia("Estr", TipoEstrategia.CODE_SMELLS, "D", "prompt"),
                new ConfiguracaoLlm("m", "https://a.com", "cifrada"));
        ReflectionTestUtils.setField(atividade, "id", ATIVIDADE);

        concluida = new Submissao(ANA, ATIVIDADE, 1, "class A {}");
        ReflectionTestUtils.setField(concluida, "id", 100L);
        concluida.alterarStatus(StatusSubmissao.EM_FILA);
        concluida.alterarStatus(StatusSubmissao.PROCESSANDO);
        concluida.alterarStatus(StatusSubmissao.CONCLUIDA);

        pendente = new Submissao(ANA, ATIVIDADE, 2, "class B {}");
        ReflectionTestUtils.setField(pendente, "id", 101L);

        lenient().when(estudanteRepository.findById(ANA)).thenReturn(Optional.of(ana));
        lenient().when(feedbackRepository.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    private Avaliacao avaliacao(Long submissaoId) {
        Avaliacao avaliacao = Avaliacao.compor(submissaoId, List.of(ResultadoModelo.sucesso(
                submissaoId, "m", new RespostaLlm(8.0, "Justificativa", List.of("Evidência")))));
        ReflectionTestUtils.setField(avaliacao, "id", 500L);
        return avaliacao;
    }

    @Test
    void enviaFeedbackLigadoAAvaliacao() {
        when(submissaoRepository.findByIdAndEstudanteIdAndAtividadeId(100L, ANA, ATIVIDADE))
                .thenReturn(Optional.of(concluida));
        when(avaliacaoRepository.findBySubmissaoId(100L)).thenReturn(Optional.of(avaliacao(100L)));

        FeedbackResponseDTO resposta = service.enviar(ATIVIDADE, 100L, ANA,
                new FeedbackRequestDTO("  Não concordo com a nota.  ", false));

        ArgumentCaptor<Feedback> salvo = ArgumentCaptor.forClass(Feedback.class);
        verify(feedbackRepository).save(salvo.capture());
        assertEquals(500L, salvo.getValue().getAvaliacaoId());
        assertEquals(100L, salvo.getValue().getSubmissaoId());
        assertEquals(ATIVIDADE, salvo.getValue().getAtividadeId());
        assertEquals(ANA, salvo.getValue().getEstudanteId());

        assertEquals("Não concordo com a nota.", resposta.comentario());
        assertFalse(resposta.concorda());
        assertEquals("Ana", resposta.nomeEstudante());
        assertEquals("123", resposta.matricula());
        assertNotNull(resposta.dataHora());
    }

    @Test
    void naoAceitaFeedbackAntesDaAvaliacaoSerConcluida() {
        when(submissaoRepository.findByIdAndEstudanteIdAndAtividadeId(101L, ANA, ATIVIDADE))
                .thenReturn(Optional.of(pendente));

        assertThrows(ConflitoException.class, () -> service.enviar(ATIVIDADE, 101L, ANA,
                new FeedbackRequestDTO("Comentário", true)));
        verify(feedbackRepository, never()).save(any());
    }

    @Test
    void estudanteNaoEnviaFeedbackParaSubmissaoDeOutro() {
        when(submissaoRepository.findByIdAndEstudanteIdAndAtividadeId(100L, 2L, ATIVIDADE))
                .thenReturn(Optional.empty());

        assertThrows(RecursoNaoEncontradoException.class, () -> service.enviar(ATIVIDADE, 100L, 2L,
                new FeedbackRequestDTO("Comentário", true)));
        verify(feedbackRepository, never()).save(any());
    }

    @Test
    void estudanteListaOsFeedbacksQueEnviou() {
        Feedback recente = new Feedback(500L, 100L, ATIVIDADE, ANA, "Mudei de ideia.", true);
        Feedback antigo = new Feedback(500L, 100L, ATIVIDADE, ANA, "Não concordo.", false);
        when(submissaoRepository.findByIdAndEstudanteIdAndAtividadeId(100L, ANA, ATIVIDADE))
                .thenReturn(Optional.of(concluida));
        when(feedbackRepository.findBySubmissaoIdOrderByDataHoraDescIdDesc(100L))
                .thenReturn(List.of(recente, antigo));

        List<FeedbackResponseDTO> lista = service.listarDaSubmissao(ATIVIDADE, 100L, ANA);

        assertEquals(2, lista.size());
        assertEquals("Mudei de ideia.", lista.get(0).comentario());
        assertEquals("Não concordo.", lista.get(1).comentario());
    }

    @Test
    void estudanteNaoListaFeedbacksDeSubmissaoDeOutro() {
        when(submissaoRepository.findByIdAndEstudanteIdAndAtividadeId(100L, 2L, ATIVIDADE))
                .thenReturn(Optional.empty());

        assertThrows(RecursoNaoEncontradoException.class, () -> service.listarDaSubmissao(ATIVIDADE, 100L, 2L));
        verifyNoInteractions(feedbackRepository);
    }

    @Test
    void professorListaOsFeedbacksDaTurma() {
        when(turmaRepository.findById(TURMA)).thenReturn(Optional.of(turma));
        when(atividadeRepository.findByTurmaIdOrderByPrazoSubmissaoAscIdAsc(TURMA)).thenReturn(List.of(atividade));
        when(feedbackRepository.findByAtividadeIdInOrderByDataHoraDescIdDesc(List.of(ATIVIDADE)))
                .thenReturn(List.of(new Feedback(500L, 100L, ATIVIDADE, ANA, "Concordo.", true)));
        when(estudanteRepository.findAllById(List.of(ANA))).thenReturn(List.of(ana));

        List<FeedbackResponseDTO> lista = service.listarDaTurma(TURMA, "Fabio", null);

        assertEquals(1, lista.size());
        assertEquals("Ana", lista.get(0).nomeEstudante());
        assertEquals(ATIVIDADE, lista.get(0).atividadeId());
        assertTrue(lista.get(0).concorda());
    }

    @Test
    void filtroPorAtividadeDeOutraTurmaLancaErro() {
        when(turmaRepository.findById(TURMA)).thenReturn(Optional.of(turma));
        when(atividadeRepository.findByTurmaIdOrderByPrazoSubmissaoAscIdAsc(TURMA)).thenReturn(List.of(atividade));

        assertThrows(RecursoNaoEncontradoException.class, () -> service.listarDaTurma(TURMA, "Fabio", 999L));
        verifyNoInteractions(feedbackRepository);
    }

    @Test
    void turmaSemAtividadesRetornaListaVazia() {
        when(turmaRepository.findById(TURMA)).thenReturn(Optional.of(turma));
        when(atividadeRepository.findByTurmaIdOrderByPrazoSubmissaoAscIdAsc(TURMA)).thenReturn(List.of());

        assertTrue(service.listarDaTurma(TURMA, "Fabio", null).isEmpty());
        verifyNoInteractions(feedbackRepository);
    }

    @Test
    void professorDeOutraTurmaNaoConsulta() {
        when(turmaRepository.findById(TURMA)).thenReturn(Optional.of(turma));

        assertThrows(AcessoNegadoException.class, () -> service.listarDaTurma(TURMA, "Giovanni", null));
        verifyNoInteractions(feedbackRepository, atividadeRepository);
    }

    @Test
    void turmaInexistenteLancaErro() {
        when(turmaRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(RecursoNaoEncontradoException.class, () -> service.listarDaTurma(99L, "Fabio", null));
    }
}
