"""Shared fixtures: a small, valid content tree that each test bends in one place."""

from __future__ import annotations

import json
import shutil
from datetime import date
from pathlib import Path
from typing import Any

import pytest

from mo_content.common import DEFAULT_CONTENT_DIR

#: Fixed "today" so that the date rules do not depend on the day the tests run.
TODAY = date(2026, 12, 24)

SOURCE = {"title": "Vlaanderen.be: Huurwaarborg", "url": "https://www.vlaanderen.be/huurwaarborg"}


def make_question(number: int) -> dict[str, Any]:
    return {
        "id": f"WO-{number:03d}",
        "objective": "WO1",
        "kind": "practical",
        "scope": "VL",
        "topics": ["huurwaarborg"],
        "prompt": {
            "nl": f"Hoeveel is {number} plus één?",
            "fr": f"Combien font {number} plus un ?",
        },
        "options": [
            {"id": "a", "text": {"nl": "Eén minder", "fr": "Un de moins"}},
            {"id": "b", "text": {"nl": "Eén meer", "fr": "Un de plus"}},
            {"id": "c", "text": {"nl": "Net evenveel", "fr": "Autant"}},
        ],
        "answer": "b",
        "explanation": {"nl": "Je telt er één bij.", "fr": "Vous ajoutez un."},
        "sources": [dict(SOURCE)],
        "verifiedOn": "2026-12-01",
        "status": "verified",
    }


def make_theme() -> dict[str, Any]:
    return {
        "schemaVersion": 1,
        "id": "WO",
        "slug": "wonen",
        "title": {"nl": "Wonen", "fr": "Logement"},
        "summary": {"nl": "Een woning huren.", "fr": "Louer un logement."},
        "objectives": [
            {
                "id": "WO1",
                "title": {"nl": "Huren", "fr": "Louer"},
                "topics": ["huurovereenkomst", "huurwaarborg", "opzegtermijn"],
            }
        ],
        "lessons": [
            {
                "id": "WO-L01",
                "objective": "WO1",
                "topics": ["huurovereenkomst"],
                "title": {"nl": "Het huurcontract", "fr": "Le bail"},
                "points": [
                    {
                        "text": {"nl": "Het contract is schriftelijk.", "fr": "Le bail est écrit."},
                        "term": {"nl": "het huurcontract", "fr": "le bail"},
                    },
                    {"text": {"nl": "De registratie is gratis.", "fr": "C'est gratuit."}},
                ],
                "sources": [dict(SOURCE)],
                "verifiedOn": "2026-12-01",
                "status": "verified",
            }
        ],
        "questions": [make_question(1), make_question(2)],
    }


def make_catalog() -> dict[str, Any]:
    return {
        "schemaVersion": 1,
        "contentVersion": 7,
        "languages": {"required": ["nl", "fr"], "planned": ["en"]},
        "questionsPerTheme": 2,
        "themes": [
            {
                "id": "WO",
                "slug": "wonen",
                "order": 1,
                "status": "ready",
                "title": {"nl": "Wonen", "fr": "Logement"},
            },
            {
                "id": "GH",
                "slug": "gezondheid",
                "order": 2,
                "status": "planned",
                "title": {"nl": "Gezondheid", "fr": "Santé"},
            },
        ],
    }


class ContentTree:
    """In-memory content that is written to disk on demand."""

    def __init__(self, root: Path):
        self.root = root
        self.catalog = make_catalog()
        self.allowlist = {
            "domains": [{"domain": "vlaanderen.be", "owner": "Vlaamse overheid"}],
        }
        self.themes: dict[str, dict[str, Any]] = {"wonen": make_theme()}

    @property
    def theme(self) -> dict[str, Any]:
        return self.themes["wonen"]

    @property
    def question(self) -> dict[str, Any]:
        return self.theme["questions"][0]

    def write(self) -> Path:
        (self.root / "themes").mkdir(parents=True, exist_ok=True)
        _write(self.root / "catalog.json", self.catalog)
        _write(self.root / "sources-allowlist.json", self.allowlist)
        for slug, theme in self.themes.items():
            _write(self.root / "themes" / f"{slug}.json", theme)
        return self.root


def _write(path: Path, value: Any) -> None:
    path.write_text(json.dumps(value, ensure_ascii=False, indent=2), encoding="utf-8")


@pytest.fixture
def tree(tmp_path: Path) -> ContentTree:
    root = tmp_path / "content"
    shutil.copytree(DEFAULT_CONTENT_DIR / "schema", root / "schema")
    return ContentTree(root)
