"""Tests of the link checker against a local web server: no outside network needed."""

from __future__ import annotations

import threading
from collections.abc import Iterator
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

import pytest
from conftest import TODAY, ContentTree

from mo_content import links
from mo_content.__main__ import main
from mo_content.validate import validate_content


class _Handler(BaseHTTPRequestHandler):
    def do_GET(self) -> None:
        if self.path == "/page":
            self._answer(200, b"gevonden")
        elif self.path == "/":
            self._answer(200, b"home")
        elif self.path == "/moved":
            self.send_response(301)
            self.send_header("Location", "/page")
            self.end_headers()
        elif self.path == "/moved-home":
            self.send_response(302)
            self.send_header("Location", "/")
            self.end_headers()
        elif self.path == "/refused":
            self._answer(403, b"")
        elif self.path == "/gone":
            self._answer(410, b"")
        else:
            self._answer(404, b"")

    def _answer(self, code: int, body: bytes) -> None:
        self.send_response(code)
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def log_message(self, *_: object) -> None:
        """Keep the test output quiet."""


@pytest.fixture(scope="module")
def site() -> Iterator[str]:
    server = ThreadingHTTPServer(("127.0.0.1", 0), _Handler)
    thread = threading.Thread(target=server.serve_forever, daemon=True)
    thread.start()
    yield f"http://127.0.0.1:{server.server_address[1]}"
    server.shutdown()
    server.server_close()


@pytest.mark.parametrize(
    ("path", "state", "detail"),
    [
        ("/page", links.OK, "page trouvée"),
        ("/moved", links.OK, "page trouvée"),
        ("/missing", links.BROKEN, "HTTP 404"),
        ("/gone", links.BROKEN, "HTTP 410"),
        ("/refused", links.UNKNOWN, "HTTP 403"),
        ("/moved-home", links.UNKNOWN, "redirigé vers la page d'accueil"),
    ],
)
def test_check_url(site: str, path: str, state: str, detail: str) -> None:
    status = links.check_url(site + path, timeout=5)
    assert status.state == state
    assert detail in status.detail


def test_unreachable_host_is_not_called_broken() -> None:
    status = links.check_url("http://127.0.0.1:9/page", timeout=2)
    assert status.state == links.UNKNOWN
    assert "pas de réponse" in status.detail


def test_collect_urls_groups_the_items(tree: ContentTree) -> None:
    tree.theme["questions"][1]["sources"].append(
        {
            "title": "Vlaanderen.be: Een woning huren",
            "url": "https://www.vlaanderen.be/een-woning-huren",
        }
    )
    result = validate_content(tree.write(), today=TODAY)
    assert links.collect_urls(result) == {
        "https://www.vlaanderen.be/een-woning-huren": ["WO-002"],
        "https://www.vlaanderen.be/huurwaarborg": ["WO-L01", "WO-001", "WO-002"],
    }


def test_check_links_keeps_the_order() -> None:
    def fake(url: str) -> links.LinkStatus:
        return links.LinkStatus(url, links.OK if url.endswith("a") else links.BROKEN, "test")

    statuses = links.check_links(["https://x/a", "https://x/b", "https://x/ca"], fetch=fake)
    assert [status.state for status in statuses] == [links.OK, links.BROKEN, links.OK]


def test_render_lists_only_what_needs_attention() -> None:
    statuses = [
        links.LinkStatus("https://x/a", links.OK, "page trouvée"),
        links.LinkStatus("https://x/b", links.BROKEN, "HTTP 404"),
        links.LinkStatus("https://x/c", links.UNKNOWN, "HTTP 403"),
    ]
    report = links.render(statuses, {"https://x/b": ["WO-001", "WO-L01"]})
    assert report.startswith("3 liens contrôlés : 1 trouvés, 1 disparus, 1 à contrôler à la main.")
    assert "| Disparu | https://x/b | HTTP 404 | WO-001, WO-L01 |" in report
    assert "| À contrôler | https://x/c | HTTP 403 |  |" in report
    assert "https://x/a" not in report


def test_links_command_fails_on_a_missing_page(
    tree: ContentTree, monkeypatch: pytest.MonkeyPatch, capsys: pytest.CaptureFixture[str]
) -> None:
    root = str(tree.write())

    monkeypatch.setattr(
        links, "check_url", lambda url: links.LinkStatus(url, links.OK, "page trouvée")
    )
    assert main(["--content", root, "links"]) == 0
    assert "1 liens contrôlés : 1 trouvés" in capsys.readouterr().out

    monkeypatch.setattr(
        links, "check_url", lambda url: links.LinkStatus(url, links.BROKEN, "HTTP 404")
    )
    assert main(["--content", root, "links"]) == 1
    assert (
        "| Disparu | https://www.vlaanderen.be/huurwaarborg | HTTP 404 |" in capsys.readouterr().out
    )
