package com.psoft.arena.controller;

import com.psoft.arena.dto.SubmissaoAtividadeDetalheResponseDTO;
import com.psoft.arena.dto.SubmissaoAtividadeResponseDTO;
import com.psoft.arena.model.StatusSubmissao;
import com.psoft.arena.service.SubmissoesAtividadeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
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

@Tag(name = "Submissões da atividade", description = "Consulta do professor às submissões de uma atividade (US14)")
@RestController
@RequestMapping("/api/atividades/{atividadeId}/submissoes")
public class SubmissaoAtividadeController {

    private final SubmissoesAtividadeService service;

    public SubmissaoAtividadeController(SubmissoesAtividadeService service) {
        this.service = service;
    }

    @Operation(summary = "Listar as submissões de uma atividade", responses = {
            @ApiResponse(responseCode = "200", description = "Submissões retornadas, da mais recente para a mais antiga.",
                    useReturnTypeSchema = true),
            @ApiResponse(responseCode = "400", description = "Professor não informado ou status inválido.", content = @Content),
            @ApiResponse(responseCode = "403", description = "O professor não é responsável pela turma da atividade.",
                    content = @Content),
            @ApiResponse(responseCode = "404", description = "Atividade não encontrada.", content = @Content)})
    @GetMapping
    public ResponseEntity<List<SubmissaoAtividadeResponseDTO>> listar(
            @PathVariable Long atividadeId,
            @Parameter(description = "Nome do professor responsável pela turma") @RequestParam String professor,
            @Parameter(description = "Filtra pelo status da submissão") @RequestParam(required = false) StatusSubmissao status) {
        return ResponseEntity.ok(service.listar(atividadeId, professor, status));
    }

    @Operation(summary = "Consultar os detalhes de uma submissão da atividade", responses = {
            @ApiResponse(responseCode = "200", description = "Detalhes retornados, com o resultado quando disponível.",
                    useReturnTypeSchema = true),
            @ApiResponse(responseCode = "400", description = "Professor não informado ou identificador inválido.",
                    content = @Content),
            @ApiResponse(responseCode = "403", description = "O professor não é responsável pela turma da atividade.",
                    content = @Content),
            @ApiResponse(responseCode = "404", description = "Atividade ou submissão não encontrada.", content = @Content)})
    @GetMapping("/{submissaoId}")
    public ResponseEntity<SubmissaoAtividadeDetalheResponseDTO> detalhar(
            @PathVariable Long atividadeId,
            @PathVariable Long submissaoId,
            @Parameter(description = "Nome do professor responsável pela turma") @RequestParam String professor) {
        return ResponseEntity.ok(service.detalhar(atividadeId, professor, submissaoId));
    }
}
