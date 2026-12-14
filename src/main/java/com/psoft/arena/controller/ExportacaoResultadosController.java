package com.psoft.arena.controller;

import com.psoft.arena.service.ExportacaoResultadosService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;

@Tag(name = "Exportação de Resultados", description = "Exportação dos resultados das atividades e turmas em CSV (US20)")
@RestController
public class ExportacaoResultadosController {

    private static final MediaType MEDIA_TYPE_CSV = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final ExportacaoResultadosService service;

    public ExportacaoResultadosController(ExportacaoResultadosService service) {
        this.service = service;
    }

    @Operation(summary = "Exportar resultados de uma atividade em CSV", description = "Gera um arquivo CSV contendo estudante, matrícula, atividade, quantidade de submissões, última submissão, status e nota.", responses = {
            @ApiResponse(responseCode = "200", description = "Arquivo CSV gerado com sucesso."),
            @ApiResponse(responseCode = "400", description = "Professor ausente ou identificador inválido.", content = @Content),
            @ApiResponse(responseCode = "403", description = "Professor não responsável pela turma.", content = @Content),
            @ApiResponse(responseCode = "404", description = "Atividade não encontrada.", content = @Content),
            @ApiResponse(responseCode = "409", description = "A atividade ainda não foi concluída.", content = @Content)
    })
    @GetMapping(value = "/atividades/{atividadeId}/resultados/exportar", produces = "text/csv")
    public ResponseEntity<byte[]> exportarResultadosAtividade(
            @PathVariable Long atividadeId,
            @RequestParam("professor") String professor) {

        String csv = service.exportarPorAtividade(atividadeId, professor);
        return montarRespostaCsv(csv, "resultados-atividade-" + atividadeId + ".csv");
    }

    @Operation(summary = "Exportar resultados de uma turma em CSV", description = "Gera um arquivo CSV consolidando os resultados de todas as atividades concluídas da turma.", responses = {
            @ApiResponse(responseCode = "200", description = "Arquivo CSV gerado com sucesso."),
            @ApiResponse(responseCode = "400", description = "Professor ausente ou código inválido.", content = @Content),
            @ApiResponse(responseCode = "403", description = "Professor não responsável pela turma.", content = @Content),
            @ApiResponse(responseCode = "404", description = "Turma não encontrada.", content = @Content),
            @ApiResponse(responseCode = "409", description = "A turma não possui atividades concluídas.", content = @Content)
    })
    @GetMapping(value = "/turmas/{codigo}/resultados/exportar", produces = "text/csv")
    public ResponseEntity<byte[]> exportarResultadosTurma(
            @PathVariable String codigo,
            @RequestParam("professor") String professor) {

        String csv = service.exportarPorTurma(codigo, professor);
        String codigoSanitizado = codigo.trim().replaceAll("[^a-zA-Z0-9._-]", "_");
        return montarRespostaCsv(csv, "resultados-turma-" + codigoSanitizado + ".csv");
    }

    private ResponseEntity<byte[]> montarRespostaCsv(String conteudoCsv, String nomeArquivo) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MEDIA_TYPE_CSV);
        headers.setContentDisposition(
                ContentDisposition.attachment()
                        .filename(nomeArquivo, StandardCharsets.UTF_8)
                        .build());

        return ResponseEntity.ok()
                .headers(headers)
                .body(conteudoCsv.getBytes(StandardCharsets.UTF_8));
    }
}