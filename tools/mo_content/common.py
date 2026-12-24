"""Shared helpers: repository paths, strict JSON loading and the issue model."""

from __future__ import annotations

import json
from dataclasses import dataclass
from pathlib import Path
from typing import Any

REPO_ROOT = Path(__file__).resolve().parents[2]
DEFAULT_CONTENT_DIR = REPO_ROOT / "content"
DEFAULT_OUT_DIR = REPO_ROOT / "build" / "packs"

ERROR = "error"
WARNING = "warning"

#: Statuses that are shipped in the packs. A draft never leaves the repository.
SHIPPED_STATUSES = frozenset({"verified", "reviewed"})


@dataclass(frozen=True)
class Issue:
    """One finding of the validator."""

    level: str
    where: str
    message: str

    def __str__(self) -> str:
        label = "ERREUR" if self.level == ERROR else "ALERTE"
        return f"{label:<7}{self.where} : {self.message}"


class DuplicateKeyError(ValueError):
    """A JSON object holds the same key twice."""


def _reject_duplicates(pairs: list[tuple[str, Any]]) -> dict[str, Any]:
    result: dict[str, Any] = {}
    for key, value in pairs:
        if key in result:
            raise DuplicateKeyError(f"clé en double « {key} »")
        result[key] = value
    return result


def load_json(path: Path) -> Any:
    """Load a UTF-8 JSON file and refuse duplicate keys, which json.load would silently merge."""
    with path.open(encoding="utf-8") as handle:
        return json.load(handle, object_pairs_hook=_reject_duplicates)


def is_shipped(item: dict[str, Any]) -> bool:
    return item.get("status") in SHIPPED_STATUSES
