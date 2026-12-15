package com.psoft.arena.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;

public record AtividadeRequestDTO(
        @NotBlank @Size(max = 255) String titulo,
        @NotBlank @Size(max = 4000) String descricao,
        @NotNull OffsetDateTime prazoSubmissao,
        @NotBlank String codigoTurma,
        @NotNull @Positive Long problemaId,
        @NotNull @Positive Long estrategiaId,
        @NotNull @Positive Long modeloPadraoId) {
}
