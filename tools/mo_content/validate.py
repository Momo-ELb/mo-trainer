"""Validation of the content sources: structure (JSON Schema) and editorial rules.

The JSON Schemas in content/schema describe the shape of the files. Everything a schema
cannot express lives here: required languages, lengths, official sources, ids, dates,
and the rules that keep a question fair once the app shuffles its options.
"""

from __future__ import annotations

import json
import re
import unicodedata
from collections.abc import Iterable
from dataclasses import dataclass, field
from datetime import date
from pathlib import Path
from typing import Any
from urllib.parse import urlsplit

from jsonschema import Draft202012Validator

from .common import ERROR, WARNING, DuplicateKeyError, Issue, is_shipped, load_json

#: Maximum length per kind of text, in characters. Screens must stay readable at 200 % font size.
MAX_LENGTH = {
    "theme.title": 40,
    "theme.summary": 160,
    "objective.title": 60,
    "lesson.title": 60,
    "point.text": 240,
    "point.term": 60,
    "question.prompt": 200,
    "option.text": 110,
    "question.explanation": 420,
    "source.title": 120,
    "topic": 60,
}

#: A fact checked more than a year ago must be checked again.
STALE_AFTER_DAYS = 365

#: Above this share of questions whose right answer is the longest option, candidates can guess.
LONGEST_ANSWER_SHARE = 0.6
MIN_QUESTIONS_FOR_LENGTH_CHECK = 8

_SPACES = " \u00a0\u202f"
_CONTROL = re.compile(r"[\u0000-\u001f\u007f]")
_FR_MISSING_SPACE = re.compile(rf"(?<=[^{_SPACES}])[?!;:]")
_SPACE_BEFORE_HIGH_PUNCTUATION = re.compile(rf"[{_SPACES}][?!;:]")
_SPACE_BEFORE_LOW_PUNCTUATION = re.compile(rf"[{_SPACES}][,.](?!\.)")

#: Options are shuffled by the app, so an option may never point at another one.
_CROSS_REFERENCE = {
    "nl": re.compile(
        r"bovenstaande|alle antwoorden|geen van de antwoorden"
        r"|\bantwoord [a-d]\b|\b[a-d] en [a-d]\b",
        re.IGNORECASE,
    ),
    "fr": re.compile(
        r"toutes les réponses|aucune des réponses|ci-dessus|\bréponse [a-d]\b|\b[a-d] et [a-d]\b",
        re.IGNORECASE,
    ),
    "en": re.compile(
        r"all of the above|none of the above|\banswer [a-d]\b|\b[a-d] and [a-d]\b",
        re.IGNORECASE,
    ),
}


@dataclass
class ValidationResult:
    """Issues found, plus the loaded content when it could be read."""

    issues: list[Issue] = field(default_factory=list)
    catalog: dict[str, Any] | None = None
    #: Theme files that passed the schema, by theme id, in catalog order.
    themes: dict[str, dict[str, Any]] = field(default_factory=dict)

    @property
    def errors(self) -> list[Issue]:
        return [issue for issue in self.issues if issue.level == ERROR]

    @property
    def warnings(self) -> list[Issue]:
        return [issue for issue in self.issues if issue.level == WARNING]

    @property
    def ok(self) -> bool:
        return not self.errors

    def error(self, where: str, message: str) -> None:
        self.issues.append(Issue(ERROR, where, message))

    def warning(self, where: str, message: str) -> None:
        self.issues.append(Issue(WARNING, where, message))


@dataclass
class _Context:
    result: ValidationResult
    required: list[str]
    allowed: set[str]
    domains: list[str]
    today: date
    questions_per_theme: int
    question_ids: set[str] = field(default_factory=set)
    lesson_ids: set[str] = field(default_factory=set)
    objective_ids: set[str] = field(default_factory=set)


def validate_content(content_dir: Path, today: date | None = None) -> ValidationResult:
    """Validate the whole content tree and return the issues with the loaded data."""
    result = ValidationResult()
    schema_dir = content_dir / "schema"

    catalog = _load_checked(content_dir, "catalog.json", schema_dir / "catalog.schema.json", result)
    allowlist = _load_checked(
        content_dir, "sources-allowlist.json", schema_dir / "allowlist.schema.json", result
    )
    if catalog is None or allowlist is None:
        return result
    result.catalog = catalog

    languages = catalog["languages"]
    context = _Context(
        result=result,
        required=list(languages["required"]),
        allowed=set(languages["required"]) | set(languages["planned"]),
        domains=[entry["domain"] for entry in allowlist["domains"]],
        today=today or date.today(),
        questions_per_theme=catalog["questionsPerTheme"],
    )
    _check_catalog(context, catalog, content_dir)

    theme_schema = schema_dir / "theme.schema.json"
    for entry in sorted(catalog["themes"], key=lambda item: item["order"]):
        relative = f"themes/{entry['slug']}.json"
        if entry["status"] != "ready" or not (content_dir / relative).is_file():
            continue
        theme = _load_checked(content_dir, relative, theme_schema, result)
        if theme is None:
            continue
        _check_theme(context, relative, theme, entry)
        result.themes[entry["id"]] = theme
    return result


# --- loading -----------------------------------------------------------------------------


def _load_checked(
    content_dir: Path, relative: str, schema_path: Path, result: ValidationResult
) -> Any | None:
    """Load a content file and check it against its schema. None when it cannot be used."""
    path = content_dir / relative
    if not path.is_file():
        result.error(relative, "fichier introuvable")
        return None
    try:
        data = load_json(path)
    except (json.JSONDecodeError, DuplicateKeyError, UnicodeDecodeError) as problem:
        result.error(relative, f"JSON illisible ({problem})")
        return None
    try:
        schema = load_json(schema_path)
    except (OSError, json.JSONDecodeError, DuplicateKeyError) as problem:
        result.error(relative, f"schéma {schema_path.name} illisible ({problem})")
        return None

    problems = sorted(
        Draft202012Validator(schema).iter_errors(data),
        key=lambda item: [str(part) for part in item.absolute_path],
    )
    for problem in problems:
        pointer = "/".join(str(part) for part in problem.absolute_path) or "(racine)"
        result.error(f"{relative}#{pointer}", problem.message)
    return None if problems else data


# --- catalog -----------------------------------------------------------------------------


def _check_catalog(context: _Context, catalog: dict[str, Any], content_dir: Path) -> None:
    result = context.result
    where = "catalog.json"
    languages = catalog["languages"]
    overlap = sorted(set(languages["required"]) & set(languages["planned"]))
    if overlap:
        result.error(where, f"langue à la fois requise et prévue : {', '.join(overlap)}")

    themes = catalog["themes"]
    for key in ("id", "slug", "order"):
        values = [theme[key] for theme in themes]
        duplicates = sorted({str(value) for value in values if values.count(value) > 1})
        if duplicates:
            result.error(where, f"{key} en double : {', '.join(duplicates)}")
    if sorted(theme["order"] for theme in themes) != list(range(1, len(themes) + 1)):
        result.error(where, f"les ordres doivent aller de 1 à {len(themes)} sans trou")

    for theme in themes:
        theme_where = f"{where}#{theme['id']}"
        _check_text(context, f"{theme_where}.title", theme["title"], "theme.title")
        has_file = (content_dir / "themes" / f"{theme['slug']}.json").is_file()
        if theme["status"] == "ready" and not has_file:
            result.error(theme_where, f"statut ready mais themes/{theme['slug']}.json est absent")
        if theme["status"] == "planned" and has_file:
            result.error(theme_where, "un fichier existe : passer le statut à ready")

    known = {theme["slug"] for theme in themes}
    themes_dir = content_dir / "themes"
    if themes_dir.is_dir():
        for path in sorted(themes_dir.glob("*.json")):
            if path.stem not in known:
                result.error(f"themes/{path.name}", "thème absent de catalog.json")


# --- theme -------------------------------------------------------------------------------


def _check_theme(
    context: _Context, where: str, theme: dict[str, Any], entry: dict[str, Any]
) -> None:
    result = context.result
    theme_id = theme["id"]
    if theme_id != entry["id"]:
        result.error(where, f"id {theme_id} différent de celui du catalogue ({entry['id']})")
    if theme["slug"] != entry["slug"]:
        result.error(where, f"slug {theme['slug']} différent du nom de fichier")
    if theme["title"] != entry["title"]:
        result.error(where, "titre différent de celui de catalog.json (mêmes langues, même texte)")

    _check_text(context, f"{where}#title", theme["title"], "theme.title")
    _check_text(context, f"{where}#summary", theme["summary"], "theme.summary")

    objectives: dict[str, list[str]] = {}
    for objective in theme["objectives"]:
        objective_where = f"{where}#{objective['id']}"
        if objective["id"] in objectives:
            result.error(objective_where, "id d'objectif en double")
        if objective["id"] in context.objective_ids:
            result.error(objective_where, "objectif déjà utilisé par un autre thème")
        context.objective_ids.add(objective["id"])
        objectives[objective["id"]] = objective["topics"]
        _check_text(context, f"{objective_where}.title", objective["title"], "objective.title")
        for topic in objective["topics"]:
            _check_string(context, f"{objective_where}.topics", topic, "", MAX_LENGTH["topic"])
    objective_ids = list(objectives)

    for lesson in theme["lessons"]:
        _check_lesson(context, where, theme_id, objectives, lesson)
    for question in theme["questions"]:
        _check_question(context, where, theme_id, objectives, question)

    question_ids = [question["id"] for question in theme["questions"]]
    if question_ids != sorted(question_ids):
        result.error(where, "les questions doivent être rangées par id croissant")

    shipped_questions = [question for question in theme["questions"] if is_shipped(question)]
    if len(shipped_questions) < context.questions_per_theme:
        result.error(
            where,
            f"{len(shipped_questions)} questions livrables, "
            f"il en faut au moins {context.questions_per_theme}",
        )
    if not any(is_shipped(lesson) for lesson in theme["lessons"]):
        result.error(where, "aucune fiche livrable")
    for objective_id in objective_ids:
        if not any(question["objective"] == objective_id for question in shipped_questions):
            result.error(f"{where}#{objective_id}", "aucune question livrable pour cet objectif")
        if not any(lesson["objective"] == objective_id for lesson in theme["lessons"]):
            result.warning(f"{where}#{objective_id}", "aucune fiche pour cet objectif")

    _check_answer_lengths(context, where, shipped_questions)


def _check_lesson(
    context: _Context,
    file_where: str,
    theme_id: str,
    objectives: dict[str, list[str]],
    lesson: dict[str, Any],
) -> None:
    result = context.result
    where = f"{file_where}#{lesson['id']}"
    if not lesson["id"].startswith(f"{theme_id}-"):
        result.error(where, f"l'id doit commencer par {theme_id}-")
    if lesson["id"] in context.lesson_ids:
        result.error(where, "id de fiche en double")
    context.lesson_ids.add(lesson["id"])
    _check_topics(context, where, objectives, lesson)

    _check_text(context, f"{where}.title", lesson["title"], "lesson.title")
    for index, point in enumerate(lesson["points"], start=1):
        point_where = f"{where}.points[{index}]"
        _check_text(context, f"{point_where}.text", point["text"], "point.text")
        if "term" in point:
            _check_text(context, f"{point_where}.term", point["term"], "point.term")
    _check_sources(context, where, lesson["sources"])
    _check_verified_on(context, where, lesson["verifiedOn"])


def _check_question(
    context: _Context,
    file_where: str,
    theme_id: str,
    objectives: dict[str, list[str]],
    question: dict[str, Any],
) -> None:
    result = context.result
    where = f"{file_where}#{question['id']}"
    if not question["id"].startswith(f"{theme_id}-"):
        result.error(where, f"l'id doit commencer par {theme_id}-")
    if question["id"] in context.question_ids:
        result.error(where, "id de question en double")
    context.question_ids.add(question["id"])
    _check_topics(context, where, objectives, question)

    _check_text(context, f"{where}.prompt", question["prompt"], "question.prompt")
    _check_text(context, f"{where}.explanation", question["explanation"], "question.explanation")

    options = question["options"]
    option_ids = [option["id"] for option in options]
    expected = ["a", "b", "c", "d"][: len(options)]
    if option_ids != expected:
        result.error(where, f"les ids d'options doivent être {', '.join(expected)} dans l'ordre")
    if question["answer"] not in option_ids:
        result.error(where, f"la réponse {question['answer']} ne figure pas parmi les options")

    for option in options:
        option_where = f"{where}.options[{option['id']}]"
        _check_text(context, option_where, option["text"], "option.text")
        for language, text in option["text"].items():
            pattern = _CROSS_REFERENCE.get(language)
            if pattern and pattern.search(text):
                result.error(
                    f"{option_where}.{language}",
                    "une option ne peut pas renvoyer à une autre (l'app mélange l'ordre)",
                )

    for language in sorted(context.allowed):
        texts = [
            _fold(option["text"][language]) for option in options if language in option["text"]
        ]
        if len(texts) != len(set(texts)):
            result.error(f"{where}.options.{language}", "deux options ont le même texte")

    _check_sources(context, where, question["sources"])
    _check_verified_on(context, where, question["verifiedOn"])


def _check_answer_lengths(context: _Context, where: str, questions: list[dict[str, Any]]) -> None:
    """Warn when the right answer is too often the longest option: it becomes guessable."""
    if len(questions) < MIN_QUESTIONS_FOR_LENGTH_CHECK:
        return
    for language in context.required:
        longest = 0
        for question in questions:
            lengths = {
                option["id"]: len(option["text"].get(language, ""))
                for option in question["options"]
            }
            answer = lengths.get(question["answer"], 0)
            others = [length for key, length in lengths.items() if key != question["answer"]]
            if others and answer > max(others):
                longest += 1
        share = longest / len(questions)
        if share > LONGEST_ANSWER_SHARE:
            context.result.warning(
                f"{where}.{language}",
                f"la bonne réponse est l'option la plus longue dans {share:.0%} des questions",
            )


# --- shared checks -----------------------------------------------------------------------


def _check_topics(
    context: _Context, where: str, objectives: dict[str, list[str]], item: dict[str, Any]
) -> None:
    """An item belongs to a known objective and only names notions of that objective."""
    objective = item["objective"]
    if objective not in objectives:
        context.result.error(where, f"objectif inconnu : {objective}")
        return
    for topic in item.get("topics", []):
        if topic not in objectives[objective]:
            context.result.error(where, f"notion inconnue pour {objective} : {topic}")


def _check_text(
    context: _Context,
    where: str,
    value: dict[str, str],
    kind: str,
    required: Iterable[str] | None = None,
) -> None:
    result = context.result
    for language in required if required is not None else context.required:
        if language not in value:
            result.error(where, f"traduction manquante : {language}")
    for language, text in value.items():
        text_where = f"{where}.{language}"
        if language not in context.allowed:
            result.error(text_where, "langue non déclarée dans catalog.json")
        _check_string(context, text_where, text, language, MAX_LENGTH[kind])


def _check_string(context: _Context, where: str, text: str, language: str, limit: int) -> None:
    result = context.result
    if text != text.strip():
        result.error(where, "espace en début ou en fin de texte")
    if "  " in text:
        result.error(where, "double espace")
    if _CONTROL.search(text):
        result.error(where, "retour à la ligne ou caractère de contrôle")
    if unicodedata.normalize("NFC", text) != text:
        result.error(where, "texte non normalisé (NFC)")
    if len(text) > limit:
        result.error(where, f"{len(text)} caractères, maximum {limit}")
    if language == "ar":
        return
    if _SPACE_BEFORE_LOW_PUNCTUATION.search(text):
        result.error(where, "espace avant une virgule ou un point")
    if language == "fr":
        if _FR_MISSING_SPACE.search(text):
            result.error(where, "en français, une espace précède ? ! ; :")
    elif _SPACE_BEFORE_HIGH_PUNCTUATION.search(text):
        result.error(where, "pas d'espace avant ? ! ; : dans cette langue")


def _check_sources(context: _Context, where: str, sources: list[dict[str, str]]) -> None:
    result = context.result
    seen: set[str] = set()
    for index, source in enumerate(sources, start=1):
        source_where = f"{where}.sources[{index}]"
        _check_string(
            context, f"{source_where}.title", source["title"], "", MAX_LENGTH["source.title"]
        )
        url = source["url"]
        if url in seen:
            result.error(source_where, "source en double")
        seen.add(url)
        if url != url.strip() or " " in url:
            result.error(source_where, "espace dans l'URL")
            continue
        parts = urlsplit(url)
        host = (parts.hostname or "").rstrip(".")
        if parts.scheme != "https" or not host:
            result.error(source_where, "l'URL doit commencer par https:// et contenir un domaine")
        elif parts.username or parts.password:
            result.error(source_where, "pas d'identifiants dans l'URL")
        elif not _host_allowed(host, context.domains):
            result.error(
                source_where, f"domaine non autorisé : {host} (voir sources-allowlist.json)"
            )


def _check_verified_on(context: _Context, where: str, value: str) -> None:
    result = context.result
    try:
        verified = date.fromisoformat(value)
    except ValueError:
        result.error(f"{where}.verifiedOn", f"date invalide : {value}")
        return
    if verified > context.today:
        result.error(f"{where}.verifiedOn", f"date dans le futur : {value}")
    elif (context.today - verified).days > STALE_AFTER_DAYS:
        result.warning(f"{where}.verifiedOn", f"vérifié le {value} : fait à contrôler à nouveau")


def _host_allowed(host: str, domains: Iterable[str]) -> bool:
    host = host.lower()
    return any(host == domain or host.endswith(f".{domain}") for domain in domains)


def _fold(text: str) -> str:
    return " ".join(text.casefold().split())
