from __future__ import annotations

from app.core.errors import AppError


def _distribute_remainder(base: int, remainder: int, ordered_uids: list[str]) -> dict[str, int]:
    result: dict[str, int] = {}
    for idx, uid in enumerate(ordered_uids):
        result[uid] = base + (1 if idx < remainder else 0)
    return result


def compute_equal_splits(total_paise: int, participant_uids: list[str]) -> dict[str, int]:
    if total_paise <= 0:
        raise AppError(422, "INVALID_AMOUNT", "Expense amount must be greater than zero.")
    unique = sorted(set(participant_uids))
    if not unique:
        raise AppError(422, "NO_PARTICIPANTS", "At least one participant is required.")
    base, rem = divmod(total_paise, len(unique))
    return _distribute_remainder(base, rem, unique)


def compute_custom_splits(total_paise: int, custom_paise: dict[str, int]) -> dict[str, int]:
    if total_paise <= 0:
        raise AppError(422, "INVALID_AMOUNT", "Expense amount must be greater than zero.")
    if not custom_paise:
        raise AppError(422, "NO_PARTICIPANTS", "Custom splits require at least one participant.")
    for uid, amt in custom_paise.items():
        if amt < 0:
            raise AppError(422, "NEGATIVE_SPLIT", f"Split for {uid} cannot be negative.")
    if sum(custom_paise.values()) != total_paise:
        raise AppError(
            422,
            "SPLIT_SUM_MISMATCH",
            f"Custom splits sum ({sum(custom_paise.values())}) does not equal total ({total_paise}).",
        )
    return dict(custom_paise)


def compute_percentage_splits(total_paise: int, pct_basis_points: dict[str, int]) -> dict[str, int]:
    """pct_basis_points uses 10000 = 100.00% (integer basis points, zero floats)."""
    if total_paise <= 0:
        raise AppError(422, "INVALID_AMOUNT", "Expense amount must be greater than zero.")
    if sum(pct_basis_points.values()) != 10_000:
        raise AppError(422, "PERCENTAGE_MISMATCH", "Percentages must sum to 100.00% (10000 basis points).")
    ordered = sorted(pct_basis_points.keys())
    raw = {uid: (total_paise * pct_basis_points[uid]) // 10_000 for uid in ordered}
    remainder = total_paise - sum(raw.values())
    for idx in range(remainder):
        raw[ordered[idx % len(ordered)]] += 1
    return raw


def compute_share_splits(total_paise: int, shares: dict[str, int]) -> dict[str, int]:
    if total_paise <= 0:
        raise AppError(422, "INVALID_AMOUNT", "Expense amount must be greater than zero.")
    total_shares = sum(shares.values())
    if total_shares <= 0:
        raise AppError(422, "INVALID_SHARES", "Total shares must be greater than zero.")
    ordered = sorted(shares.keys())
    raw = {uid: (total_paise * shares[uid]) // total_shares for uid in ordered}
    remainder = total_paise - sum(raw.values())
    for idx in range(remainder):
        raw[ordered[idx % len(ordered)]] += 1
    return raw


def compute_meal_attendance_splits(
    total_paise: int,
    all_member_uids: list[str],
    participating_uids: list[str],
) -> dict[str, int]:
    """Allocates meal expense strictly among participating members; non-participating owe 0."""
    attending = sorted(set(participating_uids) & set(all_member_uids))
    if not attending:
        raise AppError(422, "NO_MEAL_PARTICIPANTS", "No participating members for meal attendance split.")
    splits = compute_equal_splits(total_paise, attending)
    for uid in all_member_uids:
        splits.setdefault(uid, 0)
    return splits


def simplify_debts(net_balances_paise: dict[str, int]) -> list[dict[str, int | str]]:
    """
    Deterministic greedy debt simplification.
    Positive balance = creditor (receives); negative balance = debtor (owes).
    """
    debtors = sorted([[uid, -bal] for uid, bal in net_balances_paise.items() if bal < 0], key=lambda x: (-x[1], x[0]))
    creditors = sorted([[uid, bal] for uid, bal in net_balances_paise.items() if bal > 0], key=lambda x: (-x[1], x[0]))

    transfers: list[dict[str, int | str]] = []
    i = j = 0
    while i < len(debtors) and j < len(creditors):
        d_uid, d_amt = debtors[i]
        c_uid, c_amt = creditors[j]
        pay = min(d_amt, c_amt)
        if pay > 0:
            transfers.append({"from_uid": d_uid, "to_uid": c_uid, "amount_paise": pay})
        debtors[i][1] -= pay
        creditors[j][1] -= pay
        if debtors[i][1] == 0:
            i += 1
        if creditors[j][1] == 0:
            j += 1
    return transfers
