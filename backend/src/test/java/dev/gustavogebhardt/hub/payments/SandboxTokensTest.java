package dev.gustavogebhardt.hub.payments;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.gustavogebhardt.hub.payments.internal.SandboxTokens;
import dev.gustavogebhardt.hub.shared.ApiException;
import org.junit.jupiter.api.Test;

class SandboxTokensTest {

    @Test
    void acceptsATokenWithoutCardData() {
        SandboxTokens.Parsed parsed = SandboxTokens.parse("sbx1.visa.4242.ok.abc12345");
        assertThat(parsed.brand()).isEqualTo("visa");
        assertThat(parsed.last4()).isEqualTo("4242");
        assertThat(parsed.decline()).isFalse();
    }

    @Test
    void rejectsARawCardNumber() {
        assertThatThrownBy(() -> SandboxTokens.parse("4242424242424242"))
                .isInstanceOf(ApiException.class);
    }
}
