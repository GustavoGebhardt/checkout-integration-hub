package dev.gustavogebhardt.hub.commerce.internal;

import dev.gustavogebhardt.hub.commerce.CommerceApi;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class CommerceController {

    private final CommerceService commerceService;

    public CommerceController(CommerceService commerceService) {
        this.commerceService = commerceService;
    }

    @PostMapping("/api/leads")
    public CommerceApi.LeadSnapshot lead(@Valid @RequestBody LeadRequest request) {
        return commerceService.captureLead(request.name(), request.email(), request.phone(), request.consent());
    }

    @PostMapping("/api/checkout")
    public CommerceService.CheckoutView checkout(@Valid @RequestBody CheckoutRequest request) {
        return commerceService.checkout(new CommerceService.CheckoutCommand(
                request.name(),
                request.email(),
                request.document(),
                request.method(),
                request.paymentToken(),
                request.demoScenario()
        ));
    }

    @GetMapping("/api/checkout/{publicCode}")
    public CommerceService.CheckoutView status(@PathVariable String publicCode) {
        return commerceService.checkoutStatus(publicCode);
    }

    @PostMapping("/api/sandbox/pix/{publicCode}/confirm")
    public CommerceService.CheckoutView confirmPix(@PathVariable String publicCode) {
        return commerceService.confirmSandboxPix(publicCode);
    }

    public record LeadRequest(
            @NotBlank @Size(max = 120) String name,
            @NotBlank @Email @Size(max = 180) String email,
            @Size(max = 40) String phone,
            @AssertTrue(message = "É preciso autorizar o contato.") boolean consent
    ) {
    }

    public record CheckoutRequest(
            @NotBlank @Size(max = 120) String name,
            @NotBlank @Email @Size(max = 180) String email,
            @Size(max = 20) String document,
            @NotBlank String method,
            String paymentToken,
            String demoScenario
    ) {
    }
}
