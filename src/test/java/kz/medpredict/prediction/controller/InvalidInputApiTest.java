package kz.medpredict.prediction.controller;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import kz.medpredict.prediction.infrastructure.model.PredictionModel;
import kz.medpredict.prediction.model.dto.PredictionFieldOptionResponse;
import kz.medpredict.prediction.model.dto.PredictionFieldResponse;
import kz.medpredict.prediction.model.dto.PredictionModelInfoResponse;
import kz.medpredict.prediction.model.dto.PredictionResultResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class InvalidInputApiTest {
    private static final String NUMBER_REQUIRED = "A finite number is required.";
    private static final String NUMBER_CONSTRAINTS = "The value does not meet the field constraints.";
    private static final String OPTION_INVALID = "Select a valid option.";

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private PredictionModel model;

    @BeforeEach
    void configureSyntheticBoundedSchema() {
        when(model.info()).thenReturn(new PredictionModelInfoResponse("Synthetic target", "units", 1, "test-v1",
                List.of(new PredictionFieldResponse("count", "Count", "number", true, "units", 1.0, 10.0, true, null),
                        new PredictionFieldResponse("ratio", "Ratio", "number", true, "units", 0.5, 2.5, null, null),
                        new PredictionFieldResponse("category", "Category", "select", true, null, null, null, null,
                                List.of(new PredictionFieldOptionResponse("a", "A"),
                                        new PredictionFieldOptionResponse("b", "B"))),
                        new PredictionFieldResponse("extra", "Extra", "number", false, "units",
                                0.0, null, null, null))));
        when(model.predict(anyMap())).thenReturn(new PredictionResultResponse(5, "units", "test-v1", "Test"));
    }

    @ParameterizedTest
    @CsvSource({"1,0.5", "10,2.5", "10.0,1", "1e1,5e-1"})
    void inclusiveBoundsAreAccepted(String count, String ratio) throws Exception {
        send(body(count, ratio, "\"a\"")).andExpect(status().isOk());
        verify(model).predict(Map.of("count", Double.valueOf(count), "ratio", Double.valueOf(ratio), "category", "a"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "0.999", "11", "10.001", "-5", "5.5", "1e300"})
    void integerFieldRejectsOutOfRangeAndFractionalNumbers(String value) throws Exception {
        expectFieldError(send(body(value, "1", "\"a\"")), "count", NUMBER_CONSTRAINTS);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0.499", "2.501", "-1", "0"})
    void decimalFieldRejectsOutOfRangeNumbers(String value) throws Exception {
        expectFieldError(send(body("5", value, "\"a\"")), "ratio", NUMBER_CONSTRAINTS);
    }

    @ParameterizedTest
    @ValueSource(strings = {"\"1\"", "\"\"", "\"NaN\"", "true", "false", "[1]", "{\"value\":1}", "-1e999", "null"})
    void numberFieldRejectsOtherTypesAndNonFiniteNumbers(String value) throws Exception {
        expectFieldError(send(body("5", value, "\"a\"")), "ratio", NUMBER_REQUIRED);
    }

    @ParameterizedTest
    @ValueSource(strings = {"\"A\"", "\"\"", "\" a\"", "\"a \"", "\"c\"", "0", "true", "[\"a\"]", "{\"value\":\"a\"}", "null"})
    void selectFieldRequiresAnExactOptionValue(String value) throws Exception {
        expectFieldError(send(body("5", "1", value)), "category", OPTION_INVALID);
    }

    @ParameterizedTest
    @CsvSource({"-1," + NUMBER_CONSTRAINTS, "null," + NUMBER_REQUIRED, "'\"1\"'," + NUMBER_REQUIRED})
    void optionalFieldIsValidatedWhenPresent(String value, String message) throws Exception {
        String body = "{\"count\":5,\"ratio\":1,\"category\":\"a\",\"extra\":" + value + "}";
        expectFieldError(send(body), "extra", message);
    }

    @Test
    void everyInvalidFieldIsReportedOnceWithItsOwnMessage() throws Exception {
        send("{\"count\":99,\"ratio\":\"1\",\"extra\":-1}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fields.length()").value(4))
                .andExpect(jsonPath("$.fields[?(@.field=='count')].message").value(NUMBER_CONSTRAINTS))
                .andExpect(jsonPath("$.fields[?(@.field=='ratio')].message").value(NUMBER_REQUIRED))
                .andExpect(jsonPath("$.fields[?(@.field=='category')].message").value("This field is required."))
                .andExpect(jsonPath("$.fields[?(@.field=='extra')].message").value(NUMBER_CONSTRAINTS));
        verify(model, never()).predict(anyMap());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "", "   ", "5", "\"text\"", "true",
            "{\"count\":5,}", "{'count':5}", "{count:5}", "{\"count\":05}", "{\"count\":+5}", "{\"count\":0x5}",
            "{\"count\":Infinity}", "{\"count\":}", "{\"count\":5 /* comment */}", "{\"count\":5} trailing",
            "{\"Count\":5}", "{\"count \":5}", "{\"\":5}", "{\"__proto__\":5}", "{\"values\":{\"count\":5}}"})
    void malformedBodyOrUnknownKeyIsAGeneralError(String body) throws Exception {
        expectGeneralError(send(body));
    }

    @ParameterizedTest
    @MethodSource("bodiesBeyondParserLimits")
    void bodyBeyondParserLimitsIsAGeneralError(String body) throws Exception {
        expectGeneralError(send(body));
    }

    static Stream<String> bodiesBeyondParserLimits() {
        return Stream.of("{\"count\":" + "[".repeat(1_001) + "]".repeat(1_001) + "}",
                "{\"count\":" + "9".repeat(1_001) + "}");
    }

    @Test
    void invalidUtf8IsAGeneralError() throws Exception {
        byte[] body = body("5", "1", "\"?\"").getBytes(StandardCharsets.ISO_8859_1);
        for (int i = 0; i < body.length; i++) {
            if (body[i] == '?') {
                body[i] = (byte) 0xFF;
            }
        }
        expectGeneralError(mvc.perform(post("/api/v1/predictions").contentType("application/json")
                .header("Accept-Language", "en").content(body)));
    }

    @Test
    void missingContentTypeIsUnsupported() throws Exception {
        mvc.perform(post("/api/v1/predictions").header("Accept-Language", "en").content(body("5", "1", "\"a\"")))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.error").value("INVALID_REQUEST"));
        verify(model, never()).predict(anyMap());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"count\":5,\"ratio\":1,\"category\":\"private-text\"}",
            "{\"count\":\"private-text\",\"ratio\":1,\"category\":\"a\"}",
            "{\"count\":5,\"ratio\":1,\"category\":\"${private-text}\"}",
            "{\"private-text\":1}", "{\"count\":private-text}"})
    void errorsNeverEchoSubmittedInput(String body) throws Exception {
        send(body).andExpect(status().isBadRequest())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(content().string(not(containsString("private-text"))));
        verify(model, never()).predict(anyMap());
    }

    private static String body(String count, String ratio, String category) {
        return "{\"count\":" + count + ",\"ratio\":" + ratio + ",\"category\":" + category + "}";
    }

    private ResultActions send(String body) throws Exception {
        return mvc.perform(post("/api/v1/predictions").contentType("application/json")
                .header("Accept-Language", "en").content(body));
    }

    private void expectFieldError(ResultActions result, String field, String message) throws Exception {
        result.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fields.length()").value(1))
                .andExpect(jsonPath("$.fields[0].field").value(field))
                .andExpect(jsonPath("$.fields[0].message").value(message));
        verify(model, never()).predict(anyMap());
    }

    private void expectGeneralError(ResultActions result) throws Exception {
        result.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.message").value("Expected a JSON object with supported fields and valid values."))
                .andExpect(jsonPath("$.fields").doesNotExist());
        verify(model, never()).predict(anyMap());
    }
}
