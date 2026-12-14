# Optional single-user relay

Run the WSGI application behind a trusted HTTPS reverse proxy. Example for a host with Python 3.11+ and Gunicorn installed, from this directory:

```sh
python -B -m unittest
gunicorn --bind 127.0.0.1:8000 --workers 1 --threads 4 --timeout 40 app:application
```

Expose the three POST routes via HTTPS. An optional authenticated GET /health returns process status without contacting AI providers. Apply request limits at the proxy, strip untrusted headers, provide Content-Length, limit the body to 6 MiB, and disable logging of headers and bodies. The built-in limit is 20 authenticated requests per minute per process. This is an individual prototype with one shared bearer token. It has no multi-user identity service.

Configure these environment variables privately on the server. Never put values in the repository.

| Variable | Purpose |
| --- | --- |
| ASTRA_TOKEN | Random server token of 32 or more characters. Enter in Android Settings → Use private HTTPS server. |
| GEMINI_KEY, GEMINI_MODEL | Gemini provider credentials and enabled model ID for /ask |
| HOME_ORIGIN, HOME_TOKEN, HOME_LIGHT | Optional HTTPS Home Assistant origin without a path, access token, and one light entity such as light.study for /light |
| TTS_KEY, VOICE_EN, VOICE_TE, VOICE_HI | Optional Google Cloud Text-to-Speech key and supported voice names matching en-IN, te-IN and hi-IN for /speech |

Only use a server you trust with the selected images, prompts and shared memories. The server token also permits changing the configured light. Keep the light integration disabled by leaving its settings unset if unnecessary. This code has not been deployed or tested with live providers.
