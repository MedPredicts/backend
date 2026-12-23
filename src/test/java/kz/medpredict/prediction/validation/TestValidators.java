package kz.medpredict.prediction.validation;

import jakarta.validation.Validator;
import java.util.List;
import kz.medpredict.prediction.validation.impl.NumberFieldValidator;
import kz.medpredict.prediction.validation.impl.SelectFieldValidator;

public final class TestValidators {
    private static final FieldTypeValidators FIELD_TYPES =
            new FieldTypeValidators(List.of(new NumberFieldValidator(), new SelectFieldValidator()));

    private TestValidators() {
    }

    public static InputValidator input() {
        return new InputValidator(FIELD_TYPES);
    }

    public static ModelMetadataValidator metadata(Validator beanValidator) {
        return new ModelMetadataValidator(beanValidator, FIELD_TYPES);
    }
}
