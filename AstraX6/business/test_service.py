import os, secrets, tempfile, base64, unittest, re
from unittest.mock import patch
from urllib.parse import urlsplit,parse_qs
folder=tempfile.TemporaryDirectory()
os.environ.update(COOKIE_SECRET=secrets.token_hex(32),ADMIN_PASSWORD=secrets.token_hex(24),
                  GOOGLE_CLIENT_ID="example",GOOGLE_CLIENT_SECRET="example",
                  PUBLIC_ORIGIN="https://localhost", ASTRA_DB=folder.name+"/test.db")
import service as s
class Business(unittest.TestCase):
    def setUp(self):
        self.client=s.app.test_client()
        self.headers=self.login(secrets.token_hex())
    def login(self,sub):
        url=self.client.get('/login').location
        q=parse_qs(urlsplit(url).query)
        with patch('service.requests.post') as post,patch('service.id_token.verify_oauth2_token') as verify:
            post.return_value.json.return_value={'id_token':'test'}
            verify.return_value={'nonce':q['nonce'][0],'sub':sub}
            page=self.client.get('/callback',query_string={'code':'test','state':q['state'][0]})
        code=re.search(r'[a-f0-9]{20}',page.text).group()
        r=self.client.post('/api/pair',json={'code':code})
        self.assertEqual(self.client.post('/api/pair',json={'code':code}).status_code,401)
        return {'Authorization':'Bearer '+r.json['token']}
    def api(self,path,**payload):
        return self.client.post('/api/'+path,headers=self.headers,json=payload)
    def test_return_to_app(self):
        proof=secrets.token_urlsafe(32)
        url=self.client.get('/login',query_string={'challenge':s.digest(proof)}).location
        q=parse_qs(urlsplit(url).query)
        with patch('service.requests.post') as post,patch('service.id_token.verify_oauth2_token') as verify:
            post.return_value.json.return_value={'id_token':'test'}
            verify.return_value={'nonce':q['nonce'][0],'sub':'app-user'}
            page=self.client.get('/callback',query_string={'code':'test','state':q['state'][0]})
        code=re.search(r'chanakyaastra://signin[?]code=([a-f0-9]{20})',page.text).group(1)
        self.assertEqual(self.api('pair',code=code).status_code,401)
        self.assertEqual(self.api('pair',code=code,verifier=proof).status_code,200)
        self.assertEqual(self.api('pair',code=code,verifier=proof).status_code,401)

    def test_web_delete(self):
        self.assertEqual(self.client.get('/delete-account').status_code,200)
        self.assertEqual(self.client.post('/delete-account').status_code,403)
        self.headers=self.login("web-delete")
        self.api("report",detail="example")
        url=self.client.get('/login?purpose=delete').location
        q=parse_qs(urlsplit(url).query)
        with patch('service.requests.post') as post,patch('service.id_token.verify_oauth2_token') as verify:
            post.return_value.json.return_value={'id_token':'test'}
            verify.return_value={'nonce':q['nonce'][0],'sub':'web-delete'}
            page=self.client.get('/callback',query_string={'code':'test','state':q['state'][0]})
        token=re.search('name="confirm" value="([^"]+)"',page.text).group(1)
        self.assertEqual(self.api('usage').status_code,200)
        self.assertEqual(self.client.post('/delete-account',data={'confirm':token}).status_code,200)
        self.assertEqual(self.api('usage').status_code,401)
        self.assertEqual(self.client.post('/delete-account',data={'confirm':token}).status_code,403)

    def test_reports(self):
        self.assertEqual(self.api('report',detail=' ').status_code,400)
        self.assertEqual(self.api('report',detail='a'*1501).status_code,400)
        self.assertEqual(self.api('report',detail='AI feedback test').status_code,200)
        auth=('founder',os.environ['ADMIN_PASSWORD'])
        self.assertIn('AI feedback test', self.client.get('/admin',auth=auth).text)
        self.api('delete')
        self.assertNotIn('AI feedback test', self.client.get('/admin',auth=auth).text)

    def test_privacy(self):
        with patch.dict(os.environ, SUPPORT_EMAIL=''):
            self.assertEqual(self.client.get('/privacy').status_code,503)
        with patch.dict(os.environ, SUPPORT_EMAIL='owner@example.invalid'):
            self.assertIn('/delete-account',self.client.get('/privacy').text)

    def test_host_origin(self):
        with patch.dict(os.environ, PUBLIC_ORIGIN='', RENDER_EXTERNAL_URL='https://pilot.onrender.com/'):
            self.assertEqual(s.public_origin(),'https://pilot.onrender.com')
            os.environ['PUBLIC_ORIGIN']='https://custom.example/'
            self.assertEqual(s.public_origin(),'https://custom.example')

    def test_health(self):
        self.assertEqual(self.client.get('/healthz').json,{'ok':True})
        with patch('service.db',side_effect=s.sqlite3.Error('private')):
            result=self.client.get('/healthz')
            self.assertEqual(result.status_code,503)
            self.assertEqual(result.json,{'ok':False})

    def test_backup(self):
        data=base64.b64encode(os.urandom(96)).decode()
        self.assertEqual(self.api("backup",payload=data).status_code,200)
        self.assertEqual(self.api("restore").json["payload"],data)
        other=self.login(secrets.token_hex())
        self.assertEqual(self.client.post('/api/restore',headers=other,json={}).status_code,404)
        self.api('erase')
        self.assertEqual(self.api('restore').status_code,404)
    def test_plus(self):
        data=base64.b64encode(os.urandom(96)).decode()
        self.assertEqual(self.api("backup",slot="extra",payload=data).status_code,403)
        with patch('service.verify_play',return_value=s.now()+300):
            self.assertTrue(self.api('verify',purchase=secrets.token_hex()).json['active'])
        self.assertEqual(self.api("backup",slot="extra",payload=data).status_code,200)
    def test_metrics(self):
        self.assertEqual(self.api('event',event='other').status_code,400)
        self.api('event',event='chat')
        self.api('event',event='chat')
        self.assertEqual(self.client.get('/admin').status_code,401)
        auth=('founder',os.environ['ADMIN_PASSWORD'])
        result=self.client.get('/admin',auth=auth)
        self.assertIn('Chat<b>1</b>',result.text)
        self.api('optout')
        self.assertNotIn('Chat<b>',self.client.get('/admin',auth=auth).text)
    def test_delete(self):
        self.api("delete")
        self.assertEqual(self.api("restore").status_code,401)
    def test_invites(self):
        code=self.api("invite").json["code"]
        self.assertEqual(self.api("redeem",code=code).status_code,400)
        inviter=self.headers
        self.headers=self.login(secrets.token_hex())
        self.assertEqual(self.api("redeem",code=code).status_code,200)
        self.assertEqual(self.api("redeem",code=code).status_code,409)
        self.assertEqual(self.client.post("/api/invite",json={},headers=inviter).json["count"],1)
        self.api("delete")
        self.assertEqual(self.client.post("/api/invite",json={},headers=inviter).json["count"],0)
    def test_logout(self):
        self.api('logout')
        self.assertEqual(self.api('event',event='home').status_code,401)

    def ask_ai(self, photo=False):
        parts=[{'text':'hello'}]
        if photo:
            parts.append({'inlineData':{'mimeType':'image/jpeg','data':'/9j/AA=='}})
        return self.api('ask',contents=[{'role':'user','parts':parts}],
                        systemInstruction={'parts':[{'text':'Be concise'}]},
                        generationConfig={'maxOutputTokens':99999}, model='ignored')

    @patch.dict(os.environ, GEMINI_API_KEY='test-only', GEMINI_MODEL='test-model')
    @patch('managed.requests.post')
    def test_ai(self, post):
        post.return_value.status_code=200
        post.return_value.json.return_value={'candidates':[{'content':{'parts':[
            {'thought':True,'text':'internal'},{'text':'ok'}]}}]}
        self.assertEqual(self.client.post('/api/ask',json={}).status_code,401)
        self.assertEqual(self.api('ask').status_code,400)
        post.assert_not_called()
        for i in range(20):
            result=self.ask_ai(i<3)
            self.assertEqual(result.status_code,200)
            self.assertEqual(result.json['candidates'][0]['content']['parts'],[{'text':'ok'}])
            if i==2:
                self.assertEqual(self.ask_ai(True).status_code,429)
        self.assertEqual(self.ask_ai().status_code,429)
        self.assertEqual(post.call_count,20)
        self.assertEqual(post.call_args.kwargs['json']['generationConfig']['maxOutputTokens'],1024)
        self.assertIn('/test-model:',post.call_args.args[0])
        self.assertEqual(self.api('usage').json['used'],20)
        with patch('service.verify_play',return_value=s.now()+1000):
            self.api('verify',purchase='test-purchase-long')
        self.assertEqual(self.api('usage').json['limit'],300)
        self.assertEqual(self.ask_ai().status_code,200)
        with patch('service.now',return_value=s.now()+86400):
            self.assertEqual(self.api('usage').json['used'],0)
        self.api('logout')
        self.assertEqual(self.ask_ai().status_code,401)

    @patch.dict(os.environ, GEMINI_API_KEY='', GEMINI_MODEL='test-model')
    @patch('managed.requests.post')
    def test_ai_outage(self, post):
        self.assertFalse(self.api('usage').json['ready'])
        self.assertEqual(self.ask_ai().status_code,503)
        with patch.dict(os.environ, GEMINI_API_KEY='test-only',AI_DAILY_CAP='0'):
            self.assertEqual(self.ask_ai().status_code,503)
        post.assert_not_called()
        with patch.dict(os.environ,GEMINI_API_KEY='test-only'):
            post.return_value.status_code=500
            self.assertEqual(self.ask_ai().status_code,503)
            self.assertEqual(self.api('usage').json['used'],1)

class PlayVerification(unittest.TestCase):
    @patch('service.google.auth.default',return_value=(object(),None))
    @patch('service.AuthorizedSession')
    def test_purchase_binding_and_ack(self,client,credentials):
        session=client.return_value.__enter__.return_value
        response=session.get.return_value
        response.status_code=200
        payload=dict(subscriptionState="SUBSCRIPTION_STATE_ACTIVE",
                     externalAccountIdentifiers={"obfuscatedExternalAccountId":"correct"},
                     acknowledgementState="ACKNOWLEDGEMENT_STATE_PENDING",
                     lineItems=[dict(productId="astra_plus",expiryTime="2099-01-01T00:00:00Z")])
        response.json.return_value=payload
        from werkzeug.exceptions import Forbidden
        with self.assertRaises(Forbidden):
            s.verify_play("example","different")
        session.post.assert_not_called()
        self.assertGreater(s.verify_play("example","correct"),s.now())
        session.post.assert_called_once()
        payload["subscriptionState"]="SUBSCRIPTION_STATE_EXPIRED"
        self.assertEqual(s.verify_play("example","correct"),0)
        payload["subscriptionState"]="SUBSCRIPTION_STATE_ACTIVE"
        payload["lineItems"][0]["productId"]="unknown"
        self.assertEqual(s.verify_play("example","correct"),0)

