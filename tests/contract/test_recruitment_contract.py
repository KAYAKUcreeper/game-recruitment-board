"""Contract checks validate the real HTTP response, including successful operations."""
from datetime import datetime, timedelta, timezone
import subprocess
import uuid
import http.client
import json
from contextlib import closing
from urllib.parse import urlsplit

import requests
from hypothesis import seed, settings
from conftest import RECRUITMENT_SCHEMA as SCHEMA, ROOT, BASE_URL, CHECKS, call, token


def actor():
    session = requests.Session()
    credentials = {"loginId": "rc_" + uuid.uuid4().hex[:20], "password": uuid.uuid4().hex, "displayName": "同じ表示名"}
    assert call(session, "/accounts", "POST", credentials).status_code == 201
    assert call(session, "/auth/login", "POST", {k: credentials[k] for k in ("loginId", "password")}).status_code == 200
    return session


def request(session, path, method="GET", body=None, params=None, recruitment_id=None, media_type="application/json"):
    kwargs = {"query": params} if params else {}
    if recruitment_id:
        kwargs["path_parameters"] = {"recruitmentId": recruitment_id}
    if method == "POST":
        kwargs["headers"] = {"X-XSRF-TOKEN": token(session)}
    if body is not None:
        kwargs.update(body=body, media_type=media_type)
    case = SCHEMA[path][method].Case(**kwargs)
    response = case.call_and_validate(base_url=BASE_URL, session=session, timeout=10, checks=CHECKS)
    assert response.headers.get("cache-control") == ["no-store"]
    return response


def future():
    return (datetime.now(timezone.utc) + timedelta(days=1)).replace(second=0, microsecond=0).isoformat()


def create(owner):
    response = request(owner, "/recruitments", "POST", {"game": "VALORANT", "title": "契約テスト", "description": "本文\n二行目", "startsAt": future(), "capacity": 1, "meetingInfo": "秘密"})
    assert response.status_code == 201
    return response.json()["id"]


DETAIL = "/recruitments/{recruitmentId}"
JOIN = DETAIL + "/participations/me"
CANCEL = JOIN + "/cancel"
MEETING = DETAIL + "/meeting-info"


def test_malformed_query_encoding_returns_validation_error():
    # Send the raw target: requests would normalize these invalid percent escapes.
    url = urlsplit(BASE_URL)
    with closing(http.client.HTTPConnection(url.hostname, url.port, timeout=10)) as connection:
        for value in ("%", "%GG", "%FF", "%E0%A4"):
            connection.request("GET", url.path + "/recruitments?page=" + value)
            response = connection.getresponse()
            body = json.loads(response.read())
            assert response.status == 400
            assert response.getheader("Cache-Control") == "no-store"
            assert body["code"] == "VALIDATION_ERROR"
            assert body["fields"] == []


def test_all_twelve_operations_and_explicit_errors():
    with actor() as owner, actor() as player, requests.Session() as guest:
        recruitment = create(owner)
        def req(session, path, method="GET", body=None, **kwargs):
            return request(session, path, method, body, recruitment_id=recruitment if "{" in path else None, **kwargs)
        assert req(guest, "/games").status_code == 200
        assert req(guest, "/recruitments").status_code == 200
        assert "meetingInfo" not in req(guest, DETAIL).json()
        assert req(guest, MEETING).status_code == 401
        assert req(player, MEETING).status_code == 403
        assert req(player, DETAIL + "/close", "POST").status_code == 403
        assert req(owner, JOIN, "POST").json()["code"] == "OWN_RECRUITMENT"
        assert req(player, JOIN, "POST").status_code == 201
        assert req(player, JOIN, "POST").json()["code"] == "ALREADY_PARTICIPATING"
        assert req(player, "/me/recruitments", params={"kind": "participating", "period": "upcoming"}).json()["items"]
        assert req(player, MEETING).json()["text"] == "秘密"
        assert req(owner, MEETING, "POST", {"text": "更新\n合流"}).status_code == 200
        assert req(owner, DETAIL + "/close", "POST").status_code == 200
        assert req(owner, DETAIL + "/reopen", "POST").json()["code"] == "RECRUITMENT_FULL"
        assert req(player, CANCEL, "POST").json()["state"] == "MANUALLY_CLOSED"
        assert req(owner, DETAIL + "/reopen", "POST").json()["state"] == "OPEN"
        assert req(owner, DETAIL + "/cancel", "POST").json()["state"] == "CANCELLED"
        assert req(owner, MEETING, "POST", {"text": "不可"}).status_code == 409
        assert request(owner, DETAIL, recruitment_id=str(uuid.uuid4())).status_code == 404
        assert req(owner, "/me/recruitments", params={"kind": "bad", "period": "past"}).status_code == 400
        assert request(owner, "/recruitments", "POST", {"game": "UNKNOWN"}).status_code == 400
        assert request(owner, "/recruitments", "POST", "bad", media_type="text/plain").status_code == 415


@SCHEMA.parametrize()
@seed(20261010)
@settings(max_examples=20, deadline=None)
def test_generated_recruitment(case):
    with actor() as owner, actor() as player:
        recruitment = create(owner)
        active = owner
        if case.path in (JOIN, CANCEL) or (case.path == MEETING and case.method == "GET"):
            active = player
        if case.path in (CANCEL, MEETING):
            assert request(player, JOIN, "POST", recruitment_id=recruitment).status_code == 201
        if case.path == DETAIL + "/reopen":
            assert request(owner, DETAIL + "/close", "POST", recruitment_id=recruitment).status_code == 200
        if "{recruitmentId}" in case.path:
            case.path_parameters = {"recruitmentId": recruitment}
        if case.method == "POST":
            case.headers = {**(case.headers or {}), "X-XSRF-TOKEN": token(active)}
        case.cookies = {"auth_token": active.cookies.get("auth_token"), "XSRF-TOKEN": active.cookies.get("XSRF-TOKEN")}
        response = case.call_and_validate(base_url=BASE_URL, session=active, timeout=10, checks=CHECKS)
        # Coverage also probes unsupported methods such as TRACE, rejected by Tomcat
        # before application filters. Match auth tests: no-store applies to API GET/POST.
        if case.method in ("GET", "POST"):
            assert response.headers.get("cache-control") == ["no-store"]


def test_repeat_registration_creation_and_participation_after_reset():
    # The reset script is guarded by the database name; never run against another URL.
    assert BASE_URL == "http://127.0.0.1:8081/api"
    for _ in range(2):
        subprocess.run([str(ROOT / "scripts/reset-contract-db.sh")], check=True, capture_output=True)
        with requests.Session() as owner, requests.Session() as player:
            for session, login_id in ((owner, "reset_same_owner"), (player, "reset_same_player")):
                credentials = {"loginId": login_id, "password": "repeat-test-passphrase", "displayName": "反復テスト"}
                assert call(session, "/accounts", "POST", credentials).status_code == 201
                assert call(session, "/auth/login", "POST", {k: credentials[k] for k in ("loginId", "password")}).status_code == 200
            recruitment = create(owner)
            assert request(player, JOIN, "POST", recruitment_id=recruitment).status_code == 201
