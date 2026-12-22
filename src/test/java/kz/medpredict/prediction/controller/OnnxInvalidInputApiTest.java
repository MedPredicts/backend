package kz.medpredict.prediction.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import kz.medpredict.prediction.infrastructure.model.ModelArtifactMetadataTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Uses a synthetic ONNX graph, so invalid-input behavior is checked without the trained bundle. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("onnx")
class OnnxInvalidInputApiTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String VALID =
            "{\"age\":52,\"sex\":\"male\",\"bmi\":27.4,\"totalCholesterol\":5.6,\"glucose\":5.9}";
    @TempDir static Path bundle;
    @Autowired MockMvc mvc;

    @DynamicPropertySource
    static void configureSyntheticBundle(DynamicPropertyRegistry registry) throws Exception {
        byte[] model;
        try (var resource = OnnxInvalidInputApiTest.class.getResourceAsStream("/onnx/synthetic-affine.onnx")) {
            model = resource.readAllBytes();
        }
        var metadata = (ObjectNode) JSON.readTree(ModelArtifactMetadataTest.METADATA);
        metadata.put("sha256", HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(model)));
        Files.write(bundle.resolve("model.onnx"), model);
        Files.write(bundle.resolve("metadata.json"), JSON.writeValueAsBytes(metadata));
        registry.add("medpredict.model.directory", bundle::toString);
    }

    @Test
    void validInputReachesTheOnnxModel() throws Exception {
        send(VALID).andExpect(status().isOk())
                .andExpect(jsonPath("$.modelVersion").value("synthetic-test-v1"))
                .andExpect(jsonPath("$.demo").value(false));
    }

    /** Domain bounds come from the synthetic metadata: age 18-79, bmi 10-60, cholesterol 1-12, glucose 2-20. */
    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
            "age|17", "age|80", "age|52.5", "age|\"52\"", "age|null",
            "sex|\"other\"", "sex|1", "sex|null",
            "bmi|9.9", "bmi|60.1", "bmi|\"27.4\"", "bmi|null",
            "totalCholesterol|0.9", "totalCholesterol|12.1", "totalCholesterol|true", "totalCholesterol|null",
            "glucose|1.9", "glucose|20.1", "glucose|[]", "glucose|null"})
    void invalidFieldValueReturns400WithTheFieldName(String field, String value) throws Exception {
        var input = (ObjectNode) JSON.readTree(VALID);
        input.set(field, JSON.readTree(value));
        expectFieldError(input, field);
    }

    @ParameterizedTest
    @ValueSource(strings = {"age", "sex", "bmi", "totalCholesterol", "glucose"})
    void missingFieldReturns400WithTheFieldName(String field) throws Exception {
        var input = (ObjectNode) JSON.readTree(VALID);
        input.remove(field);
        expectFieldError(input, field);
    }

    @ParameterizedTest
    @ValueSource(strings = {"[]", "{", "{\"age\":52,\"age\":53}", "{\"unknown\":1}"})
    void malformedRequestReturns400WithoutFieldErrors(String body) throws Exception {
        send(body).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.predictedValue").doesNotExist());
    }

    private void expectFieldError(ObjectNode input, String field) throws Exception {
        send(input.toString()).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fields.length()").value(1))
                .andExpect(jsonPath("$.fields[0].field").value(field))
                .andExpect(jsonPath("$.predictedValue").doesNotExist());
    }

    private ResultActions send(String body) throws Exception {
        return mvc.perform(post("/api/v1/predictions").contentType("application/json").content(body));
    }
}
