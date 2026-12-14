import io
import os
import unittest
from unittest.mock import patch
import app


class Relay(unittest.TestCase):
    @patch.dict(os.environ, {"HOME_ORIGIN": "https://house.example",
                             "HOME_TOKEN": "sample", "HOME_LIGHT": "light.study",
                             "GEMINI_KEY": "sample", "GEMINI_MODEL": "demo",
                             "ASTRA_TOKEN": "a" * 32})
    @patch("app.post", return_value={})
    def test_routes(self, post):
        def call(path, payload, auth=True):
            status = []
            app.application({"PATH_INFO": path, "REQUEST_METHOD": "POST",
                "HTTP_AUTHORIZATION": ("Bearer " + "a"*32) if auth else "",
                "CONTENT_LENGTH": str(len(payload)), "wsgi.input": io.BytesIO(payload)},
                lambda s, h: status.append(s))
            return status[0].split()[0]
        self.assertEqual(call("/ask", b"{}", False), "401")
        self.assertEqual(call("/light", b'{"on":"false"}'), "502")
        self.assertEqual(call("/other", b"{}"), "404")
        post.assert_not_called()
        self.assertEqual(call("/light", b'{"on":true}'), "200")
        self.assertEqual(post.call_args.args[2], {"entity_id": "light.study"})
        self.assertEqual(call("/ask", b'{"contents":[],"systemInstruction":{}}'), "200")
        self.assertIn("demo:generateContent", post.call_args.args[0])

    @patch.dict(os.environ, {"TTS_KEY": "sample", "VOICE_TE": "te-IN-demo"})
    @patch("app.post", return_value={"audioContent": "sample"})
    def test_speech(self, post):
        app.route("/speech", {"language": "te-IN", "text": "నమస్కారం"})
        self.assertEqual(post.call_args.args[2]["voice"]["name"], "te-IN-demo")

class RelayRecovery(unittest.TestCase):
    @patch.dict(os.environ, {"ASTRA_TOKEN": "x" * 48})
    def test_health_and_bad_inputs(self):
        def request(**changes):
            env = dict(PATH_INFO="/health", REQUEST_METHOD="GET",
                       HTTP_AUTHORIZATION="Bearer " + "x"*48)
            env.update(changes)
            status = []
            app.application(env, lambda code, headers: status.append(code))
            return status[0][:3]
        self.assertEqual(request(), "200")
        self.assertEqual(request(HTTP_AUTHORIZATION=""), "401")
        self.assertEqual(request(PATH_INFO="/ask", REQUEST_METHOD="POST",
                                  CONTENT_TYPE="text/plain"), "415")
        self.assertEqual(request(PATH_INFO="/light", REQUEST_METHOD="POST",
                                  CONTENT_LENGTH="50000"), "413")
        self.assertEqual(request(PATH_INFO="/ask", REQUEST_METHOD="POST",
                                  CONTENT_LENGTH="9", **{"wsgi.input": io.BytesIO(b"{}")}), "400")
