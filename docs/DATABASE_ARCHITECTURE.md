# Database Architecture

- **Primary Transactional Database:** Firebase Cloud Firestore (`namba-veedu`, Spark Free Plan).
- **Optional Document & Backup Storage:** Google Drive (`drive.file` scope) storing private receipts, bills, reports, and application backups, with metadata indexed in Firestore.
- **Write Authority:** Financial (`expenses`, `expense_splits`, `settlements`, `recurring_bills`), membership/RBAC (`households`, `household_members`, `household_invitations`), backup (`backups`), and private token (`user_oauth_tokens`) collections are write-locked (`allow write: if false`) in `database/firestore.rules` and mutated exclusively by FastAPI using Firebase Admin SDK transactions/batches.
- **Monetary Precision:** All monetary values are stored as integer paise (`1 INR = 100 paise`).
