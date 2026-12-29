"""Exercise the actual HTTPS Worker and local D1 with a disposable dedicated-server identity."""
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
from tempfile import TemporaryDirectory
import re
import secrets
import requests
from test_delivery import worker


def check(path):
    issuer, world, server = [secrets.token_urlsafe(48) for _ in range(3)]
    with worker(path, "launcher", server, world, issuer) as (publisher, launcher):
        site = launcher.endpoint.removesuffix("/v1/")
        api = site + "/v1/account/"
        uuid = "12345678-1234-4123-8123-123456789abc"
        profile = dict(name="Avery_7", uuid=uuid)
        auth = {"Authorization": "Bearer " + issuer}
        browser = {"Origin": site, "X-Exilecraft": "website"}

        def client():
            session = requests.Session()
            session.trust_env = False
            session.verify = str(path / "cert.pem")
            return session

        a, b = client(), client()

        def issue(person=profile):
            result = a.post(api+"issue", json=person, headers=auth)
            assert result.ok and "no-store" in result.headers["Cache-Control"]
            assert re.fullmatch("[a-f0-9]{64}", result.text)
            return result.text

        def redeem(session, ticket):
            return session.post(api+"connect", json={"ticket": ticket}, headers=browser)

        def me(session):
            return session.get(api+"me").json()

        assert 'href="/world#account"' in a.get(site+"/").text
        assert 'id="minecraft"' in a.get(site+"/world").text
        assert not me(a)
        for session in (publisher.session, launcher.session, a):
            assert session.post(api+"issue", json=profile).status_code == 403
        for key in (server, world):
            assert a.post(api+"issue", json=profile, headers={"Authorization":"Bearer "+key}).status_code == 403
        for bad in (dict(uuid="bad"), dict(name="<fake>"), dict(name="a"*17)):
            assert a.post(api+"issue", json=profile | bad, headers=auth).status_code == 400
        assert a.post(api+"issue", json=profile, headers=auth | {"Host":"other.example"}).status_code == 404
        assert a.get(api+"issue", headers=auth).status_code == 405
        first, ticket = issue(), issue()
        assert redeem(a, first).status_code == 410
        assert redeem(a, "0"*64).status_code == 410
        data = {"ticket": ticket}
        for headers in ({}, {"Origin": site}, browser | {"Origin":"https://other.example"}):
            assert a.post(api+"connect", json=data, headers=headers).status_code == 403
        assert a.post(api+"preview", json=data, headers=browser).json() == {"name":"Avery_7"}
        assert not me(a)
        with ThreadPoolExecutor(2) as pool:
            results = list(pool.map(lambda session: redeem(session, ticket), (a,b)))
        assert sorted(r.status_code for r in results) == [200,410]
        success = next(r for r in results if r.ok)
        for term in ("__Host-exilecraft=", "Path=/", "Secure", "HttpOnly", "SameSite=Lax", "Max-Age=604800"):
            assert term in success.headers["Set-Cookie"]
        if not results[0].ok:
            a,b = b,a
        assert me(a)["name"] == "Avery_7" and not me(b)
        assert redeem(b, ticket).status_code == 410
        for route in ("/world","/world/snapshot.json","/v1/account/me"):
            text = a.get(site+route).text
            assert all(value not in text for value in (uuid,uuid.replace("-", ""),ticket,issuer))
        assert a.get(site+"/v1/channels/nightly").status_code == 401
        assert a.put(site+"/v1/world/players", json={}).status_code == 403
        assert a.post(api+"logout").status_code == 403 and me(a)
        b.cookies.update(a.cookies)
        assert redeem(a, issue(profile | {"name":"NewName"})).ok
        assert not me(b) and me(a)["name"] == "NewName"
        b.cookies.update(a.cookies)
        assert a.post(api+"logout", json={}, headers=browser).ok
        assert not me(b) and not me(a)
        assert redeem(a, issue()).ok
        stale = issue()
        process = launcher.local_process
        process.stdin.write("expire\n")
        process.stdin.flush()
        assert process.stdout.readline().strip() == "expired"
        assert not me(a) and redeem(b, stale).status_code == 410
        print("PASS server authority, origin, one-time exchange, account switch, privacy, logout and expiry")


if __name__ == "__main__":
    with TemporaryDirectory() as folder:
        check(Path(folder))
