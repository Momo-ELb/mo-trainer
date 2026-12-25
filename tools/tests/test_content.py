"""Specification tests of the real content: what the plan promises for each ready theme."""

from __future__ import annotations

from pathlib import Path

import pytest

from mo_content import coverage
from mo_content.build import build_packs
from mo_content.common import DEFAULT_CONTENT_DIR, is_shipped
from mo_content.validate import ValidationResult, validate_content


@pytest.fixture(scope="module")
def content() -> ValidationResult:
    return validate_content(DEFAULT_CONTENT_DIR)


def test_content_has_no_error(content: ValidationResult) -> None:
    assert [str(issue) for issue in content.errors] == []


def test_catalog_lists_the_eleven_official_themes(content: ValidationResult) -> None:
    assert content.catalog is not None
    assert len(content.catalog["themes"]) == 11


def test_app_languages(content: ValidationResult) -> None:
    assert content.catalog is not None
    assert content.catalog["languages"]["required"][:2] == ["nl", "fr"]


def test_each_ready_theme_ships_at_least_twenty_questions(content: ValidationResult) -> None:
    assert content.themes, "aucun thème prêt"
    for theme_id, theme in content.themes.items():
        shipped = [question for question in theme["questions"] if is_shipped(question)]
        assert len(shipped) >= 20, theme_id


def test_each_lesson_points_at_an_objective_with_questions(content: ValidationResult) -> None:
    for theme_id, theme in content.themes.items():
        covered = {question["objective"] for question in theme["questions"]}
        for lesson in theme["lessons"]:
            assert lesson["objective"] in covered, f"{theme_id} {lesson['id']}"


def test_the_eleven_themes_are_ready(content: ValidationResult) -> None:
    assert content.catalog is not None
    assert set(content.themes) == {theme["id"] for theme in content.catalog["themes"]}
    assert len(content.themes) == 11


def test_every_question_names_the_official_notions_it_covers(content: ValidationResult) -> None:
    for theme_id, theme in content.themes.items():
        for question in theme["questions"]:
            assert question.get("topics"), f"{theme_id} {question['id']}"


def test_four_official_notions_out_of_five_have_a_question(content: ValidationResult) -> None:
    asked, total = coverage.totals(coverage.content_coverage(content))
    assert asked / total >= 0.8, f"{asked}/{total}"


def test_coverage_report_in_the_repository_is_up_to_date(content: ValidationResult) -> None:
    report = DEFAULT_CONTENT_DIR / coverage.REPORT_NAME
    assert report.read_text(encoding="utf-8") == coverage.report_file(content), (
        "lancer : python -m mo_content coverage --write"
    )


def values_questions(content: ValidationResult) -> list[dict]:
    return [
        question
        for theme in content.themes.values()
        for question in theme["questions"]
        if question["kind"] == "values" and is_shipped(question)
    ]


def test_the_values_lot_has_sixty_questions(content: ValidationResult) -> None:
    assert len(values_questions(content)) >= 60


def test_an_unreviewed_values_question_asks_for_the_review(content: ValidationResult) -> None:
    for question in values_questions(content):
        if question["status"] != "reviewed":
            assert "à relire par Mohamed" in question.get("note", ""), question["id"]


def test_packs_embedded_in_the_android_app_are_up_to_date(tmp_path: Path) -> None:
    embedded = DEFAULT_CONTENT_DIR.parent / "app" / "src" / "main" / "assets" / "content"
    build_packs(DEFAULT_CONTENT_DIR, tmp_path)
    built = sorted(path.name for path in tmp_path.iterdir())

    assert sorted(path.name for path in embedded.iterdir()) == built
    for name in built:
        assert (embedded / name).read_bytes() == (tmp_path / name).read_bytes(), (
            f"{name} : lancer python -m mo_content build --out ../app/src/main/assets/content"
        )
