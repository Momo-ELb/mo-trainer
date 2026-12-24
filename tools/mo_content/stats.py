"""Counts of the content, rendered as a Markdown table (readable in a terminal and in CI)."""

from __future__ import annotations

from collections import Counter
from typing import Any

from .validate import ValidationResult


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
    """Markdown summary of the catalog: one row per theme."""
    if result.catalog is None:
        return "Catalogue illisible."
    lines = [
        "| Thème | Statut | Fiches | Questions | Valeurs | Vérifiées | Relues | Brouillons |",
        "| --- | --- | ---: | ---: | ---: | ---: | ---: | ---: |",
    ]
    totals: Counter[str] = Counter()
    for entry in sorted(result.catalog["themes"], key=lambda item: item["order"]):
        theme = result.themes.get(entry["id"])
        if theme is None:
            lines.append(
                f"| {entry['id']} {entry['title']['nl']} | {entry['status']} | | | | | | |"
            )
            continue
        stats = theme_stats(theme)
        row = {
            "lessons": stats["lessons"],
            "questions": stats["questions"],
            "values": stats["values"],
            "verified": stats["status"]["verified"],
            "reviewed": stats["status"]["reviewed"],
            "draft": stats["status"]["draft"],
        }
        totals.update(row)
        lines.append(
            f"| {entry['id']} {entry['title']['nl']} | {entry['status']} | {row['lessons']} "
            f"| {row['questions']} | {row['values']} | {row['verified']} | {row['reviewed']} "
            f"| {row['draft']} |"
        )
    lines.append(
        f"| **Total** | | {totals['lessons']} | {totals['questions']} | {totals['values']} "
        f"| {totals['verified']} | {totals['reviewed']} | {totals['draft']} |"
    )
    return "\n".join(lines)
