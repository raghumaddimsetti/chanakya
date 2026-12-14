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
    def test_logout(self):
        self.api('logout')
        self.assertEqual(self.api('event',event='home').status_code,401)
