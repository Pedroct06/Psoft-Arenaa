package com.psoft.arena.historico;

import com.psoft.arena.dto.AcompanhamentoSubmissaoResponseDTO;
import com.psoft.arena.dto.ResultadoAvaliacaoResponseDTO;
import com.psoft.arena.dto.SubmissaoDetalheResponseDTO;
import com.psoft.arena.dto.SubmissaoResumoResponseDTO;
import com.psoft.arena.exception.RecursoNaoEncontradoException;
import com.psoft.arena.model.*;
import com.psoft.arena.repository.AtividadeRepository;
import com.psoft.arena.repository.AvaliacaoRepository;
import com.psoft.arena.repository.EstudanteRepository;
import com.psoft.arena.repository.SubmissaoRepository;
import com.psoft.arena.service.AcompanhamentoSubmissaoService;
import com.psoft.arena.service.SubmissaoResumoAssembler;
import com.psoft.arena.service.SubmissoesEstudanteService;
import com.psoft.arena.service.llm.RespostaLlm;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SubmissoesEstudanteServiceTest {

    @Mock SubmissaoRepository submissaoRepository;
    @Mock AtividadeRepository atividadeRepository;
    @Mock AvaliacaoRepository avaliacaoRepository;
    @Mock EstudanteRepository estudanteRepository;
    @Mock AcompanhamentoSubmissaoService acompanhamentoService;

    SubmissoesEstudanteService service;
    Atividade atividade;

    @BeforeEach
    void preparar() {
        service = new SubmissoesEstudanteService(submissaoRepository, atividadeRepository,
                avaliacaoRepository, estudanteRepository, acompanhamentoService,
                new SubmissaoResumoAssembler());
        Turma turma = new Turma("Psoft", "T1", "2026.2", "Prof");
        atividade = new Atividade("Ativ", "Resolva", OffsetDateTime.parse("2026-12-10T23:59:00-03:00"),
                turma, new Problema("Prob", "Desc", "RF", "RP"),
                new Estrategia("Estr", TipoEstrategia.CODE_SMELLS, "D", "prompt"),
                new ConfiguracaoLlm("m", "https://a.com", "cifrada"));
        ReflectionTestUtils.setField(atividade, "id", 7L);
    }

    private Submissao submissao(long id, int versao) {
        Submissao s = new Submissao(10L, 7L, versao, "class A {}");
        ReflectionTestUtils.setField(s, "id", id);
        return s;
    }

    private Submissao concluida(long id, int versao) {
        Submissao s = submissao(id, versao);
        s.alterarStatus(StatusSubmissao.EM_FILA);
        s.alterarStatus(StatusSubmissao.PROCESSANDO);
        s.alterarStatus(StatusSubmissao.CONCLUIDA);
        return s;
    }

    private Avaliacao avaliacao(long submissaoId, double nota) {
        return Avaliacao.compor(submissaoId, List.of(ResultadoModelo.sucesso(
                submissaoId, "m", new RespostaLlm(nota, "boa solução", List.of("usa interface")))));
    }

    @Test
    void listaTodasAsVersoesComAtividadeTurmaENotaQuandoDisponivel() {
        Submissao v1 = concluida(1L, 1);
        Submissao v2 = submissao(2L, 2);
        when(estudanteRepository.existsById(10L)).thenReturn(true);
        when(submissaoRepository.findByEstudanteIdOrderByDataHoraSubmissaoDescIdDesc(10L))
                .thenReturn(List.of(v2, v1));
        when(atividadeRepository.findByIdIn(anyCollection())).thenReturn(List.of(atividade));
        when(avaliacaoRepository.findBySubmissaoIdIn(anyCollection())).thenReturn(List.of(avaliacao(1L, 8.5)));

        List<SubmissaoResumoResponseDTO> r = service.listar(10L, null);

        assertEquals(2, r.size());
        assertEquals(2, r.get(0).versao());
        assertNull(r.get(0).nota());
        assertEquals(1, r.get(1).versao());
        assertEquals(8.5, r.get(1).nota());
        assertEquals("Ativ", r.get(1).tituloAtividade());
        assertEquals("T1", r.get(1).codigoTurma());
        assertEquals("Psoft", r.get(1).nomeTurma());
        assertEquals(StatusSubmissao.CONCLUIDA, r.get(1).status());
    }

    @Test
    void notaFicaNulaSeNaoConcluidaMesmoQueExistaAvaliacao() {
        Submissao emFila = submissao(3L, 1);
        emFila.alterarStatus(StatusSubmissao.EM_FILA);
        when(estudanteRepository.existsById(10L)).thenReturn(true);
        when(submissaoRepository.findByEstudanteIdOrderByDataHoraSubmissaoDescIdDesc(10L))
                .thenReturn(List.of(emFila));
        when(atividadeRepository.findByIdIn(anyCollection())).thenReturn(List.of(atividade));
        when(avaliacaoRepository.findBySubmissaoIdIn(anyCollection())).thenReturn(List.of(avaliacao(3L, 9.0)));

        assertNull(service.listar(10L, null).get(0).nota());
    }

    @Test
    void filtraPorAtividadeQuandoInformada() {
        when(estudanteRepository.existsById(10L)).thenReturn(true);
        when(submissaoRepository.findByEstudanteIdAndAtividadeIdOrderByDataHoraSubmissaoDescIdDesc(10L, 7L))
                .thenReturn(List.of(submissao(1L, 1)));
        when(atividadeRepository.findByIdIn(anyCollection())).thenReturn(List.of(atividade));
        when(avaliacaoRepository.findBySubmissaoIdIn(anyCollection())).thenReturn(List.of());

        assertEquals(1, service.listar(10L, 7L).size());
        verify(submissaoRepository, never()).findByEstudanteIdOrderByDataHoraSubmissaoDescIdDesc(anyLong());
    }

    @Test
    void listaVaziaNaoConsultaAtividadesNemAvaliacoes() {
        when(estudanteRepository.existsById(10L)).thenReturn(true);
        when(submissaoRepository.findByEstudanteIdOrderByDataHoraSubmissaoDescIdDesc(10L)).thenReturn(List.of());

        assertTrue(service.listar(10L, null).isEmpty());
        verifyNoInteractions(atividadeRepository, avaliacaoRepository);
    }

    @Test
    void estudanteInexistenteLanca404() {
        when(estudanteRepository.existsById(99L)).thenReturn(false);

        assertThrows(RecursoNaoEncontradoException.class, () -> service.listar(99L, null));
        assertThrows(RecursoNaoEncontradoException.class, () -> service.detalhar(99L, 1L));
    }

    @Test
    void detalheDeSubmissaoDeOutroEstudanteLanca404() {
        when(estudanteRepository.existsById(10L)).thenReturn(true);
        when(submissaoRepository.findByIdAndEstudanteId(5L, 10L)).thenReturn(Optional.empty());

        assertThrows(RecursoNaoEncontradoException.class, () -> service.detalhar(10L, 5L));
    }

    @Test
    void detalheConcluidoTrazResultadoEAcompanhamento() {
        Submissao s = concluida(1L, 1);
        AcompanhamentoSubmissaoResponseDTO acomp = new AcompanhamentoSubmissaoResponseDTO(1L, "CONCLUIDA", List.of());
        ResultadoAvaliacaoResponseDTO resultado = new ResultadoAvaliacaoResponseDTO(
                1L, 8.5, "boa solução", List.of("usa interface"), StatusSubmissao.CONCLUIDA);
        when(estudanteRepository.existsById(10L)).thenReturn(true);
        when(submissaoRepository.findByIdAndEstudanteId(1L, 10L)).thenReturn(Optional.of(s));
        when(atividadeRepository.findByIdIn(anyCollection())).thenReturn(List.of(atividade));
        when(avaliacaoRepository.findBySubmissaoId(1L)).thenReturn(Optional.of(avaliacao(1L, 8.5)));
        when(acompanhamentoService.consultarAcompanhamento(1L, 10L, 7L)).thenReturn(acomp);
        when(acompanhamentoService.consultarResultado(1L, 10L, 7L)).thenReturn(resultado);

        SubmissaoDetalheResponseDTO d = service.detalhar(10L, 1L);

        assertEquals("class A {}", d.codigoFonte());
        assertEquals(8.5, d.resumo().nota());
        assertSame(acomp, d.acompanhamento());
        assertSame(resultado, d.resultado());
    }

    @Test
    void detalheNaoConcluidoNaoTrazResultado() {
        Submissao s = submissao(2L, 1);
        when(estudanteRepository.existsById(10L)).thenReturn(true);
        when(submissaoRepository.findByIdAndEstudanteId(2L, 10L)).thenReturn(Optional.of(s));
        when(atividadeRepository.findByIdIn(anyCollection())).thenReturn(List.of(atividade));
        when(avaliacaoRepository.findBySubmissaoId(2L)).thenReturn(Optional.empty());
        when(acompanhamentoService.consultarAcompanhamento(2L, 10L, 7L))
                .thenReturn(new AcompanhamentoSubmissaoResponseDTO(2L, "SUBMETIDA", List.of()));

        SubmissaoDetalheResponseDTO d = service.detalhar(10L, 2L);

        assertNull(d.resultado());
        assertNull(d.resumo().nota());
        verify(acompanhamentoService, never()).consultarResultado(anyLong(), anyLong(), anyLong());
    }
}
