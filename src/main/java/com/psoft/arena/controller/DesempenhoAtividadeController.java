package com.psoft.arena.controller;

import com.psoft.arena.dto.DesempenhoAtividadeResponseDTO;
import com.psoft.arena.dto.DesempenhoEstudanteResponseDTO;
import com.psoft.arena.service.DesempenhoAtividadeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@Tag(name = "Desempenho em Atividades", description = "Consulta de desempenho da turma e dos estudantes em atividades concluídas (US15)")
@RestController
@RequestMapping("/atividades/{atividadeId}/desempenho")
public class DesempenhoAtividadeController {

        private final DesempenhoAtividadeService service;

        public DesempenhoAtividadeController(DesempenhoAtividadeService service) {
                this.service = service;
        }

        @Operation(summary = "Consultar desempenho geral da atividade", description = "Retorna métricas da turma e o desempenho individual dos estudantes. Disponível apenas para atividades concluídas.", responses = {
                        @ApiResponse(responseCode = "200", description = "Desempenho retornado.", useReturnTypeSchema = true),
                        @ApiResponse(responseCode = "400", description = "Professor ausente ou identificador inválido.", content = @Content),
                        @ApiResponse(responseCode = "403", description = "Professor não responsável pela turma.", content = @Content),
                        @ApiResponse(responseCode = "404", description = "Atividade não encontrada.", content = @Content),
                        @ApiResponse(responseCode = "409", description = "A atividade ainda não foi concluída.", content = @Content)
        })
        @GetMapping
        public ResponseEntity<DesempenhoAtividadeResponseDTO> consultarDesempenho(@PathVariable Long atividadeId,
                        @RequestParam("professor") String professor) {
                return ResponseEntity.ok(
                                service.consultarDesempenho(atividadeId, professor));
        }

        @Operation(summary = "Listar desempenho individual dos estudantes na atividade", description = "Retorna a nota e o resultado da avaliação de cada estudante da turma.", responses = {
                        @ApiResponse(responseCode = "200", description = "Lista de desempenhos individuais retornada.", useReturnTypeSchema = true),
                        @ApiResponse(responseCode = "400", description = "Professor ausente ou identificador inválido.", content = @Content),
                        @ApiResponse(responseCode = "403", description = "Professor não responsável pela turma.", content = @Content),
                        @ApiResponse(responseCode = "404", description = "Atividade não encontrada.", content = @Content),
                        @ApiResponse(responseCode = "409", description = "A atividade ainda não foi concluída.", content = @Content)
        })
        @GetMapping("/estudantes")
        public ResponseEntity<List<DesempenhoEstudanteResponseDTO>> listarDesempenhoEstudantes(
                        @PathVariable Long atividadeId,
                        @RequestParam("professor") String professor) {

                return ResponseEntity.ok(
                                service.listarDesempenhoEstudantes(atividadeId, professor));
        }

        @Operation(summary = "Consultar desempenho individual de um estudante por ID", description = "Retorna a nota e o resultado da avaliação do estudante na atividade concluída.", responses = {
                        @ApiResponse(responseCode = "200", description = "Desempenho individual retornado.", useReturnTypeSchema = true),
                        @ApiResponse(responseCode = "400", description = "Professor ausente ou identificador inválido.", content = @Content),
                        @ApiResponse(responseCode = "403", description = "Professor não responsável pela turma.", content = @Content),
                        @ApiResponse(responseCode = "404", description = "Atividade ou estudante na turma não encontrado.", content = @Content),
                        @ApiResponse(responseCode = "409", description = "A atividade ainda não foi concluída.", content = @Content)
        })
        @GetMapping("/estudantes/{estudanteId}")
        public ResponseEntity<DesempenhoEstudanteResponseDTO> consultarDesempenhoEstudante(
                        @PathVariable Long atividadeId,
                        @PathVariable Long estudanteId,
                        @RequestParam("professor") String professor) {

                return ResponseEntity.ok(
                                service.consultarDesempenhoEstudante(atividadeId, estudanteId, professor));
        }

        @Operation(summary = "Consultar desempenho individual de um estudante por matrícula", description = "Retorna a nota e o resultado da avaliação do estudante na atividade concluída.", responses = {
                        @ApiResponse(responseCode = "200", description = "Desempenho individual retornado.", useReturnTypeSchema = true),
                        @ApiResponse(responseCode = "400", description = "Professor ausente ou identificador inválido.", content = @Content),
                        @ApiResponse(responseCode = "403", description = "Professor não responsável pela turma.", content = @Content),
                        @ApiResponse(responseCode = "404", description = "Atividade ou estudante na turma não encontrado.", content = @Content),
                        @ApiResponse(responseCode = "409", description = "A atividade ainda não foi concluída.", content = @Content)
        })
        @GetMapping("/estudantes/matricula/{matricula}")
        public ResponseEntity<DesempenhoEstudanteResponseDTO> consultarDesempenhoEstudantePorMatricula(
                        @PathVariable Long atividadeId,
                        @PathVariable String matricula,
                        @RequestParam("professor") String professor) {

                return ResponseEntity.ok(
                                service.consultarDesempenhoEstudantePorMatricula(atividadeId, matricula, professor));
        }
}
