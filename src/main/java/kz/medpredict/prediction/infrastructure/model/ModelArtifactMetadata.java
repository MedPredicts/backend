package kz.medpredict.prediction.infrastructure.model;

import java.util.List;
import java.util.Map;
import kz.medpredict.prediction.model.dto.PredictionModelInfoResponse;

public record ModelArtifactMetadata(PredictionModelInfoResponse info, String sha256, String disclaimer) {
    public static final List<String> FEATURE_ORDER = List.of("age", "sex", "bmi", "totalCholesterol", "glucose");
    public static final Map<String, Integer> SEX_ENCODING = Map.of("male", 0, "female", 1);
    public static final String INPUT_NAME = "features";
    public static final String OUTPUT_NAME = "predictedValue";
    public static final String PREDICTION_TYPE = "estimated_current_measurement";
}
