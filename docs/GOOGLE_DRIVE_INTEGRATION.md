# Google Drive Integration

- **Separation from Firebase Auth:** Firebase Auth (`AuthViewModel`) handles identity; Google Drive (`drive.file` OAuth 2.0) is linked separately from `MeTabScreen` -> `Connect Drive`.
- **Folder Hierarchy:** `NAMBA_VEEDU/Households/<Household_ID>/{Receipts, Bills/{Rent,Electricity,Internet}, Reports/{Monthly,Annual}, Documents, Backups}` and `NAMBA_VEEDU/Personal/<User_ID>`, cached in `households/{hid}/drive_folders/structure` to prevent duplicate folder creation.
- **Private Access & Revocation:** Uploaded files have `is_public: false` and are mediated through FastAPI (`GET /api/v1/drive/files/{id}/download`) after verifying `require_active_member`. Removing/leaving a household revokes access in FastAPI and flags `uploader_removed: true`.
- **Limitation:** Because `drive.file` grants access only to files created under the uploader's OAuth token, cross-member downloads are mediated by the FastAPI backend using the uploader's stored OAuth token while the uploader remains linked.
