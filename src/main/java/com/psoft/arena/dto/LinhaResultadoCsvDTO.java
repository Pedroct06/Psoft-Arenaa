package com.psoft.arena.dto;

import java.time.LocalDateTime;

public record LinhaResultadoCsvDTO(
        String estudante,
        String matricula,
        String atividade,
        int quantidadeSubmissoes,
        LocalDateTime ultimaSubmissao,
        String status,
        Double nota) {
}