package dev.agentpulse.trace;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class CostCalculatorTests {
    @Test void pricesInputAndOutputSeparately() {
        // 1M in @ $3 + 1M out @ $15
        assertThat(CostCalculator.cost("claude-sonnet-5-5", 1_000_000, 1_000_000)).isEqualByComparingTo("18.000000");
    }
    @Test void smallCallsKeepPrecision() {
        assertThat(CostCalculator.cost("mock-llm", 300, 100)).isEqualByComparingTo("0.000300");
    }
    @Test void unknownOrNullModelCostsZero() {
        assertThat(CostCalculator.cost("some-model", 10, 10)).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(CostCalculator.cost(null, 10, 10)).isEqualByComparingTo(BigDecimal.ZERO);
    }
}
