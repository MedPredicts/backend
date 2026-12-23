package kz.medpredict.prediction.infrastructure.model.impl;

import ai.onnxruntime.OrtException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import kz.medpredict.core.exception.ServiceValidationException;
import kz.medpredict.prediction.infrastructure.model.ModelArtifactMetadataReader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("onnx & !demo")
public class OnnxModelLoader {
    private static final Logger LOG = LoggerFactory.getLogger(OnnxModelLoader.class);
    private final ObjectMapper objectMapper;
    private final ModelArtifactMetadataReader metadataReader;
    private final OnnxSessionFactory sessionFactory;
    private final String directory;
    private final String expectedVersion;

    public OnnxModelLoader(ObjectMapper objectMapper, ModelArtifactMetadataReader metadataReader,
            OnnxSessionFactory sessionFactory,
            @Value("${medpredict.model.directory}") String directory,
            @Value("${medpredict.model.expected-version:}") String expectedVersion) {
        this.objectMapper = objectMapper;
        this.metadataReader = metadataReader;
        this.sessionFactory = sessionFactory;
        this.directory = directory;
        this.expectedVersion = expectedVersion;
    }

    LoadedOnnxModel load() {
        String failureState = "UNAVAILABLE";
        try {
            var bundle = Path.of(directory);
            var modelPath = bundle.resolve("model.onnx");
            var metadataPath = bundle.resolve("metadata.json");
            if (!Files.isRegularFile(modelPath) || !Files.isRegularFile(metadataPath)) {
                return LoadedOnnxModel.unavailable(failureState);
            }
            failureState = "INVALID_ARTIFACT";
            var metadata = metadataReader.read(objectMapper.readTree(Files.readAllBytes(metadataPath)), expectedVersion);
            byte[] model = Files.readAllBytes(modelPath);
            if (!metadata.sha256().equals(sha256(model))) {
                throw new IllegalArgumentException("Model checksum mismatch");
            }
            return LoadedOnnxModel.ready(sessionFactory.create(model), metadata);
        } catch (IOException | OrtException | IllegalArgumentException | ServiceValidationException | LinkageError exception) {
            LOG.warn("Trained model is unavailable: invalid artifact or unsupported ONNX runtime");
            return LoadedOnnxModel.unavailable(failureState);
        }
    }

    private static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is required by the JVM", exception);
        }
    }
}
