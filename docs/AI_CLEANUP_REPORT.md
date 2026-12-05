# Veedu AI Cleanup Report

## Removed AI Infrastructure
- Removed `huggingface_hub>=2.6.0` from `backend/requirements.txt`.
- Removed `HuggingFaceAiProvider` and `OllamaAiProvider` from `backend/app/ai/providers.py`.
- Removed `HuggingFaceSpeechTransport` and `HuggingFaceVisionTransport` from `backend/app/ai/multimodal_service.py`.
- Removed obsolete environment variables (`HF_TOKEN`, `HF_LLM_MODEL`, `HF_LLM_PROVIDER`, `HF_SPEECH_MODEL`, `HF_SPEECH_PROVIDER`, `HF_VISION_MODEL`, `HF_VISION_PROVIDER`, `AI_REQUEST_TIMEOUT`) from `backend/app/core/config.py`, `backend/.env`, and `.env.example`.
- Removed stale UI references (`Qwen-VL`, `Hugging Face`) from `ReceiptScannerSheet.kt` and `VeeduAiScreen.kt`.

## Retained & Added Dependencies
- Added `google-genai>=1.0.0` (official Google GenAI Python SDK) to `backend/requirements.txt`.
- Added `com.google.mlkit:text-recognition:16.0.1` and `androidx.camera:camera-{camera2,lifecycle,view}:1.4.2` to `android/gradle/libs.versions.toml` and `android/app/build.gradle.kts` for on-device receipt OCR.
- Preserved all Firebase, Google Drive OAuth, WhatsApp/Telegram, and global Python packages.
