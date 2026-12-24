"""Counts of the content, rendered as a Markdown table (readable in a terminal and in CI)."""

from __future__ import annotations

from collections import Counter
from typing import Any

from .coverage import theme_coverage, totals
from .validate import ValidationResult

_HEADERS = [
    "Thème",
    "Statut",
    "Fiches",
    "Questions",
    "Valeurs",
    "Vérifiées",
    "Relues",
    "Brouillons",
    "Notions",
]


def theme_stats(theme: dict[str, Any]) -> dict[str, Any]:
    questions = theme["questions"]
    return {
        "lessons": len(theme["lessons"]),
        "questions": len(questions),
        "values": sum(1 for question in questions if question["kind"] == "values"),
        "status": Counter(question["status"] for question in questions),
        "objectives": Counter(question["objective"] for question in questions),
        "scopes": Counter(question["scope"] for question in questions),
    }


def render(result: ValidationResult) -> str:
    """Markdown summary, one row per theme. Notions = official notions that have a question."""
    if result.catalog is None:
        return "Catalogue illisible."
    lines = [_row(_HEADERS), _row(["---", "---", *["---:"] * 7])]
    sums: Counter[str] = Counter()
    for entry in sorted(result.catalog["themes"], key=lambda item: item["order"]):
        name = f"{entry['id']} {entry['title']['nl']}"
        theme = result.themes.get(entry["id"])
        if theme is None:
            lines.append(_row([name, entry["status"], *[""] * 7]))
            continue
        stats = theme_stats(theme)
        asked, known = totals(theme_coverage(theme))
        counts = {
            "lessons": stats["lessons"],
            "questions": stats["questions"],
            "values": stats["values"],
            "verified": stats["status"]["verified"],
            "reviewed": stats["status"]["reviewed"],
            "draft": stats["status"]["draft"],
            "asked": asked,
            "known": known,
        }
        sums.update(counts)
        lines.append(_row([name, entry["status"], *_cells(counts)]))
    lines.append(_row(["**Total**", "", *_cells(sums)]))
    return "\n".join(lines)


def _cells(counts: dict[str, int] | Counter[str]) -> list[str]:
    keys = ["lessons", "questions", "values", "verified", "reviewed", "draft"]
    return [*[str(counts[key]) for key in keys], f"{counts['asked']}/{counts['known']}"]


def _row(cells: list[str]) -> str:
    return ("| " + " | ".join(cells) + " |").replace("|  |", "| |").replace("|  |", "| |")
