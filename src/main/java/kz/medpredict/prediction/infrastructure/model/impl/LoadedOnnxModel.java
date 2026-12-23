package kz.medpredict.prediction.infrastructure.model.impl;

import ai.onnxruntime.OrtSession;
import kz.medpredict.prediction.infrastructure.model.ModelArtifactMetadata;
import kz.medpredict.prediction.model.dto.PredictionModelStatusResponse;

record LoadedOnnxModel(OrtSession session, ModelArtifactMetadata metadata, PredictionModelStatusResponse status) {
    static LoadedOnnxModel ready(OrtSession session, ModelArtifactMetadata metadata) {
        return new LoadedOnnxModel(session, metadata,
                new PredictionModelStatusResponse(true, "READY", metadata.info().getModelVersion(), false));
    }

    static LoadedOnnxModel unavailable(String state) {
        return new LoadedOnnxModel(null, null, new PredictionModelStatusResponse(false, state, null, false));
    }
}
