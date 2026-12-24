package kz.medpredict.prediction.controller;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("demo")
@ExtendWith(OutputCaptureExtension.class)
class ErrorResponseFormatTest {
    private static final String VALID_BODY =
            "{\"age\":52,\"sex\":\"male\",\"bmi\":27.4,\"totalCholesterol\":5.6,\"glucose\":5.9}";

    @Autowired
    private MockMvc mvc;

    @ParameterizedTest
    @ValueSource(strings = {"text/plain", "text/html", "application/xml", "not-a-media-type"})
    void errorsAreJsonForEveryAcceptHeader(String accept) throws Exception {
        expectJsonError(send(accept, "{\"age\":}"), 400, "INVALID_REQUEST");
        expectJsonError(send(accept, "{\"unknown\":1}"), 400, "INVALID_REQUEST");
        expectJsonError(send(accept, "{}"), 400, "VALIDATION_ERROR");
        expectJsonError(send(accept, VALID_BODY), 406, "INVALID_REQUEST");
    }

    @ParameterizedTest
    @ValueSource(strings = {"application/json", "text/plain", "text/html"})
    void malformedInputIsNeverLogged(String accept, CapturedOutput output) throws Exception {
        send(accept, "{\"age\":privatevalue}").andExpect(status().isBadRequest());
        send(accept, "{\"privatekey\":1,\"privatekey\":2}").andExpect(status().isBadRequest());
        assertThat(output.getAll()).doesNotContain("privatevalue", "privatekey");
    }

    @Test
    void jsonClientsStillReceivePredictions() throws Exception {
        send("application/json", VALID_BODY).andExpect(status().isOk())
                .andExpect(jsonPath("$.predictedValue").value(134.2));
    }

    private ResultActions send(String accept, String body) throws Exception {
        return mvc.perform(post("/api/v1/predictions").contentType("application/json")
                .header("Accept", accept).content(body));
    }

    private static void expectJsonError(ResultActions result, int status, String error) throws Exception {
        result.andExpect(status().is(status))
                .andExpect(content().contentType("application/json"))
                .andExpect(jsonPath("$.error").value(error));
    }
}
