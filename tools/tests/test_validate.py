"""Unit tests of the editorial rules: one rule, one broken tree, one expected message."""

from __future__ import annotations

import pytest
from conftest import TODAY, ContentTree, make_question

from mo_content.validate import MAX_LENGTH, ValidationResult, validate_content


def check(tree: ContentTree) -> ValidationResult:
    return validate_content(tree.write(), today=TODAY)


def messages(result: ValidationResult) -> list[str]:
    return [str(issue) for issue in result.issues]


def assert_error(tree: ContentTree, fragment: str) -> None:
    result = check(tree)
    assert any(fragment in str(issue) for issue in result.errors), messages(result)


def test_valid_tree_has_no_issue(tree: ContentTree) -> None:
    result = check(tree)
    assert messages(result) == []
    assert result.ok
    assert list(result.themes) == ["WO"]


# --- languages ---------------------------------------------------------------------------


def test_missing_required_translation(tree: ContentTree) -> None:
    del tree.question["prompt"]["fr"]
    assert_error(tree, "WO-001.prompt : traduction manquante : fr")


def test_planned_language_is_accepted(tree: ContentTree) -> None:
    tree.question["prompt"]["en"] = "How much is one plus one?"
    assert check(tree).ok


def test_undeclared_language_is_refused(tree: ContentTree) -> None:
    tree.question["prompt"]["tr"] = "Bir artı bir kaç eder?"
    assert_error(tree, "WO-001.prompt.tr : langue non déclarée")


def test_language_cannot_be_required_and_planned(tree: ContentTree) -> None:
    tree.catalog["languages"]["planned"] = ["fr"]
    assert_error(tree, "à la fois requise et prévue : fr")


# --- texts -------------------------------------------------------------------------------


def test_prompt_too_long(tree: ContentTree) -> None:
    limit = MAX_LENGTH["question.prompt"]
    tree.question["prompt"]["nl"] = "Vraag " + "x" * limit + "?"
    assert_error(tree, f"maximum {limit}")


@pytest.mark.parametrize(
    ("text", "fragment"),
    [
        (" Combien ?", "espace en début ou en fin"),
        ("Combien  font un plus un ?", "double espace"),
        ("Combien\nfont un plus un ?", "caractère de contrôle"),
        ("Combien font un plus un?", "une espace précède"),
        ("Attention: combien ?", "une espace précède"),
        ("Un , deux ?", "espace avant une virgule"),
        ("Cafe\u0301 ou the\u0301 ?", "non normalisé"),
    ],
)
def test_french_text_rules(tree: ContentTree, text: str, fragment: str) -> None:
    tree.question["prompt"]["fr"] = text
    assert_error(tree, fragment)


def test_dutch_has_no_space_before_question_mark(tree: ContentTree) -> None:
    tree.question["prompt"]["nl"] = "Hoeveel is één plus één ?"
    assert_error(tree, "pas d'espace avant")


def test_ellipsis_after_space_is_allowed(tree: ContentTree) -> None:
    tree.question["explanation"]["nl"] = "Je telt er één bij ..."
    assert check(tree).ok


# --- options -----------------------------------------------------------------------------


def test_answer_must_be_an_option(tree: ContentTree) -> None:
    tree.question["answer"] = "d"
    assert_error(tree, "la réponse d ne figure pas parmi les options")


def test_option_ids_follow_the_alphabet(tree: ContentTree) -> None:
    tree.question["options"][2]["id"] = "d"
    assert_error(tree, "doivent être a, b, c dans l'ordre")


def test_two_options_cannot_share_a_text(tree: ContentTree) -> None:
    tree.question["options"][2]["text"]["fr"] = "un DE plus"
    assert_error(tree, "WO-001.options.fr : deux options ont le même texte")


@pytest.mark.parametrize(
    ("language", "text"),
    [
        ("nl", "Alle antwoorden zijn juist"),
        ("nl", "A en B zijn juist"),
        ("fr", "Toutes les réponses sont correctes"),
        ("fr", "Aucune des réponses ci-dessus"),
    ],
)
def test_option_cannot_point_at_another_option(tree: ContentTree, language: str, text: str) -> None:
    tree.question["options"][2]["text"][language] = text
    assert_error(tree, "ne peut pas renvoyer à une autre")


def test_ordinary_words_are_not_cross_references(tree: ContentTree) -> None:
    tree.question["options"][2]["text"]["nl"] = "Na en door de week"
    tree.question["options"][2]["text"]["fr"] = "Il y a et de plus en plus"
    assert check(tree).ok


def test_question_needs_three_options(tree: ContentTree) -> None:
    tree.question["options"].pop()
    assert_error(tree, "questions/0/options")


# --- sources -----------------------------------------------------------------------------


@pytest.mark.parametrize(
    "url",
    [
        "https://www.vlaanderen.be/huurwaarborg",
        "https://publicaties.vlaanderen.be/view-file/74813",
        "https://WWW.VLAANDEREN.BE/huurwaarborg",
    ],
)
def test_allowlisted_hosts(tree: ContentTree, url: str) -> None:
    tree.question["sources"][0]["url"] = url
    assert check(tree).ok


@pytest.mark.parametrize(
    "url",
    [
        "https://www.example.com/huurwaarborg",
        "https://vlaanderen.be.example.com/huurwaarborg",
        "https://nepvlaanderen.be/huurwaarborg",
    ],
)
def test_other_hosts_are_refused(tree: ContentTree, url: str) -> None:
    tree.question["sources"][0]["url"] = url
    assert_error(tree, "domaine non autorisé")


def test_url_with_credentials_is_refused(tree: ContentTree) -> None:
    tree.question["sources"][0]["url"] = "https://user@www.vlaanderen.be/huurwaarborg"
    assert_error(tree, "pas d'identifiants dans l'URL")


def test_http_url_is_refused_by_the_schema(tree: ContentTree) -> None:
    tree.question["sources"][0]["url"] = "http://www.vlaanderen.be/huurwaarborg"
    assert_error(tree, "sources/0/url")


def test_a_question_needs_a_source(tree: ContentTree) -> None:
    tree.question["sources"] = []
    assert_error(tree, "questions/0/sources")


def test_same_source_twice(tree: ContentTree) -> None:
    tree.question["sources"].append(dict(tree.question["sources"][0]))
    assert_error(tree, "source en double")


# --- dates -------------------------------------------------------------------------------


def test_verified_in_the_future(tree: ContentTree) -> None:
    tree.question["verifiedOn"] = "2026-12-25"
    assert_error(tree, "date dans le futur")


def test_invalid_date(tree: ContentTree) -> None:
    tree.question["verifiedOn"] = "2026-02-30"
    assert_error(tree, "date invalide")


def test_old_verification_is_a_warning(tree: ContentTree) -> None:
    tree.question["verifiedOn"] = "2025-12-01"
    result = check(tree)
    assert result.ok
    assert any("à contrôler à nouveau" in str(issue) for issue in result.warnings)


# --- ids and structure -------------------------------------------------------------------


def test_duplicate_question_id(tree: ContentTree) -> None:
    tree.theme["questions"].append(make_question(2))
    assert_error(tree, "WO-002 : id de question en double")


def test_questions_are_sorted_by_id(tree: ContentTree) -> None:
    tree.theme["questions"].reverse()
    assert_error(tree, "rangées par id croissant")


def test_question_id_carries_the_theme_prefix(tree: ContentTree) -> None:
    tree.question["id"] = "GH-001"
    assert_error(tree, "l'id doit commencer par WO-")


def test_unknown_objective(tree: ContentTree) -> None:
    tree.question["objective"] = "WO9"
    assert_error(tree, "objectif inconnu : WO9")


def test_objective_without_question(tree: ContentTree) -> None:
    tree.theme["objectives"].append(
        {"id": "WO2", "title": {"nl": "Afval", "fr": "Déchets"}, "topics": ["sorteren"]}
    )
    assert_error(tree, "WO2 : aucune question livrable pour cet objectif")


def test_official_codes_may_differ_from_the_theme_id(tree: ContentTree) -> None:
    tree.theme["objectives"][0]["id"] = "VO1"
    for item in [*tree.theme["lessons"], *tree.theme["questions"]]:
        item["objective"] = "VO1"
    assert check(tree).ok


def test_question_topic_must_belong_to_its_objective(tree: ContentTree) -> None:
    tree.question["topics"] = ["pmd"]
    assert_error(tree, "WO-001 : notion inconnue pour WO1 : pmd")


def test_lesson_topic_must_belong_to_its_objective(tree: ContentTree) -> None:
    tree.theme["lessons"][0]["topics"] = ["gft"]
    assert_error(tree, "WO-L01 : notion inconnue pour WO1 : gft")


def test_question_needs_a_topic(tree: ContentTree) -> None:
    del tree.question["topics"]
    assert_error(tree, "'topics' is a required property")


def test_objective_needs_topics(tree: ContentTree) -> None:
    tree.theme["objectives"][0]["topics"] = []
    assert_error(tree, "objectives/0/topics")


def test_drafts_do_not_count(tree: ContentTree) -> None:
    tree.question["status"] = "draft"
    assert_error(tree, "1 questions livrables, il en faut au moins 2")


def test_theme_needs_a_shipped_lesson(tree: ContentTree) -> None:
    tree.theme["lessons"][0]["status"] = "draft"
    assert_error(tree, "aucune fiche livrable")


def test_unknown_field_is_refused_by_the_schema(tree: ContentTree) -> None:
    tree.question["difficulty"] = 3
    assert_error(tree, "difficulty")


def test_term_needs_a_dutch_word(tree: ContentTree) -> None:
    del tree.theme["lessons"][0]["points"][0]["term"]["nl"]
    assert_error(tree, "points/0/term")


# --- catalog and files -------------------------------------------------------------------


def test_ready_theme_without_file(tree: ContentTree) -> None:
    tree.catalog["themes"][1]["status"] = "ready"
    assert_error(tree, "statut ready mais themes/gezondheid.json est absent")


def test_planned_theme_with_file(tree: ContentTree) -> None:
    tree.catalog["themes"][0]["status"] = "planned"
    assert_error(tree, "passer le statut à ready")


def test_theme_file_missing_from_catalog(tree: ContentTree) -> None:
    tree.themes["werk"] = tree.theme
    assert_error(tree, "themes/werk.json : thème absent de catalog.json")


def test_orders_have_no_gap(tree: ContentTree) -> None:
    tree.catalog["themes"][1]["order"] = 5
    assert_error(tree, "les ordres doivent aller de 1 à 2 sans trou")


def test_theme_title_matches_the_catalog(tree: ContentTree) -> None:
    tree.theme["title"]["fr"] = "Habitat"
    assert_error(tree, "titre différent de celui de catalog.json")


def test_duplicate_json_key_is_refused(tree: ContentTree) -> None:
    root = tree.write()
    (root / "catalog.json").write_text('{"schemaVersion": 1, "schemaVersion": 1}', encoding="utf-8")
    result = validate_content(root, today=TODAY)
    assert any("clé en double" in str(issue) for issue in result.errors)


def test_missing_catalog(tree: ContentTree) -> None:
    root = tree.write()
    (root / "catalog.json").unlink()
    result = validate_content(root, today=TODAY)
    assert any("catalog.json : fichier introuvable" in str(issue) for issue in result.errors)


# --- guessable answers -------------------------------------------------------------------


def test_longest_answer_warning(tree: ContentTree) -> None:
    tree.catalog["questionsPerTheme"] = 8
    tree.theme["questions"] = [make_question(number) for number in range(1, 9)]
    for question in tree.theme["questions"]:
        question["options"][1]["text"] = {
            "nl": "Eén meer dan het getal in de vraag",
            "fr": "Un de plus que le nombre de la question",
        }
    result = check(tree)
    assert result.ok
    assert any("l'option la plus longue dans 100" in str(issue) for issue in result.warnings)
