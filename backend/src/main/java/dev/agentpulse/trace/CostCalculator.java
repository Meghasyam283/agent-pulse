package dev.agentpulse.trace;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;

/** USD per 1M tokens {input, output}. Illustrative list prices; unknown models cost 0. */
public final class CostCalculator {
    private CostCalculator() {}
    private static final Map<String, double[]> PRICES = Map.of(
            "claude-sonnet-5-5", new double[]{3.0, 15.0},
            "claude-haiku-5-5", new double[]{1.0, 5.0},
            "claude-opus-5-6", new double[]{5.0, 25.0},
            "mock-llm", new double[]{0.5, 1.5});

    public static BigDecimal cost(String model, int in, int out) {
        double[] p = model == null ? null : PRICES.get(model);
        if (p == null) return BigDecimal.ZERO;
        return BigDecimal.valueOf((in * p[0] + out * p[1]) / 1_000_000d).setScale(6, RoundingMode.HALF_UP);
    }
}
