"""Customer AI relay. Store counters only, never prompts or replies."""
import base64
import os
import re
from datetime import datetime, timedelta, timezone
from flask import abort
import requests

IST = timezone(timedelta(hours=5, minutes=30))


def payload(data):
    turns = data.get('contents')
    if not isinstance(turns, list) or not 1 <= len(turns) <= 13:
        abort(400)
    clean = []
    size = 0
    image = False
    for i, turn in enumerate(turns):
        role = 'user' if i % 2 == 0 else 'model'
        if not isinstance(turn, dict) or turn.get('role') != role:
            abort(400)
        parts = turn.get('parts')
        if not isinstance(parts, list) or len(parts) not in (1, 2):
            abort(400)
        text = parts[0].get('text') if isinstance(parts[0], dict) else None
        if not isinstance(text, str) or not text.strip():
            abort(400)
        size += len(text)
        safe = [{'text': text}]
        if len(parts) == 2:
            item = parts[1].get('inlineData') if isinstance(parts[1], dict) else None
            if i != len(turns)-1 or not isinstance(item, dict) or item.get('mimeType') != 'image/jpeg':
                abort(400)
            encoded = item.get('data')
            if not isinstance(encoded, str) or len(encoded) > 3000000:
                abort(400)
            try:
                if not base64.b64decode(encoded, validate=True).startswith(b'\xff\xd8\xff'):
                    abort(400)
            except ValueError:
                abort(400)
            safe.append({'inlineData': {'mimeType': 'image/jpeg', 'data': encoded}})
            image = True
        clean.append({'role': role, 'parts': safe})
    if role != 'user':
        abort(400)
    try:
        system = data['systemInstruction']['parts'][0]['text']
    except (KeyError, TypeError, IndexError):
        abort(400)
    if not isinstance(system, str) or size + len(system) > 48000:
        abort(413)
    return dict(contents=clean, systemInstruction={'parts': [{'text': system}]},
                generationConfig={'maxOutputTokens': 1024}), image


def relay(c, uid, data, now, usage_only):
    key = os.getenv('GEMINI_API_KEY', '').strip()
    model = os.getenv('GEMINI_MODEL', '').strip()
    ready = bool(key and re.fullmatch(r'[a-zA-Z0-9._-]+', model))
    if not usage_only:
        if not ready:
            abort(503)
        body, image = payload(data)
        if image:
            model = os.getenv('GEMINI_VISION_MODEL', '').strip() or model
            if not re.fullmatch(r'[a-zA-Z0-9._-]+', model):
                abort(503)
    day = datetime.fromtimestamp(now, IST).date().isoformat()
    c.execute('BEGIN IMMEDIATE')
    plus = bool(c.execute('SELECT 1 FROM plans WHERE uid=? AND expires>?', (uid, now)).fetchone())
    limit, photos = (300, 100) if plus else (20, 3)
    used, images = c.execute('SELECT total,images FROM ai_daily WHERE uid=? AND day=?',
                             (uid, day)).fetchone() or (0, 0)
    if usage_only:
        return dict(ready=ready, plan='Plus' if plus else 'Free', used=used, limit=limit,
                    images=images, photoLimit=photos, day=day)
    if used >= limit or (image and images >= photos):
        return {'error': 'photo_limit' if used < limit else 'daily_limit'}, 429
    cap = int(os.getenv('AI_DAILY_CAP', '1000'))
    total = c.execute('SELECT total FROM ai_budget WHERE day=?', (day,)).fetchone()
    if (total or (0,))[0] >= cap:
        return {'error': 'capacity'}, 503
    c.execute('DELETE FROM ai_daily WHERE day < ?', (day,))
    c.execute('DELETE FROM ai_budget WHERE day < ?', (day,))
    c.execute('INSERT OR REPLACE INTO ai_daily VALUES(?,?,?,?)', (uid, day, used+1, images+int(image)))
    c.execute('INSERT INTO ai_budget VALUES(?,1) ON CONFLICT(day) DO UPDATE SET total=total+1', (day,))
    c.commit()  # Reserve before forwarding, never hold SQLite locks over the network.
    try:
        response = requests.post(
            f'https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent',
            headers={'x-goog-api-key': key}, json=body, timeout=(4, 21), allow_redirects=False)
        if response.status_code != 200:
            abort(503)
        parts = response.json()['candidates'][0]['content']['parts']
        text = ' '.join(p['text'] for p in parts if isinstance(p.get('text'), str)
                        and not p.get('thought')).strip()
        if not text:
            abort(502)
        return {'candidates': [{'content': {'parts': [{'text': text}]}}]}
    except (requests.RequestException, ValueError, KeyError, IndexError, TypeError, AttributeError):
        abort(502)
