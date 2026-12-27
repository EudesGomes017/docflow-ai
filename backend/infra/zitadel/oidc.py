"""Provisionamento local AUTH-002. Execute no Linux com armazenamento privado."""
import base64
import getpass
import hashlib
import http.client
import json
import os
from pathlib import Path
import secrets
import sys
from urllib.parse import urlencode, urlsplit

ISSUER = "http://auth.localhost:8081"
APP = "http://app.localhost:8081/"
CALLBACK = APP + "api/login/oauth2/code/zitadel"
HOME = Path.home() / ".docflow-auth002"
CONFIG = dict(redirectUris=[CALLBACK], postLogoutRedirectUris=[APP],
              responseTypes=["OIDC_RESPONSE_TYPE_CODE"],
              grantTypes=["OIDC_GRANT_TYPE_AUTHORIZATION_CODE"],
              appType="OIDC_APP_TYPE_WEB", authMethodType="OIDC_AUTH_METHOD_TYPE_BASIC",
              devMode=True)


def request(path, body=None, auth=None):
    conn = http.client.HTTPConnection("127.0.0.1", 8081, timeout=15)
    headers = {"Host": "auth.localhost:8081", "Content-Type": "application/json"}
    if auth:
        headers["Authorization"] = "Bearer " + auth
    try:
        conn.request("GET" if body is None else "POST", path,
                     None if body is None else json.dumps(body), headers)
        res = conn.getresponse()
        return res.status, res.getheader("Location", ""), res.read()
    finally:
        conn.close()


def read(path, body=None, auth=None):
    status, _, raw = request(path, body, auth)
    if status != 200:
        raise SystemExit(f"{path} HTTP {status}")
    return json.loads(raw)


def check(ok, msg):
    if not ok:
        raise SystemExit(msg)


def save(file, data):
    with file.open("x") as out:
        json.dump(data, out)


def provision(token):
    def api(path, body):
        return read("/management/v1/" + path, body, token)

    def find(path, key, value):
        page = api(path + "/_search", {"query": {"limit": 100}})
        rows = page.get("result", [])
        check(int(page.get("details", {}).get("totalResult", 0)) <= len(rows),
              "Lista incompleta")
        hits = [r for r in rows if r[key] == value]
        check(len(hits) <= 1, "Nome ambiguo")
        return hits[0] if hits else None

    project = find("projects", "name", "DocFlow AI")
    pid = project["id"] if project else api("projects", {"name": "DocFlow AI"})["id"]
    path = f"projects/{pid}/apps"
    name = "DocFlow Backend"
    file = HOME / "client.json"
    if not find(path, "name", name):
        check(not file.exists(), "Cliente local divergente")
        created = api(path + "/oidc", dict(name=name, **CONFIG))
        save(file, {key: created[key] for key in ("clientId", "clientSecret")})
    config = find(path, "name", name)["oidcConfig"]
    check(file.exists() and config["clientId"] == json.loads(file.read_text())["clientId"],
          "Verifique o cliente existente")
    # Proto3 omite os enums de valor zero na resposta da Management API.
    config.setdefault("appType", "OIDC_APP_TYPE_WEB")
    config.setdefault("authMethodType", "OIDC_AUTH_METHOD_TYPE_BASIC")
    for key, value in CONFIG.items():
        check(config.get(key) == value, "Divergencia em " + key)
    print("OIDC OK")
    username = "docflow-dev"
    file = HOME / "user.json"
    user = find("users", "userName", username)
    if not user:
        check(not file.exists(), "Usuario local divergente")
        password = secrets.token_urlsafe(28) + "aA1!"
        result = api("users/human", dict(userName=username, initialPassword=password,
                     profile=dict(firstName="Dev", lastName="DocFlow"),
                     email=dict(email="docflow-dev@example.invalid", isEmailVerified=True)))
        save(file, dict(id=result["userId"], password=password))
    else:
        check(file.exists() and user["id"] == json.loads(file.read_text())["id"],
              "Verifique o usuario existente")
    uid = json.loads(file.read_text())["id"]
    memberships = api(f"users/{uid}/memberships/_search", {})
    check(not memberships.get("result"), "Usuario com atribuicoes administrativas")
    print("Usuario OK")


def validate():
    meta = read("/.well-known/openid-configuration")
    check(meta["issuer"] == ISSUER and "S256" in meta["code_challenge_methods_supported"]
          and meta["jwks_uri"].startswith(ISSUER + "/")
          and read(urlsplit(meta["jwks_uri"]).path)["keys"], "Discovery/JWKS")
    digest = hashlib.sha256(secrets.token_urlsafe(48).encode()).digest()
    params = dict(client_id=json.loads((HOME / "client.json").read_text())["clientId"],
                  scope="openid profile email", response_type="code",
                  state=secrets.token_urlsafe(), nonce=secrets.token_urlsafe(),
                  code_challenge_method="S256",
                  code_challenge=base64.urlsafe_b64encode(digest).decode().rstrip("="))
    for valid in (True, False):
        params["redirect_uri"] = CALLBACK if valid else APP + "invalid"
        status, location, _ = request("/oauth/v2/authorize?" + urlencode(params))
        if valid:
            check(status in (302, 303, 307) and location.startswith(ISSUER + "/ui/v2/login"),
                  f"Login HTTP {status}")
        else:
            check(status == 400 and not location, f"Redirect HTTP {status}")
    print("Discovery JWKS S256 redirect OK")


if __name__ == "__main__":
    os.umask(0o077)
    HOME.mkdir(exist_ok=True)
    check(HOME.stat().st_mode & 0o077 == 0 and HOME.owner() == getpass.getuser(),
          "Diretorio privado necessario")
    if sys.argv[1:] == ["provision"]:
        provision(getpass.getpass("Bearer administrativo: ") if sys.stdin.isatty()
                  else sys.stdin.readline().strip())
    validate()
