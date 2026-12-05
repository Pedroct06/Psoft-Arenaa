package com.psoft.arena.dto;

import java.util.List;

// Desempenho de um estudante em uma turma, ao longo das atividades (US16).
// mediaNotas, maiorNota e menorNota ficam nulos quando nenhuma atividade foi avaliada.
public record DesempenhoEstudanteTurmaResponseDTO(
        Long estudanteId,
        String nomeEstudante,
        String matricula,
        Long turmaId,
        String codigoTurma,
        String nomeTurma,
        int quantidadeAtividades,
        int quantidadeAtividadesAvaliadas,
        Double mediaNotas,
        Double maiorNota,
        Double menorNota,
        List<AtividadeDesempenhoEstudanteDTO> atividades) {
}
