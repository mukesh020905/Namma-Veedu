from __future__ import annotations

import csv
import io
from typing import Any

from app.core.errors import bad_request
from app.core.firebase import DocumentStore, utc_now
from app.schemas.phase6 import DispatchNotificationRequest
from app.services.finance_service import FinanceService
from app.services.household_ops_service import HouseholdOpsService
from app.services.household_service import HouseholdService
from app.services.notification_service import NotificationService

REPORT_TYPES = {
    "monthly_household",
    "individual_expense",
    "settlement",
    "grocery",
    "food",
    "task_completion",
    "utility_bill",
}


def _build_simple_pdf(title: str, lines: list[str]) -> bytes:
    """Generates a valid PDF 1.4 document with zero external binary dependencies."""
    escaped = []
    for line in [title, "-" * 48, *lines[:40]]:
        safe = line.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)")
        escaped.append(safe)
    text_cmds = ["BT", "/F1 11 Tf", "50 760 Td", "15 TL"]
    for idx, ln in enumerate(escaped):
        text_cmds.append(f"({ln}) Tj" if idx == 0 else f"T* ({ln}) Tj")
    text_cmds.append("ET")
    stream_bytes = "\n".join(text_cmds).encode("latin-1", errors="replace")

    objs = [
        b"1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n",
        b"2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n",
        b"3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Contents 4 0 R /Resources << /Font << /F1 5 0 R >> >> >>\nendobj\n",
        f"4 0 obj\n<< /Length {len(stream_bytes)} >>\nstream\n".encode("ascii") + stream_bytes + b"\nendstream\nendobj\n",
        b"5 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>\nendobj\n",
    ]
    out = bytearray(b"%PDF-1.4\n")
    offsets = [0]
    for obj in objs:
        offsets.append(len(out))
        out.extend(obj)
    xref_pos = len(out)
    out.extend(f"xref\n0 {len(objs) + 1}\n0000000000 65535 f \n".encode("ascii"))
    for off in offsets[1:]:
        out.extend(f"{off:010d} 00000 n \n".encode("ascii"))
    out.extend(f"trailer\n<< /Size {len(objs) + 1} /Root 1 0 R >>\nstartxref\n{xref_pos}\n%%EOF\n".encode("ascii"))
    return bytes(out)


class AnalyticsReportsService:
    def __init__(
        self,
        store: DocumentStore,
        house_svc: HouseholdService,
        finance_svc: FinanceService,
        ops_svc: HouseholdOpsService,
        notif_svc: NotificationService,
    ) -> None:
        self._store = store
        self._house = house_svc
        self._finance = finance_svc
        self._ops = ops_svc
        self._notif = notif_svc

    def get_monthly_analytics(self, household_id: str, uid: str) -> dict[str, Any]:
        self._house.require_active_member(household_id, uid)
        expenses = [
            e for e in self._finance.list_expenses(household_id, uid)
            if e.get("status") == "ACTIVE"
        ]
        by_category: dict[str, int] = {}
        by_member_paid: dict[str, int] = {}
        total_paise = 0
        for e in expenses:
            amt = int(e["amount_paise"])
            total_paise += amt
            cat = e["category"]
            payer = e["paid_by_uid"]
            by_category[cat] = by_category.get(cat, 0) + amt
            by_member_paid[payer] = by_member_paid.get(payer, 0) + amt

        tasks = self._store.query_collection(f"households/{household_id}/tasks", limit=200)
        completed_tasks = sum(1 for t in tasks if t.get("status") == "COMPLETED")
        return {
            "total_spend_paise": total_paise,
            "expense_count": len(expenses),
            "by_category_paise": by_category,
            "by_member_paid_paise": by_member_paid,
            "tasks_total": len(tasks),
            "tasks_completed": completed_tasks,
            "data_source": "ACTUAL_FIRESTORE_RECORDS",
        }

    def forecast_inventory_demand(self, household_id: str, uid: str) -> dict[str, Any]:
        self._house.require_active_member(household_id, uid)
        items = self._store.query_collection(f"households/{household_id}/inventory", limit=100)
        txs = self._store.query_collection(f"households/{household_id}/inventory_transactions", limit=500)
        forecasts: list[dict[str, Any]] = []

        for item in items:
            consumes = [
                abs(float(t["delta_quantity"]))
                for t in txs
                if t.get("inventory_item_id") == item["id"] and t.get("reason") == "CONSUME"
            ]
            if len(consumes) < 2:
                forecasts.append(
                    {
                        "item_id": item["id"],
                        "name": item["name"],
                        "forecast_available": False,
                        "is_estimate": True,
                        "label": "ESTIMATE UNAVAILABLE (Need >= 2 consumption records)",
                        "estimated_days_remaining": None,
                    }
                )
            else:
                avg_per_event = sum(consumes) / len(consumes)
                days_left = round(float(item["quantity"]) / max(avg_per_event, 0.01), 1)
                forecasts.append(
                    {
                        "item_id": item["id"],
                        "name": item["name"],
                        "forecast_available": True,
                        "is_estimate": True,
                        "label": "ESTIMATE (Statistical Moving Average)",
                        "avg_consumption_per_use": round(avg_per_event, 2),
                        "estimated_days_remaining": days_left,
                    }
                )
        return {"forecasts": forecasts}

    def export_report(
        self,
        household_id: str,
        uid: str,
        report_type: str,
        fmt: str,
    ) -> tuple[bytes, str, str]:
        if report_type not in REPORT_TYPES:
            raise bad_request("INVALID_REPORT_TYPE", f"Unsupported report_type: {report_type}")
        if fmt not in ("csv", "pdf"):
            raise bad_request("INVALID_FORMAT", "Format must be 'csv' or 'pdf'.")

        self._house.require_active_member(household_id, uid)
        expenses = [
            e for e in self._finance.list_expenses(household_id, uid)
            if e.get("status") == "ACTIVE"
        ]
        if report_type == "individual_expense":
            expenses = [e for e in expenses if e["paid_by_uid"] == uid]
        elif report_type == "food":
            expenses = [e for e in expenses if e["category"] == "Food"]
        elif report_type == "grocery":
            expenses = [e for e in expenses if e["category"] == "Groceries"]
        elif report_type == "utility_bill":
            expenses = [e for e in expenses if e["category"] in ("Rent", "Electricity", "Water", "Wi-Fi", "Gas")]

        if fmt == "csv":
            buf = io.StringIO()
            writer = csv.writer(buf)
            writer.writerow(["ID", "Title", "Category", "Paid By", "Amount (INR)", "Split Mode", "Date"])
            for e in expenses:
                writer.writerow([
                    e["id"],
                    e["title"],
                    e["category"],
                    e["paid_by_uid"],
                    f"{e['amount_paise'] / 100:.2f}",
                    e["split_mode"],
                    e["created_at"][:10],
                ])
            return buf.getvalue().encode("utf-8"), "text/csv", f"namba_veedu_{report_type}.csv"

        lines = [
            f"{e['created_at'][:10]} | {e['category']} | {e['title']} | Rs. {e['amount_paise'] / 100:.2f}"
            for e in expenses
        ] or ["No matching records."]
        pdf_bytes = _build_simple_pdf(f"NAMBA VEEDU REPORT: {report_type.upper()}", lines)
        return pdf_bytes, "application/pdf", f"namba_veedu_{report_type}.pdf"

    def run_intelligent_reminders(self, household_id: str, uid: str) -> dict[str, Any]:
        household = self._house.require_active_member(household_id, uid)
        today = utc_now().strftime("%Y-%m-%d")
        low_stock = self._ops.list_low_stock_inventory(household_id, uid)
        sent_count = 0

        if low_stock:
            names = ", ".join(i["name"] for i in low_stock[:3])
            for m_uid in household.get("member_uids", []):
                res = self._notif.dispatch(
                    household_id,
                    DispatchNotificationRequest(
                        target_uid=m_uid,
                        event_type="GROCERY_LOW_STOCK",
                        entity_id=household_id,
                        title="Fridge running empty?",
                        body=f"Low stock alert: {names}",
                        bucket=today,
                    ),
                )
                if not res["skipped_duplicate"]:
                    sent_count += 1
        return {"low_stock_count": len(low_stock), "reminders_dispatched": sent_count}
