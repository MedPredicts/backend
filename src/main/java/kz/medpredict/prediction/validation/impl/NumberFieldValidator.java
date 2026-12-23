package kz.medpredict.prediction.validation.impl;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.Optional;
import kz.medpredict.core.exception.InvalidModelResponseException;
import kz.medpredict.core.i18n.MessageCode;
import kz.medpredict.prediction.model.dto.PredictionFieldResponse;
import kz.medpredict.prediction.validation.FieldTypeValidator;
import org.springframework.stereotype.Component;

@Component
public class NumberFieldValidator implements FieldTypeValidator {
    @Override
    public String type() {
        return "number";
    }

    @Override
    public void validateDefinition(PredictionFieldResponse field) {
        if (field.getUnit() == null || field.getUnit().isBlank()
                || !finiteOrAbsent(field.getMin()) || !finiteOrAbsent(field.getMax())
                || (field.getMin() != null && field.getMax() != null && field.getMin() > field.getMax())) {
            throw new InvalidModelResponseException();
        }
    }

    @Override
    public Optional<String> findInputError(JsonNode node, PredictionFieldResponse field) {
        if (!node.isNumber() || !Double.isFinite(node.doubleValue())) {
            return Optional.of(MessageCode.NUMBER_REQUIRED);
        }
        double value = node.doubleValue();
        boolean belowMinimum = field.getMin() != null && value < field.getMin();
        boolean aboveMaximum = field.getMax() != null && value > field.getMax();
        boolean fractionalInteger = Boolean.TRUE.equals(field.getInteger()) && value != Math.rint(value);
        return belowMinimum || aboveMaximum || fractionalInteger
                ? Optional.of(MessageCode.NUMBER_CONSTRAINTS) : Optional.empty();
    }

    @Override
    public Object toModelValue(JsonNode value) {
        return value.doubleValue();
    }

    private boolean finiteOrAbsent(Double value) {
        return value == null || Double.isFinite(value);
    }
}
