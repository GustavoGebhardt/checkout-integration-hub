package dev.gustavogebhardt.hub.ingestion.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import dev.gustavogebhardt.hub.TestProperties;
import dev.gustavogebhardt.hub.commerce.CommerceApi;
import dev.gustavogebhardt.hub.shared.ApiException;
import dev.gustavogebhardt.hub.shared.WebhookSignatures;
import java.time.Clock;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import tools.jackson.databind.json.JsonMapper;

class WebhookServiceTest {

    private final WebhookReceiptRepository receipts = mock(WebhookReceiptRepository.class);
    private final CommerceApi commerce = mock(CommerceApi.class);

    @Test
    void signedBodyThatIsNotAValidEventIsABadRequest() {
        assertRejected(true, "not json", HttpStatus.BAD_REQUEST);
        assertRejected(true, "{\"id\":{},\"type\":\"payment.paid\",\"providerRef\":\"x\"}", HttpStatus.BAD_REQUEST);
    }

    @Test
    void sandboxWebhookIsClosedOutsideDemoMode() {
        assertRejected(false, "{\"id\":\"evt_1\",\"type\":\"payment.paid\",\"providerRef\":\"x\"}", HttpStatus.FORBIDDEN);
    }

    private void assertRejected(boolean demoMode, String body, HttpStatus expected) {
        WebhookService service = new WebhookService(
                receipts, commerce, TestProperties.hub(demoMode), Clock.systemUTC(), JsonMapper.builder().build());
        String signature = "sha256=" + WebhookSignatures.hmacSha256Hex(TestProperties.WEBHOOK_SECRET, body);

        assertThatThrownBy(() -> service.acceptSandbox(body, signature, null))
                .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.status()).isEqualTo(expected));
        verifyNoInteractions(receipts, commerce);
    }
}
