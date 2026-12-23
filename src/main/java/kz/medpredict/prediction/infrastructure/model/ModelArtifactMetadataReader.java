package kz.medpredict.prediction.infrastructure.model;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import kz.medpredict.prediction.model.dto.PredictionFieldOptionResponse;
import kz.medpredict.prediction.model.dto.PredictionFieldResponse;
import kz.medpredict.prediction.model.dto.PredictionModelInfoResponse;
import kz.medpredict.prediction.validation.ModelMetadataValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ModelArtifactMetadataReader {
    private static final String TARGET_UNIT = "мм рт. ст.";
    private static final Map<String, String> UNITS = Map.of(
            "age", "лет", "bmi", "кг/м²", "totalCholesterol", "ммоль/л", "glucose", "ммоль/л");
    private final ModelMetadataValidator validator;

    public ModelArtifactMetadata read(JsonNode root, String expectedVersion) {
        require(root != null && root.isObject() && hasInt(root, "schemaVersion", 1));
        String version = readVersion(root, expectedVersion);
        String hash = text(root, "sha256");
        require(hash.matches("[a-f0-9]{64}"));
        requireModelContract(root);
        var fields = readFields(root);
        require(TARGET_UNIT.equals(text(root, "unit")));
        require(root.path("decimalPlaces").isInt());
        var info = new PredictionModelInfoResponse(text(root, "indicatorName"), TARGET_UNIT,
                root.path("decimalPlaces").intValue(), version, fields, ModelArtifactMetadata.PREDICTION_TYPE, false);
        validator.validate(info);
        return new ModelArtifactMetadata(info, hash, text(root, "disclaimer"));
    }

    private static String readVersion(JsonNode root, String expectedVersion) {
        String version = text(root, "modelVersion");
        require(version.matches("[A-Za-z0-9][A-Za-z0-9._-]{0,127}"));
        require(expectedVersion.isBlank() || expectedVersion.equals(version));
        return version;
    }

    private static void requireModelContract(JsonNode root) {
        require(ModelArtifactMetadata.INPUT_NAME.equals(text(root, "inputName"))
                && ModelArtifactMetadata.OUTPUT_NAME.equals(text(root, "outputName")));
        require(ModelArtifactMetadata.PREDICTION_TYPE.equals(text(root, "predictionType")));
        require(!booleanValue(root, "demo"));
        var encoding = root.path("sexEncoding");
        require(encoding.isObject() && encoding.size() == ModelArtifactMetadata.SEX_ENCODING.size());
        ModelArtifactMetadata.SEX_ENCODING.forEach((category, code) -> require(hasInt(encoding, category, code)));
    }

    private static List<PredictionFieldResponse> readFields(JsonNode root) {
        var featureOrder = ModelArtifactMetadata.FEATURE_ORDER;
        var order = root.path("featureOrder");
        require(order.isArray() && order.size() == featureOrder.size());
        var fields = root.path("fields");
        require(fields.isArray() && fields.size() == featureOrder.size());
        List<PredictionFieldResponse> definitions = new ArrayList<>();
        for (int index = 0; index < featureOrder.size(); index++) {
            String key = featureOrder.get(index);
            require(order.get(index).isTextual() && key.equals(order.get(index).textValue()));
            var field = fields.get(index);
            require(key.equals(text(field, "key")) && booleanValue(field, "required"));
            definitions.add("sex".equals(key) ? readSelect(field, key) : readNumber(field, key));
        }
        return definitions;
    }

    private static PredictionFieldResponse readSelect(JsonNode field, String key) {
        require("select".equals(text(field, "type")));
        var options = field.path("options");
        require(options.isArray() && options.size() == 2);
        List<PredictionFieldOptionResponse> categories = new ArrayList<>();
        for (var option : options) {
            categories.add(new PredictionFieldOptionResponse(text(option, "value"), text(option, "label")));
        }
        require(categories.stream().map(PredictionFieldOptionResponse::getValue).toList().equals(List.of("male", "female")));
        return new PredictionFieldResponse(key, text(field, "label"), "select", true, null, null, null, null, categories);
    }

    private static PredictionFieldResponse readNumber(JsonNode field, String key) {
        String unit = UNITS.get(key);
        require("number".equals(text(field, "type")) && unit.equals(text(field, "unit")));
        double min = finiteNumber(field, "min");
        double max = finiteNumber(field, "max");
        require(min <= max && min >= -Float.MAX_VALUE && max <= Float.MAX_VALUE);
        Boolean integer = field.hasNonNull("integer") ? booleanValue(field, "integer") : null;
        require(!"age".equals(key) || Boolean.TRUE.equals(integer));
        return new PredictionFieldResponse(key, text(field, "label"), "number", true, unit, min, max, integer, null);
    }

    private static boolean hasInt(JsonNode node, String key, int expected) {
        return node.path(key).isInt() && node.path(key).intValue() == expected;
    }

    private static String text(JsonNode node, String key) {
        require(node.path(key).isTextual() && !node.path(key).textValue().isBlank());
        return node.path(key).textValue();
    }

    private static double finiteNumber(JsonNode node, String key) {
        require(node.path(key).isNumber() && Double.isFinite(node.path(key).doubleValue()));
        return node.path(key).doubleValue();
    }

    private static boolean booleanValue(JsonNode node, String key) {
        require(node.path(key).isBoolean());
        return node.path(key).booleanValue();
    }

    private static void require(boolean condition) {
        if (!condition) {
            throw new IllegalArgumentException("Incompatible model artifact metadata");
        }
    }
}
