package com.psoft.arena.submissao;

import com.psoft.arena.dto.AcompanhamentoSubmissaoResponseDTO;
import com.psoft.arena.dto.ResultadoAvaliacaoResponseDTO;
import com.psoft.arena.dto.SubmissaoAtividadeDetalheResponseDTO;
import com.psoft.arena.dto.SubmissaoAtividadeResponseDTO;
import com.psoft.arena.exception.AcessoNegadoException;
import com.psoft.arena.exception.RecursoNaoEncontradoException;
import com.psoft.arena.model.*;
import com.psoft.arena.repository.AtividadeRepository;
import com.psoft.arena.repository.AvaliacaoRepository;
import com.psoft.arena.repository.EstudanteRepository;
import com.psoft.arena.repository.SubmissaoRepository;
import com.psoft.arena.service.AcompanhamentoSubmissaoService;
import com.psoft.arena.service.SubmissoesAtividadeService;
import com.psoft.arena.service.llm.RespostaLlm;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SubmissoesAtividadeServiceTest {

    static final Long ATIVIDADE = 20L;

    @Mock SubmissaoRepository submissaoRepository;
    @Mock AtividadeRepository atividadeRepository;
    @Mock EstudanteRepository estudanteRepository;
    @Mock AvaliacaoRepository avaliacaoRepository;
    @Mock AcompanhamentoSubmissaoService acompanhamentoService;
    @InjectMocks SubmissoesAtividadeService service;

    Estudante ana;
    Submissao pendente;
    Submissao concluida;

    @BeforeEach
    void preparar() {
        Atividade atividade = new Atividade("Ativ", "Resolva", OffsetDateTime.now().plusDays(1),
                new Turma("Psoft", "T1", "2026.2", "Fabio"),
                new Problema("Prob", "Desc", "RF", "RP"),
                new Estrategia("Estr", TipoEstrategia.CODE_SMELLS, "D", "prompt"),
                new ConfiguracaoLlm("m", "https://a.com", "cifrada"));
        lenient().when(atividadeRepository.findById(ATIVIDADE)).thenReturn(Optional.of(atividade));

        ana = new Estudante("Ana", "123", "ana@x.com");
        ReflectionTestUtils.setField(ana, "id", 1L);

        pendente = new Submissao(1L, ATIVIDADE, 1, "class A {}");
        ReflectionTestUtils.setField(pendente, "id", 100L);

        concluida = new Submissao(1L, ATIVIDADE, 2, "class B {}");
        ReflectionTestUtils.setField(concluida, "id", 101L);
        concluida.alterarStatus(StatusSubmissao.EM_FILA);
        concluida.alterarStatus(StatusSubmissao.PROCESSANDO);
        concluida.alterarStatus(StatusSubmissao.CONCLUIDA);
    }

    private Avaliacao avaliacao(Long submissaoId, double nota) {
        return Avaliacao.compor(submissaoId, List.of(ResultadoModelo.sucesso(
                submissaoId, "m", new RespostaLlm(nota, "Justificativa", List.of("Evidência")))));
    }

    @Test
    void listaSubmissoesComEstudanteENota() {
        when(submissaoRepository.findByAtividadeIdOrderByDataHoraSubmissaoDescIdDesc(ATIVIDADE))
                .thenReturn(List.of(concluida, pendente));
        when(estudanteRepository.findAllById(List.of(1L))).thenReturn(List.of(ana));
        when(avaliacaoRepository.findBySubmissaoIdIn(List.of(101L, 100L)))
                .thenReturn(List.of(avaliacao(101L, 8.5)));

        List<SubmissaoAtividadeResponseDTO> lista = service.listar(ATIVIDADE, "Fabio", null);

        assertEquals(2, lista.size());
        SubmissaoAtividadeResponseDTO primeira = lista.get(0);
        assertEquals(101L, primeira.submissaoId());
        assertEquals("Ana", primeira.nomeEstudante());
        assertEquals("123", primeira.matricula());
        assertEquals(2, primeira.versao());
        assertEquals(StatusSubmissao.CONCLUIDA, primeira.status());
        assertEquals(8.5, primeira.nota());
        assertNotNull(primeira.dataHora());
    }

    @Test
    void submissaoNaoConcluidaFicaSemNota() {
        when(submissaoRepository.findByAtividadeIdOrderByDataHoraSubmissaoDescIdDesc(ATIVIDADE))
                .thenReturn(List.of(pendente));
        when(estudanteRepository.findAllById(any())).thenReturn(List.of(ana));
        when(avaliacaoRepository.findBySubmissaoIdIn(any())).thenReturn(List.of());

        List<SubmissaoAtividadeResponseDTO> lista = service.listar(ATIVIDADE, "Fabio", null);

        assertEquals(StatusSubmissao.SUBMETIDA, lista.get(0).status());
        assertNull(lista.get(0).nota());
    }

    @Test
    void filtraPorStatus() {
        when(submissaoRepository.findByAtividadeIdAndStatusOrderByDataHoraSubmissaoDescIdDesc(
                ATIVIDADE, StatusSubmissao.SUBMETIDA)).thenReturn(List.of(pendente));
        when(estudanteRepository.findAllById(any())).thenReturn(List.of(ana));
        when(avaliacaoRepository.findBySubmissaoIdIn(any())).thenReturn(List.of());

        List<SubmissaoAtividadeResponseDTO> lista = service.listar(ATIVIDADE, "Fabio", StatusSubmissao.SUBMETIDA);

        assertEquals(1, lista.size());
        verify(submissaoRepository, never()).findByAtividadeIdOrderByDataHoraSubmissaoDescIdDesc(anyLong());
    }

    @Test
    void atividadeSemSubmissoesRetornaListaVazia() {
        when(submissaoRepository.findByAtividadeIdOrderByDataHoraSubmissaoDescIdDesc(ATIVIDADE))
                .thenReturn(List.of());

        assertTrue(service.listar(ATIVIDADE, "Fabio", null).isEmpty());
        verifyNoInteractions(estudanteRepository, avaliacaoRepository);
    }

    @Test
    void aceitaNomeDoProfessorComOutraCaixaEEspacos() {
        when(submissaoRepository.findByAtividadeIdOrderByDataHoraSubmissaoDescIdDesc(ATIVIDADE))
                .thenReturn(List.of());

        assertDoesNotThrow(() -> service.listar(ATIVIDADE, "  fabio ", null));
    }

    @Test
    void professorDeOutraTurmaNaoConsulta() {
        assertThrows(AcessoNegadoException.class, () -> service.listar(ATIVIDADE, "Giovanni", null));
        assertThrows(AcessoNegadoException.class, () -> service.detalhar(ATIVIDADE, "Giovanni", 100L));
        verifyNoInteractions(submissaoRepository);
    }

    @Test
    void atividadeInexistenteLancaErro() {
        when(atividadeRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(RecursoNaoEncontradoException.class, () -> service.listar(99L, "Fabio", null));
    }

    @Test
    void detalhaSubmissaoConcluidaComResultado() {
        ResultadoAvaliacaoResponseDTO resultado = new ResultadoAvaliacaoResponseDTO(
                101L, 8.5, "Justificativa", List.of("Evidência"), StatusSubmissao.CONCLUIDA);
        AcompanhamentoSubmissaoResponseDTO acompanhamento =
                new AcompanhamentoSubmissaoResponseDTO(101L, "CONCLUIDA", List.of());
        when(submissaoRepository.findByIdAndAtividadeId(101L, ATIVIDADE)).thenReturn(Optional.of(concluida));
        when(estudanteRepository.findById(1L)).thenReturn(Optional.of(ana));
        when(avaliacaoRepository.findBySubmissaoId(101L)).thenReturn(Optional.of(avaliacao(101L, 8.5)));
        when(acompanhamentoService.consultarResultado(101L, 1L, ATIVIDADE)).thenReturn(resultado);
        when(acompanhamentoService.consultarAcompanhamento(101L, 1L, ATIVIDADE)).thenReturn(acompanhamento);

        SubmissaoAtividadeDetalheResponseDTO detalhe = service.detalhar(ATIVIDADE, "Fabio", 101L);

        assertEquals("class B {}", detalhe.codigoFonte());
        assertEquals(8.5, detalhe.resumo().nota());
        assertSame(resultado, detalhe.resultado());
        assertSame(acompanhamento, detalhe.acompanhamento());
    }

    @Test
    void detalheDeSubmissaoNaoConcluidaVemSemResultado() {
        when(submissaoRepository.findByIdAndAtividadeId(100L, ATIVIDADE)).thenReturn(Optional.of(pendente));
        when(estudanteRepository.findById(1L)).thenReturn(Optional.of(ana));
        when(avaliacaoRepository.findBySubmissaoId(100L)).thenReturn(Optional.empty());

        SubmissaoAtividadeDetalheResponseDTO detalhe = service.detalhar(ATIVIDADE, "Fabio", 100L);

        assertNull(detalhe.resultado());
        assertNull(detalhe.resumo().nota());
        verify(acompanhamentoService, never()).consultarResultado(anyLong(), anyLong(), anyLong());
    }

    @Test
    void submissaoDeOutraAtividadeNaoEhEncontrada() {
        when(submissaoRepository.findByIdAndAtividadeId(500L, ATIVIDADE)).thenReturn(Optional.empty());

        assertThrows(RecursoNaoEncontradoException.class, () -> service.detalhar(ATIVIDADE, "Fabio", 500L));
    }
}
