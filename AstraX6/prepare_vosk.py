"""Prepare the offline pilot asset before building from GitHub."""
import hashlib, pathlib, urllib.request
path = pathlib.Path(__file__).parent / "app/src/pilot/assets/chanakaya-in.zip"
path.parent.mkdir(parents=True, exist_ok=True)
url = "https://alphacephei.com/vosk/models/vosk-model-small-en-in-0.4.zip"
data = path.read_bytes() if path.exists() else urllib.request.urlopen(url,timeout=120).read()
if hashlib.sha256(data).hexdigest() != "20663dcac4d5cb783a579c54d98339344a688e4ec6e1b4a4b059fd1235454cc7":
    raise ValueError("Unexpected Vosk model checksum")
path.write_bytes(data)
