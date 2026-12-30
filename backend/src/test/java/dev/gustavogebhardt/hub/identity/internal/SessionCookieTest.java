package dev.gustavogebhardt.hub.identity.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.gustavogebhardt.hub.TestProperties;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;

class SessionCookieTest {

    @Test
    void sessionCookieIsSecureWhenTheSiteUsesHttps() {
        assertThat(cookieFor("https://aurora.example")).contains("Secure", "HttpOnly", "SameSite=Lax");
        assertThat(cookieFor("http://localhost:3000")).doesNotContain("Secure");
    }

    private static String cookieFor(String frontendBaseUrl) {
        MockHttpServletResponse response = new MockHttpServletResponse();
        new AuthController(mock(AuthService.class), TestProperties.hub(true, frontendBaseUrl, "")).logout(response);
        return response.getHeader("Set-Cookie");
    }
}
