package com.psoft.arena.dto;

import com.psoft.arena.model.StatusSubmissao;

import java.util.List;

public class ResultadoAvaliacaoResponseDTO {

    private final Long submissaoId;
    private final double nota;
    private final String justificativa;
    private final List<String> evidencias;
    private final StatusSubmissao situacao;

    public ResultadoAvaliacaoResponseDTO(
            Long submissaoId,
            double nota,
            String justificativa,
            List<String> evidencias,
            StatusSubmissao situacao) {
        this.submissaoId = submissaoId;
        this.nota = nota;
        this.justificativa = justificativa;
        this.evidencias = evidencias;
        this.situacao = situacao;
    }

    public Long getSubmissaoId() {
        return submissaoId;
    }

    public double getNota() {
        return nota;
    }

    public String getJustificativa() {
        return justificativa;
    }

    public List<String> getEvidencias() {
        return evidencias;
    }

    public StatusSubmissao getSituacao() {
        return situacao;
    }
}
