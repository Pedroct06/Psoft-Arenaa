package com.psoft.arena.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ReprocessamentoSolicitadoListenerTest {

    @Mock NotificacaoService notificacaoService;
    @Mock ProcessarSubmissaoService processarService;
    @Mock ThreadPoolTaskExecutor executor;

    @Test
    void enfileiraMesmoQuandoANotificacaoFalha() {
        doThrow(new RuntimeException("banco indisponível"))
                .when(notificacaoService).registrar(anyLong(), anyLong(), anyString());
        ReprocessamentoSolicitadoListener listener =
                new ReprocessamentoSolicitadoListener(notificacaoService, processarService, executor);

        listener.aoSolicitarReprocessamento(new ReprocessamentoSolicitadoEvent(10L, 3L));

        ArgumentCaptor<Runnable> tarefa = ArgumentCaptor.forClass(Runnable.class);
        verify(executor).execute(tarefa.capture());
        tarefa.getValue().run();
        verify(processarService).processarReprocessamento(10L);
    }
}
