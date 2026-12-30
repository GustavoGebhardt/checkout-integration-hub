package dev.gustavogebhardt.hub.shared;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.json.JsonMapper;

class CardDataFilterTest {

    private final CardDataFilter filter = new CardDataFilter(JsonMapper.builder().build());

    @Test
    void rejectsCardDataWithAReadableUtf8Error() throws Exception {
        MockHttpServletResponse response = post("/api/checkout", "{\"number\":\"4242424242424242\"}");

        assertThat(response.getStatus()).isEqualTo(400);
        assertThat(new String(response.getContentAsByteArray(), StandardCharsets.UTF_8))
                .contains("CARD_DATA_REJECTED", "Número de cartão e CVV não são aceitos");
    }

    @Test
    void rejectsNestedCardDataAndEncodedPaths() throws Exception {
        assertThat(post("/api/checkout", "{\"card\":{\"number\":\"4242424242424242\"}}").getStatus()).isEqualTo(400);
        assertThat(post("/api/%63heckout", "{\"number\":\"4242424242424242\"}").getStatus()).isEqualTo(400);
    }

    @Test
    void letsATokenThrough() throws Exception {
        assertThat(post("/api/checkout", "{\"paymentToken\":\"sbx1.visa.4242.ok.abc12345\"}").getStatus()).isEqualTo(200);
    }

    private MockHttpServletResponse post(String rawUri, String body) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", rawUri);
        request.setServletPath("/api/checkout");
        request.setContent(body.getBytes(StandardCharsets.UTF_8));
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());
        return response;
    }
}
