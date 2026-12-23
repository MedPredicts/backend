package kz.medpredict.prediction.validation;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import kz.medpredict.core.exception.InvalidModelResponseException;
import org.springframework.stereotype.Component;

@Component
public class FieldTypeValidators {
    private final Map<String, FieldTypeValidator> validatorsByType;

    public FieldTypeValidators(List<FieldTypeValidator> validators) {
        this.validatorsByType = validators.stream()
                .collect(Collectors.toUnmodifiableMap(FieldTypeValidator::type, Function.identity()));
    }

    public FieldTypeValidator forType(String type) {
        var validator = validatorsByType.get(type);
        if (validator == null) {
            throw new InvalidModelResponseException();
        }
        return validator;
    }
}
