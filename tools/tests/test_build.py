"""Integration tests of the pack builder: what the Android app will actually read."""

from __future__ import annotations

import hashlib
import json
from pathlib import Path
from typing import Any

import pytest
from conftest import TODAY, ContentTree
from jsonschema import Draft202012Validator

from mo_content.build import BuildError, build_packs, typeset
from mo_content.common import DEFAULT_CONTENT_DIR


def build(tree: ContentTree, out: Path) -> dict[str, Any]:
    manifest, _ = build_packs(tree.write(), out, today=TODAY)
    return manifest


def read(path: Path) -> Any:
    return json.loads(path.read_text(encoding="utf-8"))


def schema(name: str) -> Draft202012Validator:
    return Draft202012Validator(read(DEFAULT_CONTENT_DIR / "schema" / name))


# --- typography --------------------------------------------------------------------------


@pytest.mark.parametrize(
    ("text", "language", "expected"),
    [
        ("Qui paie ?", "fr", "Qui paie\u00a0?"),
        ("Attention : c'est interdit !", "fr", "Attention\u00a0: c\u2019est interdit\u00a0!"),
        ("Que signifie « pmd » ?", "fr", "Que signifie «\u00a0pmd\u00a0»\u00a0?"),
        ("Wie betaalt 's avonds?", "nl", "Wie betaalt \u2019s avonds?"),
        ("Wie: de huurder", "nl", "Wie: de huurder"),
    ],
)
def test_typeset(text: str, language: str, expected: str) -> None:
    assert typeset(text, language) == expected


# --- packs -------------------------------------------------------------------------------


def test_one_pack_per_required_language(tree: ContentTree, tmp_path: Path) -> None:
    out = tmp_path / "packs"
    manifest = build(tree, out)

    assert sorted(path.name for path in out.iterdir()) == ["fr.json", "manifest.json", "nl.json"]
    assert [pack["language"] for pack in manifest["packs"]] == ["nl", "fr"]
    assert manifest["contentVersion"] == 7
    assert list(schema("manifest.schema.json").iter_errors(manifest)) == []
    for language in ("nl", "fr"):
        pack = read(out / f"{language}.json")
        assert list(schema("pack.schema.json").iter_errors(pack)) == []
        assert pack["language"] == language
        assert pack["contentVersion"] == 7


def test_pack_holds_one_language_only(tree: ContentTree, tmp_path: Path) -> None:
    out = tmp_path / "packs"
    build(tree, out)
    question = read(out / "fr.json")["themes"][0]["questions"][0]

    assert question["prompt"] == "Combien font 1 plus un\u00a0?"
    assert question["options"][1] == {"id": "b", "text": "Un de plus"}
    assert question["answer"] == "b"
    assert question["sources"][0]["url"] == "https://www.vlaanderen.be/huurwaarborg"
    assert "status" not in question


def test_dutch_term_and_its_gloss(tree: ContentTree, tmp_path: Path) -> None:
    out = tmp_path / "packs"
    build(tree, out)
    dutch = read(out / "nl.json")["themes"][0]["lessons"][0]["points"]
    french = read(out / "fr.json")["themes"][0]["lessons"][0]["points"]

    assert dutch[0] == {"text": "Het contract is schriftelijk.", "term": "het huurcontract"}
    assert french[0]["term"] == "het huurcontract"
    assert french[0]["termGloss"] == "le bail"
    assert french[1] == {"text": "C\u2019est gratuit."}


def test_drafts_and_notes_stay_in_the_repository(tree: ContentTree, tmp_path: Path) -> None:
    tree.catalog["questionsPerTheme"] = 1
    tree.theme["questions"][1]["status"] = "draft"
    tree.question["note"] = "note interne"
    out = tmp_path / "packs"
    manifest = build(tree, out)
    questions = read(out / "nl.json")["themes"][0]["questions"]

    assert [question["id"] for question in questions] == ["WO-001"]
    assert "note" not in questions[0]
    assert manifest["packs"][0]["questions"] == 1


def test_manifest_matches_the_files(tree: ContentTree, tmp_path: Path) -> None:
    out = tmp_path / "packs"
    manifest = build(tree, out)
    for pack in manifest["packs"]:
        data = (out / pack["file"]).read_bytes()
        assert pack["sha256"] == hashlib.sha256(data).hexdigest()
        assert pack["bytes"] == len(data)
        assert (pack["themes"], pack["lessons"], pack["questions"]) == (1, 1, 2)


def test_manifest_lists_planned_themes(tree: ContentTree, tmp_path: Path) -> None:
    manifest = build(tree, tmp_path / "packs")
    assert manifest["catalog"] == [
        {
            "id": "WO",
            "slug": "wonen",
            "order": 1,
            "available": True,
            "title": {"nl": "Wonen", "fr": "Logement"},
        },
        {
            "id": "GH",
            "slug": "gezondheid",
            "order": 2,
            "available": False,
            "title": {"nl": "Gezondheid", "fr": "Santé"},
        },
    ]


def test_build_is_deterministic(tree: ContentTree, tmp_path: Path) -> None:
    first = build(tree, tmp_path / "first")
    second = build(tree, tmp_path / "second")
    assert first == second
    for name in ("nl.json", "fr.json", "manifest.json"):
        assert (tmp_path / "first" / name).read_bytes() == (tmp_path / "second" / name).read_bytes()


def test_planned_language_ships_only_when_complete(tree: ContentTree, tmp_path: Path) -> None:
    tree.question["prompt"]["en"] = "How much is one plus one?"
    partial = build(tree, tmp_path / "partial")
    assert [pack["language"] for pack in partial["packs"]] == ["nl", "fr"]

    _translate(tree.theme)
    _translate(tree.catalog["themes"])
    complete = build(tree, tmp_path / "complete")
    assert [pack["language"] for pack in complete["packs"]] == ["nl", "fr", "en"]
    english = read(tmp_path / "complete" / "en.json")
    assert english["themes"][0]["title"] == "en: Wonen"
    assert complete["catalog"][1]["title"]["en"] == "en: Gezondheid"


def test_stale_packs_are_removed(tree: ContentTree, tmp_path: Path) -> None:
    out = tmp_path / "packs"
    out.mkdir()
    (out / "tr.json").write_text("{}", encoding="utf-8")
    build(tree, out)
    assert not (out / "tr.json").exists()


def test_invalid_content_writes_nothing(tree: ContentTree, tmp_path: Path) -> None:
    tree.question["answer"] = "d"
    out = tmp_path / "packs"
    with pytest.raises(BuildError) as raised:
        build_packs(tree.write(), out, today=TODAY)
    assert any("ne figure pas parmi les options" in str(issue) for issue in raised.value.issues)
    assert not out.exists()


def _translate(value: Any) -> None:
    """Add an English text next to every Dutch one, in place."""
    if isinstance(value, dict):
        if "nl" in value and all(isinstance(text, str) for text in value.values()):
            value["en"] = f"en: {value['nl']}"
            return
        for child in value.values():
            _translate(child)
    elif isinstance(value, list):
        for child in value:
            _translate(child)
