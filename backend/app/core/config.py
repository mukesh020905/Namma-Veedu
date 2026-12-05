from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    model_config = SettingsConfigDict(env_file=".env", env_file_encoding="utf-8", extra="ignore")

    app_env: str = "development"
    app_cors_origins: str = "http://localhost:8000,http://10.0.2.2:8000"

    # Firebase
    firebase_enabled: bool = True
    firebase_project_id: str = ""
    database_provider: str = "firestore"
    google_application_credentials: str = ""
    firestore_emulator_host: str = ""
    firebase_auth_emulator_host: str = ""

    # Google Drive API v3 (OAuth 2.0 drive.file)
    google_oauth_client_id: str = ""
    google_oauth_client_secret: str = ""
    google_oauth_redirect_uri: str = "http://localhost:8000/api/v1/drive/oauth/callback"
    google_drive_enabled: bool = False
    google_drive_root_folder_id: str = ""
    drive_max_file_size_bytes: int = 10 * 1024 * 1024  # 10 MB

    # Hugging Face AI
    ai_enabled: bool = True
    ai_provider: str = "huggingface"
    hf_token: str = ""
    hf_llm_model: str = "Qwen/Qwen2.5-7B-Instruct"
    hf_llm_provider: str = "auto"
    hf_speech_model: str = "openai/whisper-large-v3-turbo"
    hf_speech_provider: str = "auto"
    hf_vision_model: str = "Qwen/Qwen2.5-VL-7B-Instruct"
    hf_vision_provider: str = "auto"
    ai_request_timeout: int = 120
    ai_max_output_tokens: int = 1024
    ai_daily_request_limit: int = 50

    # WhatsApp Cloud API & Telegram Bot API
    whatsapp_api_token: str = ""
    whatsapp_phone_number_id: str = ""
    whatsapp_verify_token: str = ""
    whatsapp_app_secret: str = ""
    telegram_bot_token: str = ""
    telegram_webhook_secret: str = ""


settings = Settings()
