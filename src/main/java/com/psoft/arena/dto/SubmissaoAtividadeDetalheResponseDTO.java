package com.psoft.arena.dto;

// Detalhes de uma submissão para o professor (US14). O resultado fica nulo se a avaliação não terminou.
public record SubmissaoAtividadeDetalheResponseDTO(
        SubmissaoAtividadeResponseDTO resumo,
        String codigoFonte,
        AcompanhamentoSubmissaoResponseDTO acompanhamento,
        ResultadoAvaliacaoResponseDTO resultado) {
}
