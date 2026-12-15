package com.psoft.arena.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record FeedbackRequestDTO(
        @NotBlank(message = "O comentário não pode ser vazio.")
        @Size(max = 2000, message = "O comentário deve ter no máximo 2000 caracteres.")
        String comentario,
        @NotNull(message = "Informe se concorda ou não com o resultado.")
        Boolean concorda) {
}
