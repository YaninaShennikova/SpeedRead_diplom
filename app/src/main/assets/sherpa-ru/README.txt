Place Sherpa-ONNX Russian model files in this directory.
Expected default path for SherpaSpeechEngine: assets/sherpa-ru

Supported layouts:

1) Paraformer (streaming)
- encoder.int8.onnx
- decoder.int8.onnx
- tokens.txt

2) Transducer (streaming)
- encoder.int8.onnx
- decoder.int8.onnx
- joiner.int8.onnx
- tokens.txt

3) Zipformer2-CTC (streaming)
- model.int8.onnx
- tokens.txt

Tips for better quality:
- Use a model that matches language/task (Russian ASR).
- Keep sample rate 16kHz mono.
- Prefer quieter environment and a headset mic.
