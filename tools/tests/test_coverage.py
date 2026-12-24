"""Tests of the coverage report: which official notions still lack a question."""

from __future__ import annotations

import pytest
from conftest import TODAY, ContentTree

from mo_content import coverage
from mo_content.__main__ import main
from mo_content.validate import validate_content


def rows(tree: ContentTree) -> list[coverage.ObjectiveCoverage]:
    return coverage.content_coverage(validate_content(tree.write(), today=TODAY))


def test_notions_are_split_in_three_groups(tree: ContentTree) -> None:
    (row,) = rows(tree)
    assert (row.theme, row.objective, row.questions) == ("WO", "WO1", 2)
    assert row.asked == ("huurwaarborg",)
    assert row.lesson_only == ("huurovereenkomst",)
    assert row.missing == ("opzegtermijn",)


def test_a_draft_question_covers_nothing(tree: ContentTree) -> None:
    tree.catalog["questionsPerTheme"] = 1
    tree.theme["questions"][1]["topics"] = ["opzegtermijn"]
    tree.theme["questions"][1]["status"] = "draft"
    (row,) = rows(tree)
    assert row.asked == ("huurwaarborg",)
    assert row.missing == ("opzegtermijn",)


def test_an_added_notion_never_counts(tree: ContentTree) -> None:
    tree.theme["objectives"][0]["topics"].append("+verhuizen")
    tree.theme["questions"][1]["topics"] = ["+verhuizen"]
    (row,) = rows(tree)
    assert row.topics == ("huurovereenkomst", "huurwaarborg", "opzegtermijn")
    assert row.added == ("+verhuizen",)
    assert coverage.totals([row]) == (1, 3)


def test_report_counts_the_added_notions(
    tree: ContentTree, capsys: pytest.CaptureFixture[str]
) -> None:
    tree.theme["objectives"][0]["topics"].append("+verhuizen")
    assert main(["--content", str(tree.write()), "coverage"]) == 0
    assert "Notions ajoutées par nous, hors décompte : 1." in capsys.readouterr().out


def test_totals(tree: ContentTree) -> None:
    tree.theme["questions"][1]["topics"] = ["opzegtermijn", "huurovereenkomst"]
    assert coverage.totals(rows(tree)) == (3, 3)


def test_report_lists_the_gaps(tree: ContentTree, capsys: pytest.CaptureFixture[str]) -> None:
    assert main(["--content", str(tree.write()), "coverage"]) == 0
    output = capsys.readouterr().out
    assert "1 notions sur 3 ont au moins une question (33 %), dans 1 thèmes." in output
    assert "| WO WO1 | 2 | 1/3 | 1 | 1 |" in output
    assert "- WO WO1 : huurovereenkomst, opzegtermijn" in output


def test_stats_show_the_coverage(tree: ContentTree, capsys: pytest.CaptureFixture[str]) -> None:
    assert main(["--content", str(tree.write()), "stats"]) == 0
    assert "| WO Wonen | ready | 1 | 2 | 0 | 2 | 0 | 0 | 1/3 |" in capsys.readouterr().out


def test_write_option_keeps_the_report_in_the_content_folder(tree: ContentTree) -> None:
    content_dir = tree.write()
    assert main(["--content", str(content_dir), "coverage", "--write"]) == 0
    written = (content_dir / coverage.REPORT_NAME).read_text(encoding="utf-8")
    assert written.startswith("# Couverture des objectifs officiels\n")
    assert written == coverage.report_file(validate_content(content_dir, today=TODAY))


def test_without_the_option_nothing_is_written(tree: ContentTree) -> None:
    content_dir = tree.write()
    assert main(["--content", str(content_dir), "coverage"]) == 0
    assert not (content_dir / coverage.REPORT_NAME).exists()
