"""Builds the per-language packs read by the Android app.

One source file per theme holds every language side by side. The app needs the opposite:
one small file per language. The build keeps only the shipped items, drops the internal
notes, applies the typography of each language and writes a manifest with a checksum.
The output is deterministic: the same sources always give the same bytes.
"""

from __future__ import annotations

import hashlib
import json
import re
from collections.abc import Iterator
from datetime import date
from pathlib import Path
from typing import Any

from .common import Issue, is_shipped
from .validate import ValidationResult, validate_content

SCHEMA_VERSION = 1
NO_BREAK_SPACE = "\u00a0"

_FR_SPACE_BEFORE = re.compile(r" (?=[?!;:»])")
_FR_SPACE_AFTER = re.compile(r"(?<=«) ")


class BuildError(Exception):
    """The content has errors: nothing is written."""

    def __init__(self, issues: list[Issue]):
        super().__init__(f"{len(issues)} erreur(s) dans le contenu")
        self.issues = issues


def typeset(text: str, language: str) -> str:
    """Apply the typography of a language: curly apostrophes, French no-break spaces."""
    text = text.replace("'", "\u2019")
    if language == "fr":
        text = _FR_SPACE_BEFORE.sub(NO_BREAK_SPACE, text)
        text = _FR_SPACE_AFTER.sub(NO_BREAK_SPACE, text)
    return text


def build_packs(
    content_dir: Path, out_dir: Path, today: date | None = None
) -> tuple[dict[str, Any], ValidationResult]:
    """Validate the content, then write <language>.json packs and manifest.json in out_dir."""
    result = validate_content(content_dir, today=today)
    if not result.ok or result.catalog is None:
        raise BuildError(result.errors)

    catalog = result.catalog
    languages = [
        language
        for language in [*catalog["languages"]["required"], *catalog["languages"]["planned"]]
        if _is_complete(result, language)
    ]

    out_dir.mkdir(parents=True, exist_ok=True)
    for stale in out_dir.glob("*.json"):
        stale.unlink()

    entries = []
    for language in languages:
        pack = build_pack(result, language)
        data = _dump(pack)
        (out_dir / f"{language}.json").write_bytes(data)
        entries.append(
            {
                "language": language,
                "file": f"{language}.json",
                "sha256": hashlib.sha256(data).hexdigest(),
                "bytes": len(data),
                "themes": len(pack["themes"]),
                "lessons": sum(len(theme["lessons"]) for theme in pack["themes"]),
                "questions": sum(len(theme["questions"]) for theme in pack["themes"]),
            }
        )

    manifest = {
        "schemaVersion": SCHEMA_VERSION,
        "contentVersion": catalog["contentVersion"],
        "packs": entries,
        "catalog": [
            {
                "id": theme["id"],
                "slug": theme["slug"],
                "order": theme["order"],
                "available": theme["id"] in result.themes,
                "title": {
                    language: typeset(theme["title"][language], language)
                    for language in languages
                    if language in theme["title"]
                },
            }
            for theme in sorted(catalog["themes"], key=lambda item: item["order"])
        ],
    }
    (out_dir / "manifest.json").write_bytes(_dump(manifest))
    return manifest, result


def build_pack(result: ValidationResult, language: str) -> dict[str, Any]:
    """Project the validated sources onto one language."""
    assert result.catalog is not None
    orders = {theme["id"]: theme["order"] for theme in result.catalog["themes"]}

    def text(value: dict[str, str]) -> str:
        return typeset(value[language], language)

    themes = []
    for theme_id, theme in result.themes.items():
        themes.append(
            {
                "id": theme_id,
                "slug": theme["slug"],
                "order": orders[theme_id],
                "title": text(theme["title"]),
                "summary": text(theme["summary"]),
                "objectives": [
                    {"id": objective["id"], "title": text(objective["title"])}
                    for objective in theme["objectives"]
                ],
                "lessons": [
                    {
                        "id": lesson["id"],
                        "objective": lesson["objective"],
                        "title": text(lesson["title"]),
                        "points": [_point(point, language) for point in lesson["points"]],
                        "sources": lesson["sources"],
                        "verifiedOn": lesson["verifiedOn"],
                    }
                    for lesson in theme["lessons"]
                    if is_shipped(lesson)
                ],
                "questions": [
                    {
                        "id": question["id"],
                        "objective": question["objective"],
                        "kind": question["kind"],
                        "scope": question["scope"],
                        "prompt": text(question["prompt"]),
                        "options": [
                            {"id": option["id"], "text": text(option["text"])}
                            for option in question["options"]
                        ],
                        "answer": question["answer"],
                        "explanation": text(question["explanation"]),
                        "sources": question["sources"],
                        "verifiedOn": question["verifiedOn"],
                    }
                    for question in theme["questions"]
                    if is_shipped(question)
                ],
            }
        )
    return {
        "schemaVersion": SCHEMA_VERSION,
        "contentVersion": result.catalog["contentVersion"],
        "language": language,
        "themes": sorted(themes, key=lambda item: item["order"]),
    }


def _point(point: dict[str, Any], language: str) -> dict[str, str]:
    built = {"text": typeset(point["text"][language], language)}
    term = point.get("term")
    if term:
        built["term"] = typeset(term["nl"], "nl")
        if language != "nl" and language in term:
            built["termGloss"] = typeset(term[language], language)
    return built


def _is_complete(result: ValidationResult, language: str) -> bool:
    """A language ships only when every shipped text and every catalog title exists in it."""
    return all(language in value for value in _localized_values(result))


def _localized_values(result: ValidationResult) -> Iterator[dict[str, str]]:
    assert result.catalog is not None
    for entry in result.catalog["themes"]:
        yield entry["title"]
    for theme in result.themes.values():
        yield theme["title"]
        yield theme["summary"]
        for objective in theme["objectives"]:
            yield objective["title"]
        for lesson in theme["lessons"]:
            if not is_shipped(lesson):
                continue
            yield lesson["title"]
            for point in lesson["points"]:
                yield point["text"]
                if "term" in point:
                    yield point["term"]
        for question in theme["questions"]:
            if not is_shipped(question):
                continue
            yield question["prompt"]
            yield question["explanation"]
            for option in question["options"]:
                yield option["text"]


def _dump(value: Any) -> bytes:
    return (json.dumps(value, ensure_ascii=False, separators=(",", ":")) + "\n").encode("utf-8")
