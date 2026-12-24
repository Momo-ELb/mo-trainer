"""Command line: python -m mo_content validate | build | stats | coverage | links (from tools/)."""

from __future__ import annotations

import argparse
import sys
from pathlib import Path

from . import coverage, links
from .build import BuildError, build_packs
from .common import DEFAULT_CONTENT_DIR, DEFAULT_OUT_DIR, Issue
from .stats import render
from .validate import validate_content


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(
        prog="mo_content",
        description="Valide le contenu de MO Trainer et génère les packs par langue.",
    )
    parser.add_argument(
        "--content",
        type=Path,
        default=DEFAULT_CONTENT_DIR,
        help="dossier du contenu (par défaut : content/ à la racine du dépôt)",
    )
    commands = parser.add_subparsers(dest="command", required=True)

    validate = commands.add_parser("validate", help="contrôle les fichiers sources")
    validate.add_argument("--strict", action="store_true", help="échoue aussi sur les alertes")

    build = commands.add_parser("build", help="génère les packs et le manifeste")
    build.add_argument("--out", type=Path, default=DEFAULT_OUT_DIR, help="dossier de sortie")

    commands.add_parser("stats", help="affiche les compteurs par thème (tableau Markdown)")
    commands.add_parser("links", help="contrôle que les sources répondent encore (réseau requis)")
    covered = commands.add_parser(
        "coverage", help="notions officielles couvertes par les questions"
    )
    covered.add_argument("--write", action="store_true", help="écrit aussi content/COUVERTURE.md")

    arguments = parser.parse_args(argv)
    if arguments.command == "validate":
        return _validate(arguments.content, arguments.strict)
    if arguments.command == "build":
        return _build(arguments.content, arguments.out)
    if arguments.command == "links":
        return _links(arguments.content)
    if arguments.command == "coverage":
        return _coverage(arguments.content, arguments.write)
    return _stats(arguments.content)


def _validate(content_dir: Path, strict: bool) -> int:
    result = validate_content(content_dir)
    _print_issues(result.issues)
    print(f"{len(result.errors)} erreur(s), {len(result.warnings)} alerte(s)")
    failed = bool(result.errors) or (strict and bool(result.warnings))
    return 1 if failed else 0


def _build(content_dir: Path, out_dir: Path) -> int:
    try:
        manifest, result = build_packs(content_dir, out_dir)
    except BuildError as problem:
        _print_issues(problem.issues)
        print(f"Rien n'a été généré : {problem}")
        return 1
    _print_issues(result.warnings)
    for pack in manifest["packs"]:
        print(
            f"{pack['file']} : {pack['themes']} thèmes, {pack['lessons']} fiches, "
            f"{pack['questions']} questions, {pack['bytes']} octets"
        )
    print(f"Contenu version {manifest['contentVersion']} écrit dans {out_dir}")
    return 0


def _stats(content_dir: Path) -> int:
    result = validate_content(content_dir)
    print(render(result))
    return 0 if result.ok else 1


def _coverage(content_dir: Path, write: bool = False) -> int:
    result = validate_content(content_dir)
    print(coverage.render(result))
    if write:
        (content_dir / coverage.REPORT_NAME).write_text(
            coverage.report_file(result), encoding="utf-8"
        )
    return 0 if result.ok else 1


def _links(content_dir: Path) -> int:
    result = validate_content(content_dir)
    usage = links.collect_urls(result)
    statuses = links.check_links(usage, fetch=links.check_url)
    print(links.render(statuses, usage))
    return 1 if any(status.state == links.BROKEN for status in statuses) else 0


def _print_issues(issues: list[Issue]) -> None:
    for issue in issues:
        print(issue)


if __name__ == "__main__":
    sys.exit(main())
