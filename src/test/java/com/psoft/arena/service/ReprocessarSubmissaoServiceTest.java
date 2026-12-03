package com.psoft.arena.service;

import com.psoft.arena.exception.AcessoNegadoException;
import com.psoft.arena.exception.ConflitoException;
import com.psoft.arena.exception.RecursoNaoEncontradoException;
import com.psoft.arena.model.Atividade;
import com.psoft.arena.model.Avaliacao;
import com.psoft.arena.model.StatusSubmissao;
import com.psoft.arena.model.Submissao;
import com.psoft.arena.model.Turma;
import com.psoft.arena.repository.AtividadeRepository;
import com.psoft.arena.repository.AvaliacaoRepository;
import com.psoft.arena.repository.SubmissaoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReprocessarSubmissaoServiceTest {

    private static final Long ATIVIDADE_ID = 20L;
    private static final Long SUBMISSAO_ID = 10L;
    private static final Long ESTUDANTE_ID = 3L;
    private static final String PROFESSOR = "Prof";

    @Mock
    SubmissaoRepository submissaoRepository;

    @Mock
    AtividadeRepository atividadeRepository;

    @Mock
    AcompanhamentoSubmissaoService acompanhamentoService;

    @Mock
    AvaliacaoRepository avaliacaoRepository;

    @Mock
    ApplicationEventPublisher eventPublisher;

    @Mock
    Atividade atividade;

    @Mock
    Turma turma;

    @Mock
    Submissao submissao;

    ReprocessarSubmissaoService service;

    @BeforeEach
    void configurar() {
        service = new ReprocessarSubmissaoService(
                submissaoRepository,
                atividadeRepository,
                acompanhamentoService,
                avaliacaoRepository,
                eventPublisher
        );
    }

    private void professorResponsavel() {
        when(atividadeRepository.findById(ATIVIDADE_ID)).thenReturn(Optional.of(atividade));
        when(atividade.getTurma()).thenReturn(turma);
        when(turma.ehResponsavel(PROFESSOR)).thenReturn(true);
    }

    private void submissaoEncontrada() {
        when(submissaoRepository.buscarParaReprocessamento(SUBMISSAO_ID, ATIVIDADE_ID))
                .thenReturn(Optional.of(submissao));
    }

    @Test
    void deveReprocessarSubmissaoComFalha() {
        professorResponsavel();
        submissaoEncontrada();
        when(submissao.getEstudanteId()).thenReturn(ESTUDANTE_ID);
        when(submissao.getStatus()).thenReturn(StatusSubmissao.FALHA);
        when(avaliacaoRepository.findBySubmissaoId(SUBMISSAO_ID)).thenReturn(Optional.empty());

        service.executar(ATIVIDADE_ID, SUBMISSAO_ID, PROFESSOR);

        verify(acompanhamentoService).alterarStatus(SUBMISSAO_ID, StatusSubmissao.EM_FILA);
        verify(eventPublisher).publishEvent(
                new ReprocessamentoSolicitadoEvent(SUBMISSAO_ID, ESTUDANTE_ID)
        );
    }

    @Test
    void naoDeveReprocessarSubmissaoSemFalha() {
        professorResponsavel();
        submissaoEncontrada();
        when(submissao.getStatus()).thenReturn(StatusSubmissao.EM_FILA);

        assertThrows(
                ConflitoException.class,
                () -> service.executar(ATIVIDADE_ID, SUBMISSAO_ID, PROFESSOR)
        );

        verify(acompanhamentoService, never()).alterarStatus(any(), any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void naoDevePermitirReprocessamentoPorProfessorDeOutraTurma() {
        when(atividadeRepository.findById(ATIVIDADE_ID)).thenReturn(Optional.of(atividade));
        when(atividade.getTurma()).thenReturn(turma);
        when(turma.ehResponsavel("Outro")).thenReturn(false);

        assertThrows(
                AcessoNegadoException.class,
                () -> service.executar(ATIVIDADE_ID, SUBMISSAO_ID, "Outro")
        );

        verifyNoInteractions(submissaoRepository);
        verify(acompanhamentoService, never()).alterarStatus(any(), any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void deveRetornarErroQuandoAtividadeNaoExistir() {
        when(atividadeRepository.findById(ATIVIDADE_ID)).thenReturn(Optional.empty());

        assertThrows(
                RecursoNaoEncontradoException.class,
                () -> service.executar(ATIVIDADE_ID, SUBMISSAO_ID, PROFESSOR)
        );

        verifyNoInteractions(submissaoRepository);
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void deveRetornarErroQuandoSubmissaoNaoExistir() {
        professorResponsavel();
        when(submissaoRepository.buscarParaReprocessamento(SUBMISSAO_ID, ATIVIDADE_ID))
                .thenReturn(Optional.empty());

        assertThrows(
                RecursoNaoEncontradoException.class,
                () -> service.executar(ATIVIDADE_ID, SUBMISSAO_ID, PROFESSOR)
        );

        verify(acompanhamentoService, never()).alterarStatus(any(), any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void naoDeveReprocessarSubmissaoComAvaliacaoFinal() {
        professorResponsavel();
        submissaoEncontrada();
        when(submissao.getStatus()).thenReturn(StatusSubmissao.FALHA);
        when(avaliacaoRepository.findBySubmissaoId(SUBMISSAO_ID))
                .thenReturn(Optional.of(mock(Avaliacao.class)));

        assertThrows(
                ConflitoException.class,
                () -> service.executar(ATIVIDADE_ID, SUBMISSAO_ID, PROFESSOR)
        );

        verify(acompanhamentoService, never()).alterarStatus(any(), any());
        verify(eventPublisher, never()).publishEvent(any());
    }
}
