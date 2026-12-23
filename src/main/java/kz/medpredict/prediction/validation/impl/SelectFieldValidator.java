package kz.medpredict.prediction.validation.impl;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import kz.medpredict.core.exception.InvalidModelResponseException;
import kz.medpredict.core.i18n.MessageCode;
import kz.medpredict.prediction.model.dto.PredictionFieldResponse;
import kz.medpredict.prediction.validation.FieldTypeValidator;
import org.springframework.stereotype.Component;

@Component
public class SelectFieldValidator implements FieldTypeValidator {
    @Override
    public String type() {
        return "select";
    }

    @Override
    public void validateDefinition(PredictionFieldResponse field) {
        if (field.getOptions() == null || field.getOptions().isEmpty()) {
            throw new InvalidModelResponseException();
        }
        Set<String> values = new HashSet<>();
        for (var option : field.getOptions()) {
            if (option == null || !values.add(option.getValue())) {
                throw new InvalidModelResponseException();
            }
        }
    }

    @Override
    public Optional<String> findInputError(JsonNode value, PredictionFieldResponse field) {
        boolean allowed = value.isTextual()
                && field.getOptions().stream().anyMatch(option -> option.getValue().equals(value.textValue()));
        return allowed ? Optional.empty() : Optional.of(MessageCode.OPTION_INVALID);
    }

    @Override
    public Object toModelValue(JsonNode value) {
        return value.textValue();
    }
}
