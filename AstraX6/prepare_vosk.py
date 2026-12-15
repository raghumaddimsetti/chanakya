"""Fetch the two pinned offline models for a pilot build."""
import hashlib, pathlib, urllib.request
folder = pathlib.Path(__file__).parent / "app/src/pilot/assets"
folder.mkdir(parents=True, exist_ok=True)
for tag, digest in [
    ("in-0.4", "20663dcac4d5cb783a579c54d98339344a688e4ec6e1b4a4b059fd1235454cc7"),
    ("us-0.15","30f26242c4eb449f948e42cb302dd7a686cb29a3423a8367f99ff41780942498"),
]:
    path = folder / ("chanakaya-" + tag.split("-")[0] + ".zip")
    url = "https://alphacephei.com/vosk/models/vosk-model-small-en-" + tag + ".zip"
    data = path.read_bytes() if path.exists() else urllib.request.urlopen(url,timeout=120).read()
    if hashlib.sha256(data).hexdigest() != digest:
        raise ValueError("Unexpected Vosk model checksum for " + tag)
    if not path.exists():
        path.write_bytes(data)
