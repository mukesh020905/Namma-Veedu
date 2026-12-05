from dataclasses import dataclass
from fastapi import Depends, Header
from app.core.errors import unauthorized
from app.core.firebase import FirebaseTokenVerifier


@dataclass(frozen=True)
class AuthenticatedUser:
    uid: str
    email: str
    display_name: str


def get_token_verifier() -> FirebaseTokenVerifier:
    raise RuntimeError("Token verifier dependency must be wired in app state.")


async def get_current_user(
    authorization: str | None = Header(default=None),
    verifier: FirebaseTokenVerifier = Depends(get_token_verifier),
) -> AuthenticatedUser:
    if not authorization or not authorization.startswith("Bearer "):
        raise unauthorized("Missing Bearer Firebase ID token.")
    token = authorization.removeprefix("Bearer ").strip()
    if not token:
        raise unauthorized("Empty Firebase ID token.")
    try:
        claims = verifier.verify_id_token(token)
    except Exception as exc:
        raise unauthorized(f"Firebase ID token verification failed: {exc}") from exc

    uid = claims.get("uid") or claims.get("sub")
    if not uid:
        raise unauthorized("Token missing uid claim.")
    return AuthenticatedUser(
        uid=uid,
        email=claims.get("email", ""),
        display_name=claims.get("name") or claims.get("email", "Member").split("@")[0],
    )
