package com.psoft.arena.dto;

import com.psoft.arena.model.Notificacao;

import java.time.LocalDateTime;

public class NotificacaoResponseDTO {

    private final Long id;
    private final Long submissaoId;
    private final String mensagem;
    private final LocalDateTime dataHora;
    private final boolean lida;

    public NotificacaoResponseDTO(Notificacao notificacao) {
        this.id = notificacao.getId();
        this.submissaoId = notificacao.getSubmissaoId();
        this.mensagem = notificacao.getMensagem();
        this.dataHora = notificacao.getDataHora();
        this.lida = notificacao.isLida();
    }

    public Long getId() {
        return id;
    }

    public Long getSubmissaoId() {
        return submissaoId;
    }

    public String getMensagem() {
        return mensagem;
    }

    public LocalDateTime getDataHora() {
        return dataHora;
    }

    public boolean isLida() {
        return lida;
    }
}
