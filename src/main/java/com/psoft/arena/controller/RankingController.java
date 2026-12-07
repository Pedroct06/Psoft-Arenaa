package com.psoft.arena.controller;

import com.psoft.arena.dto.RankingItemDTO;
import com.psoft.arena.service.RankingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
@Tag(name = "Rankings", description = "Consulta de rankings de atividades e turmas (US17)")
@ApiResponse(responseCode = "200", description = "Ranking em ordem de pontuação.")
@ApiResponse(responseCode = "400", description = "Informe exatamente um estudante ou professor e IDs válidos.")
@ApiResponse(responseCode = "403", description = "Solicitante sem acesso à turma.")
@ApiResponse(responseCode = "404", description = "Turma ou atividade inexistente.")
public class RankingController {
    private final RankingService service;

    public RankingController(RankingService service) {
        this.service = service;
    }

    @GetMapping("/atividades/{atividadeId}/ranking")
    @Operation(summary = "Consultar o ranking de uma atividade")
    public List<RankingItemDTO> porAtividade(@PathVariable Long atividadeId,
            @RequestParam(required = false) Long estudanteId,
            @RequestParam(required = false) String professor) {
        return service.porAtividade(atividadeId, estudanteId, professor);
    }

    @GetMapping("/turmas/{turmaId}/ranking")
    @Operation(summary = "Consultar o ranking de uma turma")
    public List<RankingItemDTO> porTurma(@PathVariable Long turmaId,
            @RequestParam(required = false) Long estudanteId,
            @RequestParam(required = false) String professor) {
        return service.porTurma(turmaId, estudanteId, professor);
    }
}
