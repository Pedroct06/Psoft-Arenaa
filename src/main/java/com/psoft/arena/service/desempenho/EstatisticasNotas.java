package com.psoft.arena.service.desempenho;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.DoubleSummaryStatistics;
import java.util.List;
import java.util.Objects;

/**
 * Média, maior e menor nota de um conjunto de notas finais.
 *
 * Notas nulas (estudante sem avaliação concluída) são ignoradas. Quando não sobra nenhuma
 * nota, media, maior e menor ficam nulos e a quantidade é zero. A média é arredondada para
 * duas casas (HALF_UP); maior e menor não são alteradas.
 */
public record EstatisticasNotas(int quantidade, Double media, Double maior, Double menor) {

    public static EstatisticasNotas de(Collection<Double> notas) {
        List<Double> validas = notas.stream().filter(Objects::nonNull).toList();
        if (validas.isEmpty()) {
            return new EstatisticasNotas(0, null, null, null);
        }
        DoubleSummaryStatistics stats = validas.stream()
                .mapToDouble(Double::doubleValue)
                .summaryStatistics();
        return new EstatisticasNotas(validas.size(), arredondar(stats.getAverage()),
                stats.getMax(), stats.getMin());
    }

    private static double arredondar(double valor) {
        return BigDecimal.valueOf(valor).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }
}
