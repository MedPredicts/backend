package kz.medpredict.prediction.infrastructure.model.impl;

import ai.onnxruntime.NodeInfo;
import ai.onnxruntime.OnnxJavaType;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtException;
import ai.onnxruntime.OrtSession;
import ai.onnxruntime.TensorInfo;
import java.util.Map;
import kz.medpredict.prediction.infrastructure.model.ModelArtifactMetadata;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("onnx & !demo")
public class OnnxSessionFactory {
    private static final Logger LOG = LoggerFactory.getLogger(OnnxSessionFactory.class);

    public OrtSession create(byte[] model) throws OrtException {
        var environment = OrtEnvironment.getEnvironment();
        environment.setTelemetry(false);
        OrtSession session;
        try (var options = new OrtSession.SessionOptions()) {
            options.setIntraOpNumThreads(1);
            session = environment.createSession(model, options);
        }
        try {
            validateTensor(session.getInputInfo(), ModelArtifactMetadata.INPUT_NAME, ModelArtifactMetadata.FEATURE_ORDER.size());
            validateTensor(session.getOutputInfo(), ModelArtifactMetadata.OUTPUT_NAME, 1);
            return session;
        } catch (OrtException | RuntimeException | LinkageError exception) {
            close(session);
            throw exception;
        }
    }

    public void close(OrtSession session) {
        try {
            session.close();
        } catch (OrtException exception) {
            LOG.warn("ONNX session could not be closed");
        }
    }

    private static void validateTensor(Map<String, NodeInfo> nodes, String name, int width) {
        if (nodes.size() != 1 || !nodes.containsKey(name) || !(nodes.get(name).getInfo() instanceof TensorInfo tensor)
                || tensor.type != OnnxJavaType.FLOAT || tensor.getShape().length != 2
                || (tensor.getShape()[0] != -1 && tensor.getShape()[0] != 1) || tensor.getShape()[1] != width) {
            throw new IllegalArgumentException("Incompatible ONNX tensor schema");
        }
    }
}
