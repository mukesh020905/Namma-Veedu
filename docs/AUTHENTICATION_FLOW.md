# Authentication Flow

1. **Email/Password Registration & Login:** `AuthViewModel` authenticates via `FirebaseAuth`, obtains a fresh Firebase ID token, and calls `POST /api/v1/auth/session` (plus `PATCH /api/v1/users/me` for `display_name` and `phone` on registration).
2. **Google Sign-In:** Uses Android Credential Manager (`GetGoogleIdOption` with `R.string.default_web_client_id`) -> `GoogleAuthProvider.getCredential` -> `POST /api/v1/auth/session`.
3. **Password Reset:** `FirebaseAuth.sendPasswordResetEmail`.
4. **Session Persistence & Auto-Login:** `AuthViewModel.init` checks `FirebaseAuth.currentUser != null`; `SplashScreen` routes directly to `MAIN` when `isAuthenticated == true`.
5. **Logout:** Calls `FirebaseAuth.signOut()` and resets `AuthUiState`.
6. **Demo Mode:** Isolated `demoLogin()` path (`isDemoSession = true`) that never mixes with Live Mode Firestore data.
