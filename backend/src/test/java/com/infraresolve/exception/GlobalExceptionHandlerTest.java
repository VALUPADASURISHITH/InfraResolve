package com.infraresolve.exception;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@ExtendWith(OutputCaptureExtension.class)
class GlobalExceptionHandlerTest {

    private final MockMvc mockMvc = MockMvcBuilders
            .standaloneSetup(new FailingTestController())
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();

    @Test
    void fileStorageExceptionReturnsGenericErrorAndLogsSafeDiagnostic(CapturedOutput output) throws Exception {
        MvcResult result = mockMvc.perform(get("/test/errors/storage"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.message").value("Failed to process stored file"))
                .andExpect(jsonPath("$.errors").doesNotExist())
                .andReturn();

        assertThat(result.getResponse().getContentAsString())
                .doesNotContain("/var/private/uploads");
        assertThat(output.getOut())
                .contains("File storage failure: exceptionType=FileStorageException")
                .doesNotContain("/var/private/uploads");
    }

    @Test
    void unexpectedExceptionReturnsGenericErrorAndHidesSensitiveMessage(CapturedOutput output) throws Exception {
        MvcResult result = mockMvc.perform(get("/test/errors/unexpected"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.message").value("An unexpected error occurred"))
                .andExpect(jsonPath("$.errors").doesNotExist())
                .andReturn();

        assertThat(result.getResponse().getContentAsString())
                .doesNotContain("synthetic-db-secret")
                .doesNotContain("synthetic-csrf-token")
                .doesNotContain("JSESSIONID=SYNTHETIC123");
        assertThat(output.getOut())
                .contains("Unexpected internal server error: exceptionType=IllegalStateException")
                .doesNotContain("synthetic-db-secret")
                .doesNotContain("synthetic-csrf-token")
                .doesNotContain("JSESSIONID=SYNTHETIC123");
    }

    @Test
    void routineBadRequestDoesNotLogAsUnexpectedServerError(CapturedOutput output) throws Exception {
        mockMvc.perform(get("/test/errors/bad-request"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Invalid category"));

        assertThat(output.getOut())
                .doesNotContain("Unexpected internal server error")
                .doesNotContain("File storage failure");
    }

    @RestController
    static class FailingTestController {

        @GetMapping("/test/errors/storage")
        String storageError() {
            throw new FileStorageException("Disk write failed at /var/private/uploads");
        }

        @GetMapping("/test/errors/unexpected")
        String unexpectedError() {
            throw new IllegalStateException(
                    "Failure password=synthetic-db-secret csrf=synthetic-csrf-token JSESSIONID=SYNTHETIC123"
            );
        }

        @GetMapping("/test/errors/bad-request")
        String badRequest() {
            throw new BadRequestException("Invalid category");
        }
    }
}
