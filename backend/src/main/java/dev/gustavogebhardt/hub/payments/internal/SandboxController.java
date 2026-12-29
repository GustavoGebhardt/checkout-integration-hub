package dev.gustavogebhardt.hub.payments.internal;

import dev.gustavogebhardt.hub.payments.PaymentGateway;
import dev.gustavogebhardt.hub.shared.ApiException;
import dev.gustavogebhardt.hub.shared.HubProperties;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/sandbox")
public class SandboxController {

    private final PaymentGateway paymentGateway;
    private final HubProperties properties;

    public SandboxController(PaymentGateway paymentGateway, HubProperties properties) {
        this.paymentGateway = paymentGateway;
        this.properties = properties;
    }

    @PostMapping("/tokenize")
    public PaymentGateway.CardToken tokenize(@Valid @RequestBody TokenizeRequest request) {
        if (!properties.demoMode() || properties.stripe().enabled()) {
            throw ApiException.forbidden("A tokenização de demonstração está desligada.");
        }
        return paymentGateway.tokenize(new PaymentGateway.CardInput(
                request.holder(),
                request.number(),
                request.expiry(),
                request.cvv()
        ));
    }

    public record TokenizeRequest(
            @NotBlank String holder,
            @NotBlank String number,
            @NotBlank String expiry,
            @NotBlank String cvv
    ) {
    }
}
