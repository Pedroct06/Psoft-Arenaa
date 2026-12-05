package com.psoft.arena.desempenho;

import com.psoft.arena.service.desempenho.EstatisticasNotas;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EstatisticasNotasTest {

    @Test
    void semNotasTudoFicaNuloEQuantidadeZero() {
        EstatisticasNotas e = EstatisticasNotas.de(List.of());

        assertEquals(0, e.quantidade());
        assertNull(e.media());
        assertNull(e.maior());
        assertNull(e.menor());
    }

    @Test
    void ignoraNotasNulas() {
        EstatisticasNotas e = EstatisticasNotas.de(Arrays.asList(null, 4.0, null, 8.0));

        assertEquals(2, e.quantidade());
        assertEquals(6.0, e.media());
        assertEquals(8.0, e.maior());
        assertEquals(4.0, e.menor());
    }

    @Test
    void soNotasNulasEquivaleASemNotas() {
        EstatisticasNotas e = EstatisticasNotas.de(Arrays.asList(null, null));

        assertEquals(0, e.quantidade());
        assertNull(e.media());
    }

    @Test
    void mediaArredondadaParaDuasCasas() {
        // (7 + 8,5 + 9) / 3 = 8,1666...
        EstatisticasNotas e = EstatisticasNotas.de(List.of(7.0, 8.5, 9.0));

        assertEquals(3, e.quantidade());
        assertEquals(8.17, e.media());
        assertEquals(9.0, e.maior());
        assertEquals(7.0, e.menor());
    }

    @Test
    void umaNotaSoEhMediaMaiorEMenor() {
        EstatisticasNotas e = EstatisticasNotas.de(List.of(5.5));

        assertEquals(5.5, e.media());
        assertEquals(5.5, e.maior());
        assertEquals(5.5, e.menor());
    }
}
