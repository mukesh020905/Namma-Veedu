# Veedu AI API Reference

All household-scoped endpoints require `Authorization: Bearer <Firebase ID Token>` and `X-Household-Id: <household_id>`.

| Method | Endpoint | Purpose |
| :--- | :--- | :--- |
| `GET` | `/api/v1/ai/status` | Non-secret AI config status (`ai_enabled`, `provider`, `model`, `configured`, `allow_paid_fallback`). No billable inference. |
| `POST` | `/api/v1/ai/chat` | Multilingual (EN / TA / Tanglish) chat with bounded history, intent extraction, and read-only tool execution or write action preview. |
| `POST` | `/api/v1/ai/actions/preview` | Create an explicit 15-minute expiring `PENDING` action preview. |
| `POST` | `/api/v1/ai/actions/confirm` | Confirm and execute a `PENDING` action (`{"action_id": "..."}`). |
| `POST` | `/api/v1/ai/actions/{action_id}/confirm` | Path-based action confirmation. |
| `POST` | `/api/v1/ai/actions/cancel` | Reject/cancel a `PENDING` action (`{"action_id": "..."}`). |
| `POST` | `/api/v1/ai/actions/{action_id}/reject` | Path-based action rejection. |
| `POST` | `/api/v1/ai/receipt/parse` | Extract structured receipt JSON (`merchant_name`, `total_paise`, `line_items`, `warnings`) from scrubbed on-device ML Kit OCR text. |
| `POST` | `/api/v1/receipts/{receipt_id}/confirm` | Confirm edited receipt preview and save expense atomically. |
| `POST` | `/api/v1/ai/recipes/suggest` | Inventory-grounded recipe suggestions respecting household allergies. |
