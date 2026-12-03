package com.psoft.arena.controller;

import com.psoft.arena.dto.SubmissaoResponseDTO;
import com.psoft.arena.dto.AcompanhamentoSubmissaoResponseDTO;
import com.psoft.arena.dto.ResultadoAvaliacaoResponseDTO;
import com.psoft.arena.service.SubmeterSolucaoService;
import com.psoft.arena.service.AcompanhamentoSubmissaoService;
import com.psoft.arena.service.ReprocessarSubmissaoService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Submissões", description = "Submissão de soluções para atividades")
@RestController
@RequestMapping("/api/atividades/{atividadeId}/submissoes")
public class SubmissaoController {

    private final SubmeterSolucaoService submeterSolucaoService;
    private final AcompanhamentoSubmissaoService acompanhamentoService;
    private final ReprocessarSubmissaoService reprocessarSubmissaoService;

    public SubmissaoController(
            SubmeterSolucaoService submeterSolucaoService,
            AcompanhamentoSubmissaoService acompanhamentoService,
            ReprocessarSubmissaoService reprocessarSubmissaoService) {
        this.submeterSolucaoService = submeterSolucaoService;
        this.acompanhamentoService = acompanhamentoService;
        this.reprocessarSubmissaoService = reprocessarSubmissaoService;
    }

    @Operation(summary = "Submeter solução para atividade", responses = {
            @ApiResponse(responseCode = "201", description = "Submissão realizada com sucesso.", useReturnTypeSchema = true),
            @ApiResponse(responseCode = "400", description = "Dados inválidos.", content = @Content),
            @ApiResponse(responseCode = "403", description = "Estudante não autorizado a submeter para esta atividade.", content = @Content),
            @ApiResponse(responseCode = "404", description = "Atividade não encontrada."),
            @ApiResponse(responseCode = "409", description = "A atividade está encerrada e não aceita novas submissões.")
    })
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<SubmissaoResponseDTO> submeterArquivo(
            @PathVariable Long atividadeId,
            @RequestParam("estudanteId") Long estudanteId,
            @RequestPart("arquivo") MultipartFile arquivo) throws IOException {
        String nomeArquivo = arquivo.getOriginalFilename();
        String codigoFonte = new String(arquivo.getBytes(), StandardCharsets.UTF_8);
        SubmissaoResponseDTO response = submeterSolucaoService.executar(
                estudanteId,
                atividadeId,
                nomeArquivo,
                codigoFonte);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @Operation(
            summary = "Consultar o estado e o histórico de uma submissão",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Estado atual e histórico da submissão retornados.", useReturnTypeSchema = true),
                    @ApiResponse(responseCode = "400", description = "O estudanteId está ausente ou algum identificador não é numérico."),
                    @ApiResponse(responseCode = "404", description = "Submissão não encontrada para o estudante e a atividade informados.")
            })
    @GetMapping("/{submissaoId}/acompanhamento")
    public ResponseEntity<AcompanhamentoSubmissaoResponseDTO> consultarAcompanhamento(
            @PathVariable Long atividadeId,
            @PathVariable Long submissaoId,
            @RequestParam("estudanteId") Long estudanteId) {
        return ResponseEntity.ok(
                acompanhamentoService.consultarAcompanhamento(
                        submissaoId, estudanteId, atividadeId));
    }

    @Operation(
            summary = "Consultar o resultado final da própria submissão",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Resultado disponível.", useReturnTypeSchema = true),
                    @ApiResponse(responseCode = "400", description = "Identificador inválido ou ausente."),
                    @ApiResponse(responseCode = "404", description = "Submissão ou avaliação não encontrada."),
                    @ApiResponse(responseCode = "409", description = "Submissão sem resultado disponível.")
            })
    @GetMapping("/{submissaoId}/resultado")
    public ResultadoAvaliacaoResponseDTO consultarResultado(
            @PathVariable Long atividadeId,
            @PathVariable Long submissaoId,
            @RequestParam Long estudanteId) {
        return acompanhamentoService.consultarResultado(
                submissaoId, estudanteId, atividadeId);
    }

    @Operation(
            summary = "Solicitar reprocessamento de uma submissão com falha",
            responses = {
                    @ApiResponse(responseCode = "202", description = "Reprocessamento aceito."),
                    @ApiResponse(responseCode = "400", description = "Professor ausente ou identificadores inválidos."),
                    @ApiResponse(responseCode = "403", description = "O professor não é responsável pela turma da atividade."),
                    @ApiResponse(responseCode = "404", description = "Atividade ou submissão não encontrada."),
                    @ApiResponse(responseCode = "409", description = "Submissão não está em falha ou já possui avaliação final.")
            })
    @PostMapping("/{submissaoId}/reprocessar")
    public ResponseEntity<Void> reprocessar(
            @PathVariable Long atividadeId,
            @PathVariable Long submissaoId,
            @RequestParam("professor") String professor) {
        reprocessarSubmissaoService.executar(
                atividadeId,
                submissaoId,
                professor);
        return ResponseEntity.accepted().build();
    }
}
