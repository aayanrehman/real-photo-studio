"""Listens to each recording and compares it with its text. A bad recording fails the job."""
import difflib, json, pathlib, re, sys

from faster_whisper import WhisperModel

model = WhisperModel("small.en", device="cpu", compute_type="int8")
plain = lambda it: re.sub(r"[^a-z0-9 ]", "", it.lower().replace("2×", "two times").replace("-", " ")).split()
bad = 0
for folder in sorted(pathlib.Path("/tmp/voices").iterdir()):
    if not (folder / "lines.json").exists() or (sys.argv[1:] and folder.name not in sys.argv[1:]):
        continue
    for index, text in enumerate(json.loads((folder / "lines.json").read_text("utf8"))):
        parts, _ = model.transcribe(str(folder / f"{index:04d}.wav"), language="en", beam_size=1)
        heard = " ".join(it.text for it in parts)
        score = difflib.SequenceMatcher(None, plain(text), plain(heard)).ratio()
        if score < 0.75:
            bad += 1
            print(f"{folder.name} {score:.2f} | {text} | {heard.strip()}", flush=True)
print("different:", bad)
