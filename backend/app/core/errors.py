from fastapi import HTTPException, status


class AppError(HTTPException):
    def __init__(self, status_code: int, code: str, message: str, details: dict | None = None):
        super().__init__(
            status_code=status_code,
            detail={
                "success": False,
                "error": {
                    "code": code,
                    "message": message,
                    "details": details,
                },
            },
        )


def unauthorized(message: str = "Invalid or expired Firebase ID token.") -> AppError:
    return AppError(status.HTTP_401_UNAUTHORIZED, "UNAUTHORIZED", message)


def forbidden(code: str = "FORBIDDEN", message: str = "Access denied.") -> AppError:
    return AppError(status.HTTP_403_FORBIDDEN, code, message)


def not_found(code: str = "NOT_FOUND", message: str = "Resource not found.") -> AppError:
    return AppError(status.HTTP_404_NOT_FOUND, code, message)


def conflict(code: str = "CONFLICT", message: str = "Resource conflict.") -> AppError:
    return AppError(status.HTTP_409_CONFLICT, code, message)


def bad_request(code: str = "BAD_REQUEST", message: str = "Invalid request.") -> AppError:
    return AppError(status.HTTP_400_BAD_REQUEST, code, message)
