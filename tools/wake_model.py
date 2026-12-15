"""Package Alpha Cephei's Apache-2.0 Indian English model for offline use."""
import pathlib, sys, shutil, subprocess, zipfile, hashlib, os
name = "vosk-model-small-en-in-0.4"
out = pathlib.Path(sys.argv[1])
out.mkdir(parents=True, exist_ok=True)
archive = out.parent / (name + ".zip")
if not archive.is_file():
    tmp = archive.with_suffix(".part")
    subprocess.run(["curl","--fail","--location","--proto","=https","--retry","4",
                    "--max-time","180","-o",str(tmp),"https://alphacephei.com/vosk/models/"+name+".zip"],check=True)
    tmp.replace(archive)
digest = hashlib.sha256(archive.read_bytes()).hexdigest()
print("Vosk model sha256",digest)
expected = "20663dcac4d5cb783a579c54d98339344a688e4ec6e1b4a4b059fd1235454cc7"
if digest != expected:
    archive.unlink()
    raise ValueError("Wrong Vosk model hash")
with zipfile.ZipFile(archive) as z:
    for member in z.infolist():
        if member.is_dir(): continue
        path = pathlib.PurePosixPath(member.filename)
        if path.parts[0] != name or ".." in path.parts: raise ValueError("Invalid model archive")
        target = out.joinpath("wake_model",*path.parts[1:])
        target.parent.mkdir(parents=True, exist_ok=True)
        with z.open(member) as src, target.open("wb") as dst:
            shutil.copyfileobj(src,dst)
assert (out/"wake_model/am/final.mdl").is_file()
(out/"wake_model.sha256").write_text(digest)
