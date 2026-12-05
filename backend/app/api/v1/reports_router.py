from __future__ import annotations

from fastapi import APIRouter, Depends, Header, Query, Response

from app.core.security import AuthenticatedUser, get_current_user
from app.services.analytics_reports_service import AnalyticsReportsService

reports_router = APIRouter(prefix="/api/v1")


def get_reports_service() -> AnalyticsReportsService:
    raise RuntimeError("AnalyticsReportsService dependency not wired.")


@reports_router.get("/analytics/monthly")
def monthly_analytics(
    x_household_id: str = Header(...),
    user: AuthenticatedUser = Depends(get_current_user),
    svc: AnalyticsReportsService = Depends(get_reports_service),
):
    return {"success": True, "data": svc.get_monthly_analytics(x_household_id, user.uid)}


@reports_router.get("/analytics/forecast/inventory")
def forecast_inventory(
    x_household_id: str = Header(...),
    user: AuthenticatedUser = Depends(get_current_user),
    svc: AnalyticsReportsService = Depends(get_reports_service),
):
    return {"success": True, "data": svc.forecast_inventory_demand(x_household_id, user.uid)}


@reports_router.get("/reports/export")
def export_report(
    report_type: str = Query(default="monthly_household"),
    format: str = Query(default="csv"),
    x_household_id: str = Header(...),
    user: AuthenticatedUser = Depends(get_current_user),
    svc: AnalyticsReportsService = Depends(get_reports_service),
):
    content, media_type, filename = svc.export_report(x_household_id, user.uid, report_type, format)
    return Response(
        content=content,
        media_type=media_type,
        headers={"Content-Disposition": f'attachment; filename="{filename}"'},
    )


@reports_router.post("/notifications/intelligent-reminders")
def trigger_intelligent_reminders(
    x_household_id: str = Header(...),
    user: AuthenticatedUser = Depends(get_current_user),
    svc: AnalyticsReportsService = Depends(get_reports_service),
):
    return {"success": True, "data": svc.run_intelligent_reminders(x_household_id, user.uid)}
