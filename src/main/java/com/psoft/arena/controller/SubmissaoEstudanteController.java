package com.psoft.arena.controller;

import com.psoft.arena.dto.SubmissaoDetalheResponseDTO;
import com.psoft.arena.dto.SubmissaoResumoResponseDTO;
import com.psoft.arena.service.SubmissoesEstudanteService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Histórico de submissões", description = "Submissões do próprio estudante (US13)")
@RestController
@RequestMapping("/api/estudantes/{estudanteId}/submissoes")
public class SubmissaoEstudanteController {

    private final SubmissoesEstudanteService service;

    public SubmissaoEstudanteController(SubmissoesEstudanteService service) {
        this.service = service;
    }

    @Operation(summary = "Listar o histórico de submissões do estudante", responses = {
            @ApiResponse(responseCode = "200", description = "Histórico retornado, da mais recente para a mais antiga.",
                    useReturnTypeSchema = true),
            @ApiResponse(responseCode = "400", description = "Identificador inválido.", content = @Content),
            @ApiResponse(responseCode = "404", description = "Estudante não encontrado.", content = @Content)})
    @GetMapping
    public ResponseEntity<List<SubmissaoResumoResponseDTO>> listar(
            @PathVariable Long estudanteId,
            @RequestParam(required = false) Long atividadeId) {
        return ResponseEntity.ok(service.listar(estudanteId, atividadeId));
    }

    @Operation(summary = "Consultar os detalhes de uma submissão do estudante", responses = {
            @ApiResponse(responseCode = "200", description = "Detalhes retornados.", useReturnTypeSchema = true),
            @ApiResponse(responseCode = "400", description = "Identificador inválido.", content = @Content),
            @ApiResponse(responseCode = "404",
                    description = "Estudante ou submissão não encontrados (inclui submissão de outro estudante).",
                    content = @Content)})
    @GetMapping("/{submissaoId}")
    public ResponseEntity<SubmissaoDetalheResponseDTO> detalhar(
            @PathVariable Long estudanteId,
            @PathVariable Long submissaoId) {
        return ResponseEntity.ok(service.detalhar(estudanteId, submissaoId));
    }
}
