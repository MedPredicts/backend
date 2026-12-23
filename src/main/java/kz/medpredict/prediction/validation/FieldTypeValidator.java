package kz.medpredict.prediction.validation;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.Optional;
import kz.medpredict.prediction.model.dto.PredictionFieldResponse;

public interface FieldTypeValidator {
    String type();
    void validateDefinition(PredictionFieldResponse field);
    Optional<String> findInputError(JsonNode value, PredictionFieldResponse field);
    Object toModelValue(JsonNode value);
}
