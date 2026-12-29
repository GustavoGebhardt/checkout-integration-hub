package dev.gustavogebhardt.hub.shared;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class BackoffPolicyTest {

    @Test
    void doublesDelayUntilCap() {
        assertThat(BackoffPolicy.delaySeconds(1, 2, 30)).isEqualTo(2);
        assertThat(BackoffPolicy.delaySeconds(2, 2, 30)).isEqualTo(4);
        assertThat(BackoffPolicy.delaySeconds(3, 2, 30)).isEqualTo(8);
        assertThat(BackoffPolicy.delaySeconds(8, 2, 30)).isEqualTo(30);
    }
}
