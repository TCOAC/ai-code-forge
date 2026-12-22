"""Exercise the dedicated integration backend with model_fixture.py, never the normal model endpoints."""

import io
import secrets
import time
import zipfile
import requests

base = "http://127.0.0.1:8125/api"
s = requests.Session()
s.trust_env = False


def api(path, data=None):
    r = (
        s.get(base + path, timeout=30)
        if data is None
        else s.post(base + path, json=data, timeout=180)
    )
    r.raise_for_status()
    result = r.json()
    assert result["code"] == 0, (path, result.get("message"))
    return result["data"]


def generate(app, message):
    r = s.get(
        base + "/app/chat/gen/code",
        params={"appId": app, "message": message},
        timeout=200,
    )
    r.raise_for_status()
    assert "event:done" in r.text.replace("event: ", "event:"), r.text[-320:]
    print("SSE done", app, len(r.content), flush=True)


def check_metrics(app, user_id, minimum):
    response = s.get(base + "/actuator/prometheus", timeout=10)
    response.raise_for_status()
    lines = [
        line for line in response.text.splitlines()
        if line.startswith("ai_model_requests_total{")
        and f'app_id="{app}"' in line and f'user_id="{user_id}"' in line
    ]
    for status in ("started", "success"):
        count = sum(float(line.split()[1]) for line in lines if f'status="{status}"' in line)
        assert count >= minimum, ("missing model metrics", app, status, count, minimum)
    print("Model metrics OK", app, flush=True)


def exercise(mode, user_id):
    prompt = "Build " + mode + " demo"
    app = str(api("/app/add", {"initPrompt": prompt}))
    details = "/app/get/vo?id=" + app
    assert api(details)["codeGenType"] == mode.lower()
    generate(app, prompt)
    marker = b"forge-vue" if mode == "VUE_PROJECT" else b"forge-page"
    if mode == "HTML":
        generate(app, "HTML revision")
        marker = b"forge-updated"
    # Vue sends a second model request after the tool calls, on another thread.
    check_metrics(app, user_id, 1 if mode == "MULTI_FILE" else 2)
    history = api("/chatHistory/app/" + app)
    assert len(history["records"]) >= (4 if mode == "HTML" else 2)
    preview = (
        base
        + "/static/"
        + mode.lower()
        + "_"
        + app
        + ("/dist/index.html" if mode == "VUE_PROJECT" else "/")
    )
    assert marker in s.get(preview, timeout=10).content, preview
    archive = s.get(base + "/app/download/" + app, timeout=20)
    with zipfile.ZipFile(io.BytesIO(archive.content)) as z:
        names = {n.split("/")[-1] for n in z.namelist()}
        assert "index.html" in names
        if mode == "MULTI_FILE":
            assert {"style.css", "script.js"} <= names
    print(mode, "history, preview and download OK", flush=True)
    url = api("/app/deploy", {"appId": app})
    assert url.startswith("http://127.0.0.1:8181/")
    assert marker in s.get(url, timeout=10).content
    print(mode, "published", url, flush=True)
    for _ in range(55):
        cover = api(details).get("cover")
        if cover:
            assert cover.startswith("/api/static/covers/")
            assert s.get(
                "http://127.0.0.1:8125" + cover, timeout=10
            ).content.startswith(b"\x89PNG")
            print(mode, "cover OK", flush=True)
            return
        time.sleep(1)
    raise AssertionError("No cover")


if __name__ == "__main__":
    import sys

    account = dict(
        userAccount="test" + secrets.token_hex(5), userPassword=secrets.token_hex(12)
    )
    api("/user/register", dict(**account, checkPassword=account["userPassword"]))
    user = api("/user/login", account)
    for mode in sys.argv[1:] or ["HTML", "MULTI_FILE", "VUE_PROJECT"]:
        exercise(mode, user["id"])
