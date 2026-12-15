package com.psoft.arena.controller;

import com.psoft.arena.dto.FeedbackRequestDTO;
import com.psoft.arena.dto.FeedbackResponseDTO;
import com.psoft.arena.service.FeedbackService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Feedbacks", description = "Feedback do estudante sobre a avaliação da submissão (US19)")
@RestController
@RequestMapping("/api")
public class FeedbackController {

    private final FeedbackService service;

    public FeedbackController(FeedbackService service) {
        this.service = service;
    }

    @Operation(summary = "Enviar feedback sobre a avaliação de uma submissão", responses = {
            @ApiResponse(responseCode = "201", description = "Feedback registrado.", useReturnTypeSchema = true),
            @ApiResponse(responseCode = "400", description = "Comentário vazio, concordância não informada ou identificador inválido.",
                    content = @Content),
            @ApiResponse(responseCode = "404", description = "Submissão não encontrada para o estudante e a atividade.",
                    content = @Content),
            @ApiResponse(responseCode = "409", description = "A avaliação da submissão ainda não foi concluída.",
                    content = @Content)})
    @PostMapping("/atividades/{atividadeId}/submissoes/{submissaoId}/feedbacks")
    public ResponseEntity<FeedbackResponseDTO> enviar(
            @PathVariable Long atividadeId,
            @PathVariable Long submissaoId,
            @RequestParam Long estudanteId,
            @Valid @RequestBody FeedbackRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.enviar(atividadeId, submissaoId, estudanteId, dto));
    }

    @Operation(summary = "Listar os feedbacks que o estudante enviou para uma submissão", responses = {
            @ApiResponse(responseCode = "200", description = "Feedbacks retornados, do mais recente para o mais antigo.",
                    useReturnTypeSchema = true),
            @ApiResponse(responseCode = "400", description = "Identificador inválido ou ausente.", content = @Content),
            @ApiResponse(responseCode = "404", description = "Submissão não encontrada para o estudante e a atividade.",
                    content = @Content)})
    @GetMapping("/atividades/{atividadeId}/submissoes/{submissaoId}/feedbacks")
    public List<FeedbackResponseDTO> listarDaSubmissao(
            @PathVariable Long atividadeId,
            @PathVariable Long submissaoId,
            @RequestParam Long estudanteId) {
        return service.listarDaSubmissao(atividadeId, submissaoId, estudanteId);
    }

    @Operation(summary = "Listar os feedbacks dos estudantes de uma turma", responses = {
            @ApiResponse(responseCode = "200", description = "Feedbacks retornados, do mais recente para o mais antigo.",
                    useReturnTypeSchema = true),
            @ApiResponse(responseCode = "400", description = "Professor não informado ou identificador inválido.",
                    content = @Content),
            @ApiResponse(responseCode = "403", description = "O professor não é responsável pela turma.", content = @Content),
            @ApiResponse(responseCode = "404", description = "Turma não encontrada ou atividade que não é da turma.",
                    content = @Content)})
    @GetMapping("/turmas/{turmaId}/feedbacks")
    public List<FeedbackResponseDTO> listarDaTurma(
            @PathVariable Long turmaId,
            @Parameter(description = "Nome do professor responsável pela turma") @RequestParam String professor,
            @Parameter(description = "Filtra por uma atividade da turma") @RequestParam(required = false) Long atividadeId) {
        return service.listarDaTurma(turmaId, professor, atividadeId);
    }
}
