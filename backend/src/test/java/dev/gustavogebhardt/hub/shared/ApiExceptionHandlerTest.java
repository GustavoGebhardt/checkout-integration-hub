package dev.gustavogebhardt.hub.shared;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

class ApiExceptionHandlerTest {

    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new Probe())
            .setControllerAdvice(new ApiExceptionHandler())
            .build();

    @Test
    void clientMistakesAreNotServerErrors() throws Exception {
        mvc.perform(get("/probe/not-a-uuid"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_PARAMETER"));
        mvc.perform(post("/probe/" + UUID.randomUUID())).andExpect(status().isMethodNotAllowed());
    }

    @Test
    void unexpectedErrorsDoNotLeakTheirMessage() throws Exception {
        mvc.perform(get("/probe/" + UUID.randomUUID()))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.error.message").value("Não foi possível concluir a operação."));
    }

    @RestController
    static class Probe {

        @GetMapping("/probe/{id}")
        String probe(@PathVariable("id") UUID id) {
            throw new IllegalStateException("jdbc:postgresql://internal-host/hub");
        }
    }
}
