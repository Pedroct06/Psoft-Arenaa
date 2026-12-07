package com.psoft.arena.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

// Feedback do estudante sobre a avaliação de uma submissão sua (US19).
// Não tem edição nem remoção: cada envio fica guardado, e isso forma o histórico.
@Entity
@Table(name = "feedbacks")
public class Feedback {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "avaliacao_id", nullable = false)
    private Long avaliacaoId;

    @Column(name = "submissao_id", nullable = false)
    private Long submissaoId;

    @Column(name = "atividade_id", nullable = false)
    private Long atividadeId;

    @Column(name = "estudante_id", nullable = false)
    private Long estudanteId;

    @Column(nullable = false, length = 2000)
    private String comentario;

    @Column(nullable = false)
    private boolean concorda;

    @Column(name = "data_hora", nullable = false)
    private LocalDateTime dataHora;

    protected Feedback() {
    }

    public Feedback(Long avaliacaoId, Long submissaoId, Long atividadeId, Long estudanteId,
                    String comentario, boolean concorda) {
        this.avaliacaoId = avaliacaoId;
        this.submissaoId = submissaoId;
        this.atividadeId = atividadeId;
        this.estudanteId = estudanteId;
        this.comentario = comentario;
        this.concorda = concorda;
        this.dataHora = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public Long getAvaliacaoId() { return avaliacaoId; }
    public Long getSubmissaoId() { return submissaoId; }
    public Long getAtividadeId() { return atividadeId; }
    public Long getEstudanteId() { return estudanteId; }
    public String getComentario() { return comentario; }
    public boolean isConcorda() { return concorda; }
    public LocalDateTime getDataHora() { return dataHora; }
}
