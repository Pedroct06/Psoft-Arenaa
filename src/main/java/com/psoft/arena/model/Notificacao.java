package com.psoft.arena.model;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(name = "notificacoes")
public class Notificacao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long estudanteId;

    private Long submissaoId;

    private String mensagem;

    private LocalDateTime dataHora;

    private boolean lida;

    protected Notificacao() {
    }

    public Notificacao(
            Long estudanteId,
            Long submissaoId,
            String mensagem
    ) {
        this.estudanteId = estudanteId;
        this.submissaoId = submissaoId;
        this.mensagem = mensagem;
        this.dataHora = LocalDateTime.now();
        this.lida = false;
    }

    public Long getId() {
        return id;
    }

    public Long getEstudanteId() {
        return estudanteId;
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

    public void marcarComoLida() {
        this.lida = true;
    }
}
