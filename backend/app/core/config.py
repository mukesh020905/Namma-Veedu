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

    # Veedu AI (Google Gemini API Free Tier — Backend Only)
    ai_enabled: bool = True
    ai_provider: str = "gemini"
    gemini_api_key: str = ""
    gemini_model: str = "gemini-3.1-flash-lite"
    ai_timeout_seconds: int = 60
    ai_max_output_tokens: int = 512
    ai_max_retries: int = 2
    ai_allow_paid_fallback: bool = False
    ai_daily_request_limit: int = 50

    # WhatsApp Cloud API & Telegram Bot API
    whatsapp_api_token: str = ""
    whatsapp_phone_number_id: str = ""
    whatsapp_verify_token: str = ""
    whatsapp_app_secret: str = ""
    telegram_bot_token: str = ""
    telegram_webhook_secret: str = ""


settings = Settings()
