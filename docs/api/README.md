# MedPredict API examples

[openapi.json](openapi.json) is the specification exported from `/v3/api-docs` of a running backend. The example responses were recorded from the Docker container with the `MedPredict-SBP-mlp-v3` model; the 503 response was recorded from the same container without model files. All input values are synthetic.

| Case | Status | Request | Response |
|---|---|---|---|
| Model metadata | 200 | `GET /api/v1/model/info` | [response](examples/model-info-200-response.json) |
| Successful prediction | 200 | [request](examples/prediction-200-request.json) | [response](examples/prediction-200-response.json) |
| Invalid field values | 400 | [request](examples/prediction-400-validation-request.json) | [response](examples/prediction-400-validation-response.json) |
| Malformed JSON | 400 | [request](examples/prediction-400-malformed-request.txt) | [response](examples/prediction-400-malformed-response.json) |
| Model not available | 503 | [request](examples/prediction-503-request.json) | [response](examples/prediction-503-response.json) |

Prediction requests go to `POST /api/v1/predictions`. The order of entries in `fields` is not guaranteed.

## Repeat the examples

Start the backend as described in [Run with Docker](../../README.md#run-with-docker), then run from the repository root:

```sh
curl -i http://localhost:8080/api/v1/predictions \
  -H 'Content-Type: application/json' -H 'Accept-Language: en' \
  --data-binary @docs/api/examples/prediction-200-request.json
```

On Windows PowerShell use `curl.exe` and write the command on one line. For the 503 example, start the backend without model files.

## Update the specification

After changing the API, export the specification again from the running backend:

```sh
curl -s http://localhost:8080/v3/api-docs | python3 -m json.tool --no-ensure-ascii > docs/api/openapi.json
```
