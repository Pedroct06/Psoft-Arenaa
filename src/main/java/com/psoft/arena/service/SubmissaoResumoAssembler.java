package com.psoft.arena.service;

import com.psoft.arena.dto.SubmissaoResumoResponseDTO;
import com.psoft.arena.model.Atividade;
import com.psoft.arena.model.Avaliacao;
import com.psoft.arena.model.Submissao;
import org.springframework.stereotype.Component;


@Component
public class SubmissaoResumoAssembler {

    // Submissao guarda só o id da atividade (sem chave estrangeira), então a atividade pode vir nula.
    // A avaliação pode ser nula: a submissão ainda não foi avaliada.
    public SubmissaoResumoResponseDTO montar(Submissao submissao, Atividade atividade, Avaliacao avaliacao) {
        Double nota = submissao.resultadoDisponivel() && avaliacao != null
                ? avaliacao.getNota()
                : null;
        return new SubmissaoResumoResponseDTO(
                submissao.getId(),
                submissao.getAtividadeId(),
                atividade == null ? null : atividade.getTitulo(),
                atividade == null ? null : atividade.getTurma().getCodigo(),
                atividade == null ? null : atividade.getTurma().getNome(),
                submissao.getVersao(),
                submissao.getDataHoraSubmissao(),
                submissao.getStatus(),
                nota);
    }
}
