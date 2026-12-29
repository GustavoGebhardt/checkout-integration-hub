package dev.gustavogebhardt.hub.payments;

import static org.assertj.core.api.Assertions.assertThat;

import dev.gustavogebhardt.hub.payments.internal.CardRules;
import org.junit.jupiter.api.Test;

class CardRulesTest {

    @Test
    void acceptsVisaTestNumberAndRejectsBrokenChecksum() {
        assertThat(CardRules.luhn("4242424242424242")).isTrue();
        assertThat(CardRules.luhn("4242424242424241")).isFalse();
        assertThat(CardRules.brand("4242424242424242")).isEqualTo("visa");
    }
}
