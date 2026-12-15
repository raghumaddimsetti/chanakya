"""Astra account service. Run behind HTTPS with a persistent database volume."""
import re
import os, sqlite3, secrets, time, hashlib, hmac, base64
from datetime import datetime, timezone
from urllib.parse import urlencode, quote
from contextlib import closing
from flask import Flask, request, abort, session, redirect, render_template
import requests
from managed import relay
from google.oauth2 import id_token
from google.auth.transport.requests import Request, AuthorizedSession
import google.auth

app = Flask(__name__)
app.config.update(SECRET_KEY=os.environ['COOKIE_SECRET'], SESSION_COOKIE_SECURE=True,
                  SESSION_COOKIE_SAMESITE='Lax', MAX_CONTENT_LENGTH=4*1024*1024)
assert len(app.secret_key) >= 32
def public_origin():
    return (os.getenv("PUBLIC_ORIGIN") or os.getenv("RENDER_EXTERNAL_URL") or "").rstrip("/")

ORIGIN=public_origin()
if not ORIGIN.startswith("https://"):
    raise ValueError("HTTPS required")
CALLBACK=ORIGIN+"/callback"
PACKAGE="ai.chanakya.astra.business"
PRODUCT="astra_plus"
def db():
    return sqlite3.connect(os.getenv('ASTRA_DB','accounts.db'), timeout=10)
with closing(db()) as c:
    c.executescript("""
    CREATE TABLE IF NOT EXISTS flags(uid TEXT, created INTEGER, detail TEXT);
    CREATE TABLE IF NOT EXISTS ai_daily(uid TEXT,day TEXT,total INTEGER,images INTEGER,PRIMARY KEY(uid,day));
    CREATE TABLE IF NOT EXISTS ai_budget(day TEXT PRIMARY KEY,total INTEGER);
    CREATE TABLE IF NOT EXISTS invites(uid TEXT PRIMARY KEY,code TEXT UNIQUE);
    CREATE TABLE IF NOT EXISTS referrals(uid TEXT PRIMARY KEY,inviter TEXT);
    CREATE TABLE IF NOT EXISTS settlements(month TEXT PRIMARY KEY,net_paise INTEGER);
    CREATE TABLE IF NOT EXISTS users(uid TEXT PRIMARY KEY, joined INTEGER);
    CREATE TABLE IF NOT EXISTS auth(digest TEXT PRIMARY KEY, uid TEXT, kind TEXT, expires INTEGER);
    CREATE TABLE IF NOT EXISTS backup(uid TEXT,slot TEXT, payload TEXT, updated INTEGER,PRIMARY KEY(uid,slot));
    CREATE TABLE IF NOT EXISTS metrics(uid TEXT, day TEXT, event TEXT, PRIMARY KEY(uid,day,event));
    CREATE TABLE IF NOT EXISTS plans(uid TEXT PRIMARY KEY, purchase TEXT UNIQUE, expires INTEGER);
    """)
def now():
    return int(time.time())
def digest(s):
    return hashlib.sha256(s.encode()).hexdigest()
@app.after_request
def secure(r):
    r.headers.update({'Cache-Control':'no-store','Referrer-Policy':'no-referrer',
                      'Content-Security-Policy':"default-src 'none'; style-src 'unsafe-inline'; frame-ancestors 'none'",
                      'X-Content-Type-Options':'nosniff'})
    return r
def erase_account(c,uid):
    c.execute("delete from referrals where inviter=?",(uid,))
    for table in ('flags','ai_daily','invites','referrals','auth','backup','metrics','plans','users'):
        c.execute("delete from "+table+" where uid=?",(uid,))

@app.get('/healthz')
def health():
    try:
        with closing(db()) as c:
            c.execute("SELECT 1 FROM users LIMIT 1").fetchone()
    except sqlite3.Error:
        return {"ok":False},503
    return {"ok":True}

@app.get('/privacy')
def privacy():
    contact=os.getenv('SUPPORT_EMAIL','').strip()
    if not contact or '@' not in contact:
        return 'Privacy contact must be configured before release.',503
    return render_template('privacy.html',contact=contact)

@app.route('/delete-account', methods=['GET','POST'])
def delete_account():
    if request.method=='GET':
        return render_template('delete.html')
    token=session.get("erase_token","")
    if not token or not hmac.compare_digest(token.encode(),request.form.get('confirm','').encode()) or now()>session.get('erase_until',0):
        abort(403)
    uid=session['erase_uid']
    session.clear()
    with closing(db()) as c,c:
        erase_account(c,uid)
    return render_template('delete.html',done=True)

@app.get('/login')
def login():
    session.clear()
    session["deleting"]=request.args.get("purpose")=="delete"
    challenge = request.args.get("challenge", "")
    if challenge:
        if not re.fullmatch("[a-f0-9]{64}", challenge):
            abort(400)
        session['challenge'] = challenge
    session.update(state=secrets.token_urlsafe(),nonce=secrets.token_urlsafe(),time=now())
    return redirect('https://accounts.google.com/o/oauth2/v2/auth?'+urlencode(dict(
        client_id=os.environ['GOOGLE_CLIENT_ID'],redirect_uri=CALLBACK,response_type='code',
        scope='openid',nonce=session['nonce'],state=session['state'],prompt='select_account')))
@app.get('/callback')
def callback():
    if not session.get('state') or request.args.get('state')!=session['state'] or now()-session['time']>600:
        abort(403)
    deleting=session.get("deleting",False)
    nonce=session['nonce']
    challenge=session.get('challenge','')
    session.clear()
    client=os.environ['GOOGLE_CLIENT_ID']
    try:
        r=requests.post('https://oauth2.googleapis.com/token',data=dict(code=request.args['code'],
            client_id=client,client_secret=os.environ['GOOGLE_CLIENT_SECRET'],redirect_uri=CALLBACK,
            grant_type='authorization_code'),timeout=10)
        r.raise_for_status()
        claims=id_token.verify_oauth2_token(r.json()['id_token'], Request(), client)
        if claims['nonce']!=nonce:
            abort(403)
        uid=digest("astra-user-v1:"+claims['sub'])
    except (ValueError,KeyError,requests.RequestException):
        abort(401)
    if deleting:
        token=secrets.token_urlsafe(32)
        session.update(erase_uid=uid,erase_token=token,erase_until=now()+180)
        return render_template('delete.html',confirm=token)
    code=secrets.token_hex(10)
    with closing(db()) as c,c:
        c.execute("delete from auth where expires<=?",(now(),))
        c.execute("insert or ignore into users values(?,?)",(uid,now()))
        c.execute("insert into auth values(?,?,?,?)",(digest(code+challenge),uid,"pair",now()+180))
    link = ('<p><a href="chanakyaastra://signin?code='+code+'">Return to Chanakya</a></p>'
            if challenge else '')
    return ("<meta name=viewport content='width=device-width'><title>Chanakya</title>"
            "<body style='background:#080f23;color:white;font:18px system-ui;padding:8%'>"
            "<style>a{display:inline-block;color:#102047;background:#89defa;padding:16px;border-radius:18px}</style>"
            "<h2>Google sign-in complete</h2>"+link+
            "Or enter this code in your own app within three minutes.<h2>"+code+"</h2>Do not share it with anyone.")
def verify_play(token,uid):
    creds,_=google.auth.default(scopes=['https://www.googleapis.com/auth/androidpublisher'])
    base='https://androidpublisher.googleapis.com/androidpublisher/v3/applications/'+PACKAGE+'/purchases/'
    tok=quote(token,safe='')
    with AuthorizedSession(creds) as http:
        r=http.get(base+"subscriptionsv2/tokens/"+tok,timeout=10)
        if r.status_code!=200:
            abort(400)
        data=r.json()
        if data.get("externalAccountIdentifiers",{}).get("obfuscatedExternalAccountId")!=uid:
            abort(403)
        if data.get('subscriptionState') not in ('SUBSCRIPTION_STATE_ACTIVE','SUBSCRIPTION_STATE_IN_GRACE_PERIOD','SUBSCRIPTION_STATE_CANCELED'):
            return 0
        expiry=max((int(datetime.fromisoformat(item["expiryTime"].replace("Z","+00:00")).timestamp())
                    for item in data["lineItems"] if item["productId"]==PRODUCT),default=0)
        if expiry<=now():
            return 0
        if data.get('acknowledgementState')=='ACKNOWLEDGEMENT_STATE_PENDING':
            ack=http.post(base+'subscriptions/'+PRODUCT+'/tokens/'+tok+':acknowledge',json={},timeout=10)
            if not ack.ok:
                abort(503)
        return expiry
@app.post('/api/<op>')
def api(op):
    data=request.get_json()
    if not isinstance(data,dict):
        abort(400)
    with closing(db()) as c,c:
        if op=='pair':
            code=str(data.get('code',''))
            if not re.fullmatch("[a-f0-9]{20}", code):
                abort(401)
            verifier=data.get('verifier','')
            if not isinstance(verifier,str) or len(verifier)>128:
                abort(400)
            bound=code+(digest(verifier) if verifier else '')
            user=c.execute("delete from auth where digest=? and kind='pair' and expires>? returning uid",(digest(bound),now())).fetchone()
            if not user:
                abort(401)
            token=secrets.token_urlsafe(32)
            c.execute("insert into auth values(?,?,?,?)",(digest(token),user[0],"app",now()+7*86400))
            return dict(token=token,uid=user[0])
        header=request.headers.get("Authorization","")
        if not header.startswith("Bearer "):
            abort(401)
        key=digest(header[7:])
        row=c.execute("select uid from auth where digest=? and kind='app' and expires>?",(key,now())).fetchone()
        if not row:
            abort(401)
        uid=row[0]
        if op in ('ask','usage'):
            return relay(c,uid,data,now(),op=='usage')
        slot=data.get("slot","main")
        if slot not in ("main","extra"):
            abort(400)
        if op=='invite':
            c.execute("insert or ignore into invites values(?,?)",(uid,secrets.token_hex(6)))
            return dict(code=c.execute("select code from invites where uid=?",(uid,)).fetchone()[0],
                        count=c.execute("select count(*) from referrals where inviter=?",(uid,)).fetchone()[0])
        if op=='redeem':
            owner=c.execute("select uid from invites where code=?",(str(data.get("code","")),)).fetchone()
            if not owner or owner[0]==uid:
                abort(400)
            if not c.execute("insert or ignore into referrals values(?,?)",(uid,owner[0])).rowcount:
                abort(409)
            return dict(ok=True)
        if op=='logout':
            c.execute("delete from auth where digest=?",(key,))
        elif op=='delete':
            erase_account(c,uid)
        elif op=='report':
            detail=data.get('detail')
            if not isinstance(detail,str) or not 1<=len(detail.strip())<=1500 or len(detail)>1500:
                abort(400)
            c.execute('delete from flags where created<?',(now()-30*86400,))
            if c.execute('select count(*) from flags where uid=? and created>?',(uid,now()-86400)).fetchone()[0]>=20:
                abort(429)
            c.execute('insert into flags values(?,?,?)',(uid,now(),detail.strip()))
        elif op=='backup':
            if slot=="extra" and not c.execute("select 1 from plans where uid=? and expires>?",(uid,now())).fetchone():
                abort(403)
            payload=data.get('payload')
            try:
                valid=isinstance(payload,str) and len(base64.b64decode(payload,validate=True))>=48
            except ValueError:
                valid=False
            if not valid:
                abort(400)
            c.execute("insert or replace into backup values(?,?,?,?)",(uid,slot,payload,now()))
        elif op=='restore':
            row=c.execute("select payload from backup where uid=? and slot=?",(uid,slot)).fetchone()
            if not row:
                abort(404)
            return dict(payload=row[0])
        elif op=='erase':
            c.execute("delete from backup where uid=?",(uid,))
        elif op=='event':
            event=data.get('event')
            if event not in ['home','chat','create','life','profile']:
                abort(400)
            day=datetime.now(timezone.utc).date().isoformat()
            c.execute("delete from metrics where day<date('now','-29 days')")
            c.execute("insert or ignore into metrics values(?,?,?)",(uid,day,event))
        elif op=='optout':
            c.execute("delete from metrics where uid=?",(uid,))
        elif op=='verify':
            token=data.get('purchase')
            if not isinstance(token,str) or not 8<len(token)<4096:
                abort(400)
            expiry=verify_play(token,uid)
            if expiry:
                c.execute("insert into plans values(?,?,?) on conflict(uid) do update set purchase=excluded.purchase,expires=excluded.expires",(uid,digest(token),expiry))
            else:
                c.execute("delete from plans where uid=? and purchase=?",(uid,digest(token)))
            return dict(active=expiry>now(),expires=expiry)
        else:
            abort(404)
        return dict(ok=True)
@app.get('/admin')
def dashboard():
    a=request.authorization
    secret=os.environ.get("ADMIN_PASSWORD","")
    if not a or a.type!='basic' or a.username!='founder' or len(secret)<24 or not hmac.compare_digest((a.password or '').encode(),secret.encode()):
        return "Founder access required",401,{"WWW-Authenticate":'Basic realm="Astra"'}
    with closing(db()) as c:
        def count(sql):
            return c.execute(sql).fetchone()[0]
        values=[count(q) for q in ["select count(*) from users","select count(distinct uid) from metrics where day=date('now')","select count(*) from plans where expires>unixepoch()","select count(*) from backup"]]
        totals=c.execute("select event,count(distinct uid) from metrics where day>=date('now','-6 days') group by event order by 2 desc").fetchall()
        revenue=c.execute("select month,net_paise from settlements order by month desc limit 12").fetchall()
        reports=c.execute('select detail from flags where created>=? order by created desc limit 100',(now()-30*86400,)).fetchall()
        accepted=count("select count(*) from referrals")
    return render_template("dashboard.html",reports=reports,revenue=revenue,accepted=accepted,values=values,totals=totals,peak=max([1]+[r[1] for r in totals]))
