package com.psoft.arena.controller;

import com.psoft.arena.dto.DesempenhoEstudanteTurmaResponseDTO;
import com.psoft.arena.service.DesempenhoEstudanteTurmaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Desempenho do estudante na turma", description = "Desempenho do próprio estudante ao longo das atividades de uma turma (US16)")
@RestController
@RequestMapping("/api/estudantes/{estudanteId}/turmas/{turmaId}/desempenho")
public class DesempenhoEstudanteTurmaController {

    private final DesempenhoEstudanteTurmaService service;

    public DesempenhoEstudanteTurmaController(DesempenhoEstudanteTurmaService service) {
        this.service = service;
    }

    @Operation(summary = "Consultar o desempenho do estudante na turma",
            description = "Lista as atividades da turma com a situação do estudante em cada uma "
                    + "(quantidade de submissões, situação da última submissão e nota, quando disponível) "
                    + "e os indicadores gerais: média, maior e menor nota e quantidade de atividades avaliadas.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Desempenho retornado.",
                            useReturnTypeSchema = true),
                    @ApiResponse(responseCode = "400", description = "Identificador inválido.", content = @Content),
                    @ApiResponse(responseCode = "403", description = "O estudante não participa da turma.",
                            content = @Content),
                    @ApiResponse(responseCode = "404", description = "Estudante ou turma não encontrados.",
                            content = @Content)})
    @GetMapping
    public ResponseEntity<DesempenhoEstudanteTurmaResponseDTO> consultar(
            @PathVariable Long estudanteId,
            @PathVariable Long turmaId) {
        return ResponseEntity.ok(service.consultar(estudanteId, turmaId));
    }
}
