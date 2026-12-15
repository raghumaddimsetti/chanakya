from types import SimpleNamespace
import unittest
from unittest.mock import patch
import preflight

class ReleaseChecks(unittest.TestCase):
    def test_require_origin(self):
        for origin in ['http://example.invalid','https://example.invalid/login','https://example.invalid?x=1']:
            with self.assertRaises(ValueError):
                preflight.check(origin)

    @patch('preflight.requests.get')
    def test_missing_contact(self, get):
        get.return_value=SimpleNamespace(status_code=503,text='')
        with self.assertRaises(RuntimeError):
            preflight.check('https://example.invalid')

    @patch('preflight.requests.get')
    def test_public_pages(self,get):
        self.enterContext(patch('builtins.print'))
        get.side_effect=[
            SimpleNamespace(status_code=200,text='Chanakya /delete-account'),
            SimpleNamespace(status_code=200,text='Chanakya /login?purpose=delete'),
            SimpleNamespace(status_code=302,headers={'Location':'https://accounts.google.com/o/oauth2/v2/auth?client_id=sample&redirect_uri=https://example.invalid/callback'})]
        preflight.check('https://example.invalid')
        self.assertEqual(get.call_count,3)
