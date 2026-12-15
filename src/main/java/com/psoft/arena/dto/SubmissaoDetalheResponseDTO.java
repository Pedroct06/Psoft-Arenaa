package com.psoft.arena.dto;

// Detalhes de uma submissão (US13). Reaproveita os DTOs das US9 e US11 em vez de repetir campos:
// "acompanhamento" traz o estado atual e o histórico de mudanças de estado; "resultado" só
// aparece quando a avaliação já foi concluída (senão fica nulo).
public record SubmissaoDetalheResponseDTO(
        SubmissaoResumoResponseDTO resumo,
        String codigoFonte,
        AcompanhamentoSubmissaoResponseDTO acompanhamento,
        ResultadoAvaliacaoResponseDTO resultado) {
}
