# Sherpa setup (Android assets)

## 1) Download a Russian Sherpa-ONNX model

Choose one compatible model layout:

- **Paraformer (recommended for low latency)**: `encoder.int8.onnx`, `decoder.int8.onnx`, `tokens.txt`
- **Transducer**: `encoder.int8.onnx`, `decoder.int8.onnx`, `joiner.int8.onnx`, `tokens.txt`
- **Zipformer2-CTC**: `model.int8.onnx`, `tokens.txt`

Search models in official Sherpa-ONNX model releases:
- https://github.com/k2-fsa/sherpa-onnx/releases

## 2) Put model files into project assets

Copy files to:

`app/src/main/assets/sherpa/asr/`

Example:

```text
app/src/main/assets/sherpa/asr/
  encoder.int8.onnx
  decoder.onnx
  joiner.int8.onnx
  tokens.txt
```

VAD in current runtime is heuristic energy-based (`EnergyVadManager`), not Silero ONNX.

## 3) Build and run

The app already uses `sherpa/asr` as default model path in `SpeechEngine.Config`.

## 4) Quality checklist

- Use 16kHz/mono models and input.
- Record in a quiet room.
- Avoid clipping: keep mic ~10-20 cm from mouth.
- Prefer headset microphone.
