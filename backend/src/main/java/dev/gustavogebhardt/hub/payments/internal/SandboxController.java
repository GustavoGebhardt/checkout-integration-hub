package dev.gustavogebhardt.hub.payments.internal;

import dev.gustavogebhardt.hub.shared.ApiException;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/sandbox")
public class SandboxController {

    @PostMapping("/tokenize")
    public void tokenize() {
        throw ApiException.badRequest(
                "CARD_DATA_REJECTED",
                "O cartão é tokenizado no navegador. Esta API não recebe número nem CVV."
        );
    }
}
