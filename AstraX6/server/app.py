"""Single-user WSGI relay. Serve behind HTTPS only."""
import hmac
import json
import os
import re
import time
from collections import deque
from threading import Lock
from urllib.request import Request, build_opener, HTTPRedirectHandler
from urllib.parse import urlsplit

MAX = 6 * 1024 * 1024
recent = deque()
lock = Lock()


class NoRedirect(HTTPRedirectHandler):
    def redirect_request(self, *args):
        return None


def post(url, headers, data):
    request = Request(url, data=json.dumps(data).encode(),
                      headers={"Content-Type": "application/json", **headers})
    with build_opener(NoRedirect()).open(request, timeout=20) as response:
        payload = response.read(MAX + 1)
        if len(payload) > MAX:
            raise ValueError()
        return json.loads(payload)


def route(path, body):
    if path == "/speech":
        language = body["language"]
        text = body["text"]
        if language not in ("en-IN", "te-IN", "hi-IN") or not isinstance(text, str) or not 0 < len(text) <= 1200:
            raise ValueError()
        voice = os.environ["VOICE_" + language[:2].upper()]
        return post("https://texttospeech.googleapis.com/v1/text:synthesize",
                    {"x-goog-api-key": os.environ["TTS_KEY"]},
                    {"input": {"text": text}, "voice": {"languageCode": language, "name": voice},
                     "audioConfig": {"audioEncoding": "MP3"}})
    if path == "/light":
        origin = os.environ["HOME_ORIGIN"].rstrip("/")
        parsed = urlsplit(origin)
        entity = os.environ["HOME_LIGHT"]
        if (parsed.scheme != "https" or not parsed.hostname or parsed.username
                or parsed.query or parsed.fragment or parsed.path
                or not re.fullmatch(r"light\.[a-z0-9_]+", entity)
                or type(body.get("on")) is not bool):
            raise ValueError()
        command = "turn_on" if body["on"] else "turn_off"
        post(origin + "/api/services/light/" + command,
             {"Authorization": "Bearer " + os.environ["HOME_TOKEN"]},
             {"entity_id": entity})
        return {"accepted": True}
    model = os.environ["GEMINI_MODEL"]
    if not re.fullmatch(r"[A-Za-z0-9._-]+", model):
        raise ValueError()
    return post("https://generativelanguage.googleapis.com/v1beta/models/" +
                model + ":generateContent", {"x-goog-api-key": os.environ["GEMINI_KEY"]},
                {"contents": body["contents"], "systemInstruction": body["systemInstruction"],
                 "generationConfig": {"maxOutputTokens": 1024}})


def application(env, start_response):
    def reply(status, data=None):
        start_response(status, [("Content-Type", "application/json"),
                                ("Cache-Control", "no-store"),
                                ("X-Content-Type-Options", "nosniff")])
        return [json.dumps(data or {}).encode()]

    token = os.environ.get("ASTRA_TOKEN", "")
    if (len(token) < 32 or not hmac.compare_digest(
            env.get("HTTP_AUTHORIZATION", "").encode(), ("Bearer " + token).encode())):
        return reply("401 Unauthorized")
    path = env["PATH_INFO"]
    if path == "/health" and env["REQUEST_METHOD"] == "GET":
        return reply("200 OK", {"status": "running"})
    if env.get("CONTENT_TYPE", "application/json").split(";")[0].strip().lower() != "application/json":
        return reply("415 Unsupported Media Type")
    if env["REQUEST_METHOD"] != "POST" or path not in ("/ask", "/light", "/speech"):
        return reply("404 Not Found")
    with lock:
        now = time.monotonic()
        while recent and recent[0] < now - 60:
            recent.popleft()
        if len(recent) >= 20:
            return reply("429 Too Many Requests")
        recent.append(now)
    try:
        size = int(env.get("CONTENT_LENGTH") or 0)
        if not 0 < size <= (MAX if path=="/ask" else 32768):
            return reply("413 Payload Too Large")
        raw = env["wsgi.input"].read(size)
        if len(raw) != size:
            return reply("400 Bad Request")
        data = json.loads(raw)
        if not isinstance(data, dict):
            raise ValueError()
    except (ValueError, RecursionError):
        return reply("400 Bad Request")
    if path == "/ask" and (
            not isinstance(data.get("contents"), list)
            or len(data["contents"]) > 32
            or not isinstance(data.get("systemInstruction"), dict)):
        return reply("400 Bad Request")
    try:
        result = route(path, data)
    except Exception:
        return reply("502 Bad Gateway")
    return reply("200 OK", result)
