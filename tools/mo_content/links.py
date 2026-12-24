"""Checks that every source URL still answers.

Each question sends the candidate to an official page. A page that moved breaks that promise,
so a scheduled workflow fetches every source. A missing page (404, 410) fails the run.
A refusal or a timeout is only reported: public sites sometimes turn automated visitors away.
"""

from __future__ import annotations

import urllib.error
import urllib.request
from collections.abc import Callable, Iterable
from concurrent.futures import ThreadPoolExecutor
from dataclasses import dataclass
from urllib.parse import urlsplit

from .validate import ValidationResult

USER_AGENT = "mo-trainer-link-check/1.0 (+https://github.com/Momo-ELb/mo-trainer)"
TIMEOUT_SECONDS = 20
GONE = frozenset({404, 410})

OK = "ok"
BROKEN = "broken"
UNKNOWN = "unknown"


@dataclass(frozen=True)
class LinkStatus:
    url: str
    state: str
    detail: str


def collect_urls(result: ValidationResult) -> dict[str, list[str]]:
    """Every source URL of the loaded themes, with the ids of the items that cite it."""
    urls: dict[str, list[str]] = {}
    for theme in result.themes.values():
        for item in [*theme["lessons"], *theme["questions"]]:
            for source in item["sources"]:
                urls.setdefault(source["url"], []).append(item["id"])
    return dict(sorted(urls.items()))


def check_url(url: str, timeout: float = TIMEOUT_SECONDS) -> LinkStatus:
    """Fetch one URL and say whether the page is there, gone, or could not be judged."""
    request = urllib.request.Request(
        url, headers={"User-Agent": USER_AGENT, "Accept-Language": "nl,fr;q=0.8,en;q=0.5"}
    )
    try:
        with urllib.request.urlopen(request, timeout=timeout) as response:
            response.read(1)
            final_url = response.geturl()
    except urllib.error.HTTPError as problem:
        state = BROKEN if problem.code in GONE else UNKNOWN
        return LinkStatus(url, state, f"HTTP {problem.code}")
    except (urllib.error.URLError, TimeoutError, OSError) as problem:
        reason = getattr(problem, "reason", problem)
        return LinkStatus(url, UNKNOWN, f"pas de réponse ({reason})")

    if _landed_on_home_page(url, final_url):
        return LinkStatus(url, UNKNOWN, f"redirigé vers la page d'accueil ({final_url})")
    return LinkStatus(url, OK, "page trouvée")


def check_links(
    urls: Iterable[str],
    fetch: Callable[[str], LinkStatus] = check_url,
    workers: int = 4,
) -> list[LinkStatus]:
    """Check the URLs a few at a time and return the statuses in the order given."""
    with ThreadPoolExecutor(max_workers=workers) as pool:
        return list(pool.map(fetch, list(urls)))


def render(statuses: list[LinkStatus], usage: dict[str, list[str]]) -> str:
    """Markdown report: the links that need attention, then the totals."""
    counts = {
        state: sum(1 for status in statuses if status.state == state)
        for state in (OK, BROKEN, UNKNOWN)
    }
    lines = [
        f"{len(statuses)} liens contrôlés : {counts[OK]} trouvés, "
        f"{counts[BROKEN]} disparus, {counts[UNKNOWN]} à contrôler à la main.",
    ]
    attention = [status for status in statuses if status.state != OK]
    if attention:
        lines += ["", "| État | Lien | Détail | Utilisé par |", "| --- | --- | --- | --- |"]
        for status in sorted(attention, key=lambda item: (item.state, item.url)):
            label = "Disparu" if status.state == BROKEN else "À contrôler"
            used_by = ", ".join(usage.get(status.url, []))
            lines.append(f"| {label} | {status.url} | {status.detail} | {used_by} |")
    return "\n".join(lines)


def _landed_on_home_page(url: str, final_url: str) -> bool:
    asked, landed = urlsplit(url), urlsplit(final_url)
    return asked.path.strip("/") != "" and landed.path.strip("/") == "" and not landed.query
