package kz.medpredict.prediction.validation;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import kz.medpredict.core.exception.InputValidationException;
import kz.medpredict.core.exception.InvalidRequestException;
import kz.medpredict.core.exception.dto.FieldValidationErrorResponse;
import kz.medpredict.core.i18n.MessageCode;
import kz.medpredict.prediction.model.dto.PredictionFieldResponse;
import kz.medpredict.prediction.model.dto.PredictionModelInfoResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class InputValidator {
    private final FieldTypeValidators typeValidators;

    public Map<String, Object> validate(JsonNode body, PredictionModelInfoResponse metadata) {
        validateObjectAndKeys(body, metadata);
        List<FieldValidationErrorResponse> errors = new ArrayList<>();
        Map<String, Object> values = new LinkedHashMap<>();
        for (var field : metadata.getFields()) {
            JsonNode value = body.get(field.getKey());
            if (value == null) {
                if (field.isRequired()) {
                    errors.add(new FieldValidationErrorResponse(field.getKey(), MessageCode.FIELD_REQUIRED));
                }
                continue;
            }
            var typeValidator = typeValidators.forType(field.getType());
            typeValidator.findInputError(value, field).ifPresentOrElse(
                    error -> errors.add(new FieldValidationErrorResponse(field.getKey(), error)),
                    () -> values.put(field.getKey(), typeValidator.toModelValue(value)));
        }
        if (!errors.isEmpty()) {
            throw new InputValidationException(errors);
        }
        return Collections.unmodifiableMap(values);
    }

    private void validateObjectAndKeys(JsonNode body, PredictionModelInfoResponse metadata) {
        if (body == null || !body.isObject()) {
            throw new InvalidRequestException();
        }
        Set<String> knownKeys = metadata.getFields().stream()
                .map(PredictionFieldResponse::getKey).collect(Collectors.toSet());
        var keys = body.fieldNames();
        while (keys.hasNext()) {
            if (!knownKeys.contains(keys.next())) {
                throw new InvalidRequestException();
            }
        }
    }
}
