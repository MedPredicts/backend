package kz.medpredict.prediction.validation;

import jakarta.validation.Validator;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;
import kz.medpredict.core.exception.InvalidModelResponseException;
import kz.medpredict.prediction.model.dto.PredictionModelInfoResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ModelMetadataValidator {
    private static final Pattern FIELD_KEY = Pattern.compile("[a-zA-Z][a-zA-Z0-9_]*");
    private static final Set<String> RESERVED_KEYS = Set.of("constructor", "prototype", "__proto__");
    private final Validator beanValidator;
    private final FieldTypeValidators typeValidators;

    public void validate(PredictionModelInfoResponse metadata) {
        if (metadata == null || !beanValidator.validate(metadata).isEmpty()) {
            throw new InvalidModelResponseException();
        }
        Set<String> keys = new HashSet<>();
        for (var field : metadata.getFields()) {
            if (field == null || !FIELD_KEY.matcher(field.getKey()).matches()
                    || RESERVED_KEYS.contains(field.getKey()) || !keys.add(field.getKey())) {
                throw new InvalidModelResponseException();
            }
            typeValidators.forType(field.getType()).validateDefinition(field);
        }
    }
}
