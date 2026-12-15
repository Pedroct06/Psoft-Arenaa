package com.psoft.arena.controller;

import com.psoft.arena.dto.ModeloLlmRequestDTO;
import com.psoft.arena.dto.ModeloLlmResponseDTO;
import com.psoft.arena.service.ModeloLlmService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.util.List;

@Tag(name = "Modelos LLM")
@RestController
@RequestMapping("/modelos-llm")
public class ModeloLlmController {

    private final ModeloLlmService service;

    public ModeloLlmController(ModeloLlmService service) {
        this.service = service;
    }

    @Operation(summary = "Cadastrar modelo LLM", responses = {
            @ApiResponse(responseCode = "201", description = "Modelo cadastrado.", useReturnTypeSchema = true),
            @ApiResponse(responseCode = "400", description = "Dados inválidos.", content = @Content)})
    @PostMapping
    public ResponseEntity<ModeloLlmResponseDTO> cadastrar(@Valid @RequestBody ModeloLlmRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new ModeloLlmResponseDTO(service.cadastrar(dto)));
    }

    @Operation(summary = "Listar modelos LLM", responses = {
            @ApiResponse(responseCode = "200", description = "Modelos retornados.", useReturnTypeSchema = true)})
    @GetMapping
    public ResponseEntity<List<ModeloLlmResponseDTO>> listar() {
        return ResponseEntity.ok(service.listar().stream().map(ModeloLlmResponseDTO::new).toList());
    }

    @Operation(summary = "Consultar modelo LLM por ID", responses = {
            @ApiResponse(responseCode = "200", description = "Modelo encontrado.", useReturnTypeSchema = true),
            @ApiResponse(responseCode = "404", description = "Modelo não encontrado.", content = @Content)})
    @GetMapping("/{id}")
    public ResponseEntity<ModeloLlmResponseDTO> buscar(@PathVariable Long id) {
        return ResponseEntity.ok(new ModeloLlmResponseDTO(service.buscarPorId(id)));
    }

    @Operation(summary = "Editar modelo LLM", responses = {
            @ApiResponse(responseCode = "200", description = "Modelo atualizado.", useReturnTypeSchema = true),
            @ApiResponse(responseCode = "400", description = "Dados inválidos.", content = @Content),
            @ApiResponse(responseCode = "404", description = "Modelo não encontrado.", content = @Content)})
    @PutMapping("/{id}")
    public ResponseEntity<ModeloLlmResponseDTO> editar(
            @PathVariable Long id,
            @Valid @RequestBody ModeloLlmRequestDTO dto) {
        return ResponseEntity.ok(new ModeloLlmResponseDTO(service.editar(id, dto)));
    }

    @Operation(summary = "Remover modelo LLM", responses = {
            @ApiResponse(responseCode = "204", description = "Modelo removido."),
            @ApiResponse(responseCode = "404", description = "Modelo não encontrado.", content = @Content)})
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> remover(@PathVariable Long id) {
        service.remover(id);
        return ResponseEntity.noContent().build();
    }
}
