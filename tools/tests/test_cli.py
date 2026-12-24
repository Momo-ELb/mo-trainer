"""End-to-end tests: the commands exactly as the CI and a developer run them."""

from __future__ import annotations

import json
import subprocess
import sys
from pathlib import Path

import pytest
from conftest import ContentTree

from mo_content.__main__ import main
from mo_content.common import REPO_ROOT

TOOLS_DIR = REPO_ROOT / "tools"


def test_validate_succeeds(tree: ContentTree, capsys: pytest.CaptureFixture[str]) -> None:
    assert main(["--content", str(tree.write()), "validate"]) == 0
    assert "0 erreur(s), 0 alerte(s)" in capsys.readouterr().out


def test_validate_fails_on_error(tree: ContentTree, capsys: pytest.CaptureFixture[str]) -> None:
    tree.question["answer"] = "d"
    assert main(["--content", str(tree.write()), "validate"]) == 1
    output = capsys.readouterr().out
    assert "ERREUR" in output
    assert "1 erreur(s)" in output


def test_strict_fails_on_warning(tree: ContentTree) -> None:
    tree.question["verifiedOn"] = "2020-01-01"
    root = str(tree.write())
    assert main(["--content", root, "validate"]) == 0
    assert main(["--content", root, "validate", "--strict"]) == 1


def test_build_writes_the_packs(
    tree: ContentTree, tmp_path: Path, capsys: pytest.CaptureFixture[str]
) -> None:
    out = tmp_path / "packs"
    assert main(["--content", str(tree.write()), "build", "--out", str(out)]) == 0
    assert "fr.json : 1 thèmes, 1 fiches, 2 questions" in capsys.readouterr().out
    assert json.loads((out / "manifest.json").read_text(encoding="utf-8"))["contentVersion"] == 7


def test_build_refuses_invalid_content(
    tree: ContentTree, tmp_path: Path, capsys: pytest.CaptureFixture[str]
) -> None:
    tree.question["sources"][0]["url"] = "https://www.example.com/"
    out = tmp_path / "packs"
    assert main(["--content", str(tree.write()), "build", "--out", str(out)]) == 1
    assert "Rien n'a été généré" in capsys.readouterr().out
    assert not out.exists()


def test_stats_prints_a_table(tree: ContentTree, capsys: pytest.CaptureFixture[str]) -> None:
    assert main(["--content", str(tree.write()), "stats"]) == 0
    output = capsys.readouterr().out
    assert "| WO Wonen | ready | 1 | 2 | 0 | 2 | 0 | 0 | 1/3 |" in output
    assert "| GH Gezondheid | planned |" in output


def test_module_runs_on_the_real_content(tmp_path: Path) -> None:
    """The same two commands as the CI, on the repository content."""
    validate = subprocess.run(
        [sys.executable, "-m", "mo_content", "validate"],
        cwd=TOOLS_DIR,
        capture_output=True,
        text=True,
        check=False,
    )
    assert validate.returncode == 0, validate.stdout + validate.stderr

    out = tmp_path / "packs"
    build = subprocess.run(
        [sys.executable, "-m", "mo_content", "build", "--out", str(out)],
        cwd=TOOLS_DIR,
        capture_output=True,
        text=True,
        check=False,
    )
    assert build.returncode == 0, build.stdout + build.stderr
    assert (out / "manifest.json").is_file()
