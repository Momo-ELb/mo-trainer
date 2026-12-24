"""Coverage of the official notions: does every notion of every objective have a question?

Each objective lists the notions the official course objectives name for it. Each question
and each lesson says which of those notions it covers. A notion without a shipped question
is a gap: the report lists the gaps, objective by objective.

A notion whose label starts with "+" is one we added ourselves (a practical point the official
objective does not name). It may carry questions, but it never counts in the coverage rate.
"""

from __future__ import annotations

from dataclasses import dataclass
from typing import Any

from .common import is_shipped
from .validate import ValidationResult

ADDED_PREFIX = "+"
REPORT_NAME = "COUVERTURE.md"


@dataclass(frozen=True)
class ObjectiveCoverage:
    theme: str
    objective: str
    topics: tuple[str, ...]
    asked: tuple[str, ...]
    lesson_only: tuple[str, ...]
    missing: tuple[str, ...]
    questions: int
    added: tuple[str, ...] = ()


def theme_coverage(theme: dict[str, Any]) -> list[ObjectiveCoverage]:
    """Coverage of one theme, one entry per objective, in the order of the file."""
    rows = []
    for objective in theme["objectives"]:
        code = objective["id"]
        questions = [q for q in theme["questions"] if q["objective"] == code and is_shipped(q)]
        lessons = [x for x in theme["lessons"] if x["objective"] == code and is_shipped(x)]
        asked = {topic for question in questions for topic in question["topics"]}
        taught = {topic for lesson in lessons for topic in lesson.get("topics", [])}
        topics = [topic for topic in objective["topics"] if not is_added(topic)]
        rows.append(
            ObjectiveCoverage(
                theme=theme["id"],
                objective=code,
                topics=tuple(topics),
                asked=tuple(topic for topic in topics if topic in asked),
                lesson_only=tuple(t for t in topics if t in taught and t not in asked),
                missing=tuple(t for t in topics if t not in taught and t not in asked),
                questions=len(questions),
                added=tuple(topic for topic in objective["topics"] if is_added(topic)),
            )
        )
    return rows


def is_added(topic: str) -> bool:
    """True for a notion we added ourselves: it is not part of the official objective."""
    return topic.startswith(ADDED_PREFIX)


def content_coverage(result: ValidationResult) -> list[ObjectiveCoverage]:
    return [row for theme in result.themes.values() for row in theme_coverage(theme)]


def totals(rows: list[ObjectiveCoverage]) -> tuple[int, int]:
    """(notions with a question, notions in all) over the given rows."""
    return sum(len(row.asked) for row in rows), sum(len(row.topics) for row in rows)


def render(result: ValidationResult) -> str:
    """Markdown report: one row per objective, then the notions still without a question."""
    rows = content_coverage(result)
    asked, total = totals(rows)
    lines = [
        f"{asked} notions sur {total} ont au moins une question "
        f"({_percent(asked, total)}), dans {len(result.themes)} thèmes.",
        "",
        "| Objectif | Questions | Notions avec question | Seulement dans une fiche | Sans rien |",
        "| --- | ---: | ---: | ---: | ---: |",
    ]
    for row in rows:
        lines.append(
            f"| {row.theme} {row.objective} | {row.questions} | {len(row.asked)}/{len(row.topics)} "
            f"| {len(row.lesson_only)} | {len(row.missing)} |"
        )
    gaps = [row for row in rows if row.lesson_only or row.missing]
    if gaps:
        lines += ["", "Notions sans question :"]
        for row in gaps:
            names = [*row.lesson_only, *row.missing]
            lines.append(f"- {row.theme} {row.objective} : {', '.join(names)}")
    added = sum(len(row.added) for row in rows)
    if added:
        lines += ["", f"Notions ajoutées par nous, hors décompte : {added}."]
    return "\n".join(lines)


def report_file(result: ValidationResult) -> str:
    """Text of content/COUVERTURE.md: the report, kept in the repository for the reviewers."""
    header = [
        "# Couverture des objectifs officiels",
        "",
        "Fichier généré par `python -m mo_content coverage --write`. Ne pas le modifier à la main.",
        "",
    ]
    return "\n".join(header) + render(result) + "\n"


def _percent(part: int, whole: int) -> str:
    return f"{round(100 * part / whole)} %" if whole else "0 %"
