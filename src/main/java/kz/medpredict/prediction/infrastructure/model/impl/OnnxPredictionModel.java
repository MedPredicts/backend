package kz.medpredict.prediction.infrastructure.model.impl;

import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PreDestroy;
import java.util.Map;
import kz.medpredict.core.exception.ModelUnavailableException;
import kz.medpredict.prediction.infrastructure.model.ModelArtifactMetadata;
import kz.medpredict.prediction.infrastructure.model.PredictionModel;
import kz.medpredict.prediction.model.dto.PredictionModelInfoResponse;
import kz.medpredict.prediction.model.dto.PredictionModelStatusResponse;
import kz.medpredict.prediction.model.dto.PredictionResultResponse;
import kz.medpredict.prediction.validation.InputValidator;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("onnx & !demo")
public final class OnnxPredictionModel implements PredictionModel, AutoCloseable {
    private final LoadedOnnxModel model;
    private final OnnxSessionFactory sessionFactory;
    private final OnnxFeatureEncoder featureEncoder;
    private final ObjectMapper objectMapper;
    private final InputValidator inputValidator;

    public OnnxPredictionModel(OnnxModelLoader loader, OnnxSessionFactory sessionFactory,
            OnnxFeatureEncoder featureEncoder, ObjectMapper objectMapper, InputValidator inputValidator) {
        this.model = loader.load();
        this.sessionFactory = sessionFactory;
        this.featureEncoder = featureEncoder;
        this.objectMapper = objectMapper;
        this.inputValidator = inputValidator;
    }

    @Override
    public PredictionModelInfoResponse info() {
        requireReady();
        return model.metadata().info();
    }

    @Override
    public PredictionModelStatusResponse status() {
        return model.status();
    }

    @Override
    public PredictionResultResponse predict(Map<String, Object> input) {
        var info = info();
        var validated = inputValidator.validate(objectMapper.valueToTree(input), info);
        return new PredictionResultResponse(run(featureEncoder.encode(validated)), info.getUnit(), info.getModelVersion(),
                model.metadata().disclaimer(), ModelArtifactMetadata.PREDICTION_TYPE, false);
    }

    private float run(float[][] features) {
        try (var tensor = OnnxTensor.createTensor(OrtEnvironment.getEnvironment(), features);
                var result = model.session().run(Map.of(ModelArtifactMetadata.INPUT_NAME, tensor))) {
            Object value = result.get(ModelArtifactMetadata.OUTPUT_NAME).orElseThrow(ModelUnavailableException::new).getValue();
            if (!(value instanceof float[][] values) || values.length != 1 || values[0].length != 1
                    || !Float.isFinite(values[0][0])) {
                throw new ModelUnavailableException();
            }
            return values[0][0];
        } catch (OrtException exception) {
            throw new ModelUnavailableException();
        }
    }

    private void requireReady() {
        if (!model.status().isReady()) {
            throw new ModelUnavailableException();
        }
    }

    @PreDestroy
    @Override
    public void close() {
        if (model.status().isReady()) {
            sessionFactory.close(model.session());
        }
    }
}
