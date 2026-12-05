from __future__ import annotations

from copy import deepcopy
from datetime import datetime, timezone
from typing import Any, Callable, Protocol
import threading


def utc_now() -> datetime:
    return datetime.now(timezone.utc)


class FirebaseTokenVerifier(Protocol):
    def verify_id_token(self, token: str) -> dict[str, Any]:
        ...


class DocumentStore(Protocol):
    def get_doc(self, path: str) -> dict[str, Any] | None:
        ...

    def set_doc(self, path: str, data: dict[str, Any], merge: bool = False) -> None:
        ...

    def delete_doc(self, path: str) -> None:
        ...

    def query_collection(
        self,
        collection_path: str,
        filters: list[tuple[str, str, Any]] | None = None,
        limit: int = 50,
    ) -> list[dict[str, Any]]:
        ...

    def run_transaction(self, fn: Callable[["TransactionContext"], Any]) -> Any:
        ...


class TransactionContext(Protocol):
    def get_doc(self, path: str) -> dict[str, Any] | None:
        ...

    def set_doc(self, path: str, data: dict[str, Any], merge: bool = False) -> None:
        ...

    def delete_doc(self, path: str) -> None:
        ...


class _InMemoryTx:
    def __init__(self, store: "InMemoryDocumentStore"):
        self._store = store

    def get_doc(self, path: str) -> dict[str, Any] | None:
        return self._store._get_raw(path)

    def set_doc(self, path: str, data: dict[str, Any], merge: bool = False) -> None:
        self._store._set_raw(path, data, merge=merge)

    def delete_doc(self, path: str) -> None:
        self._store._delete_raw(path)


class InMemoryDocumentStore:
    """Thread-safe in-memory Firestore-compatible store for unit/BDD/concurrency tests."""

    def __init__(self) -> None:
        self._docs: dict[str, dict[str, Any]] = {}
        self._lock = threading.RLock()

    def _get_raw(self, path: str) -> dict[str, Any] | None:
        doc = self._docs.get(path.strip("/"))
        return deepcopy(doc) if doc is not None else None

    def _set_raw(self, path: str, data: dict[str, Any], merge: bool = False) -> None:
        norm = path.strip("/")
        payload = deepcopy(data)
        if merge and norm in self._docs:
            merged = deepcopy(self._docs[norm])
            merged.update(payload)
            self._docs[norm] = merged
        else:
            self._docs[norm] = payload

    def _delete_raw(self, path: str) -> None:
        self._docs.pop(path.strip("/"), None)

    def get_doc(self, path: str) -> dict[str, Any] | None:
        with self._lock:
            return self._get_raw(path)

    def set_doc(self, path: str, data: dict[str, Any], merge: bool = False) -> None:
        with self._lock:
            self._set_raw(path, data, merge=merge)

    def delete_doc(self, path: str) -> None:
        with self._lock:
            self._delete_raw(path)

    def query_collection(
        self,
        collection_path: str,
        filters: list[tuple[str, str, Any]] | None = None,
        limit: int = 50,
    ) -> list[dict[str, Any]]:
        prefix = collection_path.strip("/") + "/"
        depth = prefix.count("/")
        results: list[dict[str, Any]] = []
        with self._lock:
            for key, doc in self._docs.items():
                if not key.startswith(prefix) or key.count("/") != depth:
                    continue
                if filters and not _matches_filters(doc, filters):
                    continue
                results.append(deepcopy(doc))
                if len(results) >= limit:
                    break
        return results

    def ping(self) -> bool:
        return True

    def run_transaction(self, fn: Callable[[TransactionContext], Any]) -> Any:
        with self._lock:
            tx = _InMemoryTx(self)
            return fn(tx)


def _matches_filters(doc: dict[str, Any], filters: list[tuple[str, str, Any]]) -> bool:
    for field, op, value in filters:
        actual = doc.get(field)
        if op == "==" and actual != value:
            return False
        if op == "array_contains":
            if not isinstance(actual, list) or value not in actual:
                return False
    return True


class FirebaseAdminBackend:
    """Live Firebase Admin SDK wrapper (used when GOOGLE_APPLICATION_CREDENTIALS or emulator is configured)."""

    def __init__(self, project_id: str = "", credentials_path: str = "") -> None:
        import os
        import firebase_admin
        from firebase_admin import auth as fb_auth, credentials, firestore

        if not firebase_admin._apps:
            options = {"projectId": project_id} if project_id else None
            if credentials_path and not os.environ.get("FIRESTORE_EMULATOR_HOST"):
                cred = credentials.Certificate(credentials_path)
                firebase_admin.initialize_app(credential=cred, options=options)
            else:
                firebase_admin.initialize_app(options=options)
        self._auth = fb_auth
        self._db = firestore.client()

    def ping(self) -> bool:
        # Lightweight read check against Firestore
        list(self._db.collection("_healthcheck").limit(1).stream())
        return True

    def verify_id_token(self, token: str) -> dict[str, Any]:
        return self._auth.verify_id_token(token)

    def _ref(self, path: str):
        parts = path.strip("/").split("/")
        ref: Any = self._db
        for idx, part in enumerate(parts):
            ref = ref.collection(part) if idx % 2 == 0 else ref.document(part)
        return ref

    def get_doc(self, path: str) -> dict[str, Any] | None:
        snap = self._ref(path).get()
        return snap.to_dict() if snap.exists else None

    def set_doc(self, path: str, data: dict[str, Any], merge: bool = False) -> None:
        self._ref(path).set(data, merge=merge)

    def delete_doc(self, path: str) -> None:
        self._ref(path).delete()

    def query_collection(
        self,
        collection_path: str,
        filters: list[tuple[str, str, Any]] | None = None,
        limit: int = 50,
    ) -> list[dict[str, Any]]:
        parts = collection_path.strip("/").split("/")
        ref: Any = self._db
        for idx, part in enumerate(parts):
            ref = ref.collection(part) if idx % 2 == 0 else ref.document(part)
        if filters:
            from google.cloud.firestore_v1.base_query import FieldFilter

            for field, op, val in filters:
                ref = ref.where(filter=FieldFilter(field, op, val))
        docs = ref.limit(limit).stream()
        return [d.to_dict() for d in docs]

    def ping(self) -> bool:
        return True

    def run_transaction(self, fn: Callable[[TransactionContext], Any]) -> Any:
        from google.cloud import firestore

        @firestore.transactional
        def _run(tx):
            ctx = _FirestoreTx(self, tx)
            return fn(ctx)

        return _run(self._db.transaction())


class _FirestoreTx:
    def __init__(self, backend: FirebaseAdminBackend, tx: Any) -> None:
        self._backend = backend
        self._tx = tx

    def get_doc(self, path: str) -> dict[str, Any] | None:
        snap = self._backend._ref(path).get(transaction=self._tx)
        return snap.to_dict() if snap.exists else None

    def set_doc(self, path: str, data: dict[str, Any], merge: bool = False) -> None:
        self._tx.set(self._backend._ref(path), data, merge=merge)

    def delete_doc(self, path: str) -> None:
        self._tx.delete(self._backend._ref(path))
