from fastapi import FastAPI
from fastapi.middleware.cors import CORSMiddleware

from app.ai.multimodal_service import MultimodalAiService, SpeechTransport, VisionTransport
from app.ai.providers import BaseAiProvider
from app.ai.veedu_ai_service import VeeduAiService
from app.api.v1 import ai_router, chat_router, finance_router, notifications_router, ops_router, reports_router, router as v1_router
from app.core.config import settings
from app.core.firebase import DocumentStore, FirebaseAdminBackend, FirebaseTokenVerifier, InMemoryDocumentStore
from app.core.security import get_token_verifier
from app.integrations.fcm import FcmService, FcmTransport
from app.integrations.google_drive import DriveApiTransport, GoogleDriveService
from app.integrations.telegram_bot import TelegramService, TelegramTransport
from app.integrations.whatsapp_cloud import WhatsAppService, WhatsAppTransport
from app.services.analytics_reports_service import AnalyticsReportsService
from app.services.backup_service import BackupService
from app.services.chat_service import ChatService, WebSocketConnectionManager
from app.services.finance_service import FinanceService
from app.services.household_ops_service import HouseholdOpsService
from app.services.household_service import HouseholdService
from app.services.notification_service import NotificationService


def create_app(
    token_verifier: FirebaseTokenVerifier | None = None,
    store: DocumentStore | None = None,
    drive_transport: DriveApiTransport | None = None,
    fcm_transport: FcmTransport | None = None,
    whatsapp_transport: WhatsAppTransport | None = None,
    telegram_transport: TelegramTransport | None = None,
    ai_provider: BaseAiProvider | None = None,
    speech_transport: SpeechTransport | None = None,
    vision_transport: VisionTransport | None = None,
) -> FastAPI:
    app = FastAPI(title="NAMBA VEEDU API", version="0.2.0")

    origins = [o.strip() for o in settings.app_cors_origins.split(",") if o.strip()]
    app.add_middleware(
        CORSMiddleware,
        allow_origins=origins,
        allow_credentials=True,
        allow_methods=["*"],
        allow_headers=["*"],
    )

    if token_verifier is None or store is None:
        if settings.firebase_enabled and (
            settings.firebase_project_id or settings.google_application_credentials or settings.firestore_emulator_host
        ):
            fb = FirebaseAdminBackend(
                project_id=settings.firebase_project_id,
                credentials_path=settings.google_application_credentials,
            )
            token_verifier = token_verifier or fb
            store = store or fb
        else:
            mem = InMemoryDocumentStore()
            store = store or mem
            if token_verifier is None:
                raise RuntimeError(
                    "Firebase is not configured. Set FIREBASE_PROJECT_ID / GOOGLE_APPLICATION_CREDENTIALS or FIRESTORE_EMULATOR_HOST."
                )

    household_svc = HouseholdService(store=store)
    drive_svc = GoogleDriveService(store=store, transport=drive_transport)
    backup_svc = BackupService(store=store, house_svc=household_svc, drive_svc=drive_svc)
    finance_svc = FinanceService(store=store, house_svc=household_svc)
    ops_svc = HouseholdOpsService(store=store, house_svc=household_svc, finance_svc=finance_svc)
    fcm_svc = FcmService(store=store, transport=fcm_transport)
    ws_mgr = WebSocketConnectionManager()
    chat_svc = ChatService(store=store, house_svc=household_svc, fcm_svc=fcm_svc, ws_manager=ws_mgr)
    wa_svc = WhatsAppService(store=store, transport=whatsapp_transport)
    tg_svc = TelegramService(store=store, transport=telegram_transport)
    notif_svc = NotificationService(store=store, house_svc=household_svc, fcm_svc=fcm_svc, wa_svc=wa_svc, tg_svc=tg_svc)
    ai_svc = VeeduAiService(store=store, house_svc=household_svc, finance_svc=finance_svc, ops_svc=ops_svc, provider=ai_provider)
    mm_svc = MultimodalAiService(
        store=store,
        house_svc=household_svc,
        finance_svc=finance_svc,
        speech_transport=speech_transport,
        vision_transport=vision_transport,
    )
    reports_svc = AnalyticsReportsService(
        store=store,
        house_svc=household_svc,
        finance_svc=finance_svc,
        ops_svc=ops_svc,
        notif_svc=notif_svc,
    )

    app.dependency_overrides[get_token_verifier] = lambda: token_verifier
    app.dependency_overrides[v1_router.get_household_service] = lambda: household_svc
    app.dependency_overrides[v1_router.get_drive_service] = lambda: drive_svc
    app.dependency_overrides[v1_router.get_backup_service] = lambda: backup_svc
    app.dependency_overrides[finance_router.get_finance_service] = lambda: finance_svc
    app.dependency_overrides[ops_router.get_ops_service] = lambda: ops_svc
    app.dependency_overrides[chat_router.get_chat_service] = lambda: chat_svc
    app.dependency_overrides[chat_router.get_fcm_service] = lambda: fcm_svc
    app.dependency_overrides[chat_router.get_ws_manager] = lambda: ws_mgr
    app.dependency_overrides[chat_router.get_house_service_for_ws] = lambda: household_svc
    app.dependency_overrides[notifications_router.get_notification_service] = lambda: notif_svc
    app.dependency_overrides[notifications_router.get_whatsapp_service] = lambda: wa_svc
    app.dependency_overrides[notifications_router.get_telegram_service] = lambda: tg_svc
    app.dependency_overrides[notifications_router.get_house_svc_for_notif] = lambda: household_svc
    app.dependency_overrides[notifications_router.get_finance_svc_for_notif] = lambda: finance_svc
    app.dependency_overrides[ai_router.get_veedu_ai_service] = lambda: ai_svc
    app.dependency_overrides[ai_router.get_multimodal_service] = lambda: mm_svc
    app.dependency_overrides[reports_router.get_reports_service] = lambda: reports_svc

    app.include_router(v1_router.router)
    app.include_router(finance_router.finance_router)
    app.include_router(ops_router.ops_router)
    app.include_router(chat_router.chat_router)
    app.include_router(notifications_router.notifications_router)
    app.include_router(ai_router.ai_router)
    app.include_router(reports_router.reports_router)

    @app.get("/health")
    def health():
        return {"status": "ok", "phase": 9, "database": settings.database_provider}

    @app.get("/ready")
    def ready():
        try:
            ok = store.ping() if hasattr(store, "ping") else True
            return {"status": "ready" if ok else "degraded", "firebase_enabled": settings.firebase_enabled, "project_id": settings.firebase_project_id}
        except Exception as exc:
            from fastapi import HTTPException
            raise HTTPException(status_code=503, detail={"status": "not_ready", "error": str(exc)}) from exc

    return app
