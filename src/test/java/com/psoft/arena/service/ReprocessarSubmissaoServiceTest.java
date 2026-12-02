package com.psoft.arena.service;

import com.psoft.arena.exception.AcessoNegadoException;
import com.psoft.arena.exception.ConflitoException;
import com.psoft.arena.exception.RecursoNaoEncontradoException;
import com.psoft.arena.model.StatusSubmissao;
import com.psoft.arena.model.Submissao;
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

    @Mock
    SubmissaoRepository submissaoRepository;

    @Mock
    AcompanhamentoSubmissaoService acompanhamentoService;

    @Mock
    AvaliacaoRepository avaliacaoRepository;

    @Mock
    ApplicationEventPublisher eventPublisher;

    @Mock
    Submissao submissao;

    ReprocessarSubmissaoService service;

    @BeforeEach
    void configurar() {
        service = new ReprocessarSubmissaoService(
                submissaoRepository,
                acompanhamentoService,
                avaliacaoRepository,
                eventPublisher
        );
    }

    @Test
    void deveReprocessarSubmissaoComFalha() {
        when(submissaoRepository.buscarParaReprocessamento(10L, 20L))
                .thenReturn(Optional.of(submissao));
        when(submissao.getEstudanteId()).thenReturn(3L);
        when(submissao.getStatus()).thenReturn(StatusSubmissao.FALHA);
        when(avaliacaoRepository.findBySubmissaoId(10L))
                .thenReturn(Optional.empty());

        service.executar(20L, 10L, 3L);

        verify(acompanhamentoService).alterarStatus(10L, StatusSubmissao.EM_FILA);
        verify(eventPublisher).publishEvent(
                new ReprocessamentoSolicitadoEvent(10L, 3L)
        );
    }

    @Test
    void naoDeveReprocessarSubmissaoSemFalha() {
        when(submissaoRepository.buscarParaReprocessamento(10L, 20L))
                .thenReturn(Optional.of(submissao));
        when(submissao.getEstudanteId()).thenReturn(3L);
        when(submissao.getStatus()).thenReturn(StatusSubmissao.EM_FILA);

        assertThrows(
                ConflitoException.class,
                () -> service.executar(20L, 10L, 3L)
        );

        verify(acompanhamentoService, never()).alterarStatus(any(), any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void naoDevePermitirReprocessamentoPorOutroEstudante() {
        when(submissaoRepository.buscarParaReprocessamento(10L, 20L))
                .thenReturn(Optional.of(submissao));
        when(submissao.getEstudanteId()).thenReturn(4L);

        assertThrows(
                AcessoNegadoException.class,
                () -> service.executar(20L, 10L, 3L)
        );

        verify(acompanhamentoService, never()).alterarStatus(any(), any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void deveRetornarErroQuandoSubmissaoNaoExistir() {
        when(submissaoRepository.buscarParaReprocessamento(10L, 20L))
                .thenReturn(Optional.empty());

        assertThrows(
                RecursoNaoEncontradoException.class,
                () -> service.executar(20L, 10L, 3L)
        );

        verify(acompanhamentoService, never()).alterarStatus(any(), any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void naoDeveReprocessarSubmissaoComAvaliacaoFinal() {
        when(submissaoRepository.buscarParaReprocessamento(10L, 20L))
                .thenReturn(Optional.of(submissao));
        when(submissao.getEstudanteId()).thenReturn(3L);
        when(submissao.getStatus()).thenReturn(StatusSubmissao.FALHA);
        when(avaliacaoRepository.findBySubmissaoId(10L))
                .thenReturn(Optional.of(mock(com.psoft.arena.model.Avaliacao.class)));

        assertThrows(
                ConflitoException.class,
                () -> service.executar(20L, 10L, 3L)
        );

        verify(acompanhamentoService, never()).alterarStatus(any(), any());
        verify(eventPublisher, never()).publishEvent(any());
    }
}
