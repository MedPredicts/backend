package kz.medpredict.prediction.infrastructure.model.impl;

import java.util.Map;
import kz.medpredict.prediction.infrastructure.model.ModelArtifactMetadata;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("onnx & !demo")
public class OnnxFeatureEncoder {
    public float[][] encode(Map<String, Object> input) {
        var order = ModelArtifactMetadata.FEATURE_ORDER;
        float[][] features = new float[1][order.size()];
        for (int index = 0; index < order.size(); index++) {
            features[0][index] = encodeValue(input.get(order.get(index)));
        }
        return features;
    }

    private float encodeValue(Object value) {
        return value instanceof Number number ? number.floatValue()
                : ModelArtifactMetadata.SEX_ENCODING.get((String) value);
    }
}
