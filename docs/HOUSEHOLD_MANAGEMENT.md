# Household Management

- **Create & Join:** `POST /api/v1/households` (idempotent) and `POST /api/v1/households/join` using 8-character invitation codes (`invitation_code`).
- **Invitations & Approvals:** `POST /api/v1/households/{id}/invitations` (admin-only, max uses + expiry), `POST /api/v1/members/{uid}/approve`.
- **Switch Households:** `HouseholdViewModel.switchHousehold(id)` updates active household across `MoneyViewModel`, `SquadOpsViewModel`, and `VeeduAiViewModel`.
- **Edit, Leave & Ownership Transfer:** `PATCH /api/v1/households/{id}`, `POST /api/v1/households/{id}/leave` (blocks sole admin until ownership is transferred), `POST /api/v1/households/{id}/transfer-ownership` (owner-only, promotes target to `ADMIN`, writes audit log), and `DELETE /api/v1/members/{uid}` (revokes Drive file access).
