"""Listens to each recording and compares it with its text. The log shows each one that sounds different, for a person to check."""
import difflib, json, pathlib, re, sys

import numpy as np
import soundfile as sf
from faster_whisper import WhisperModel

name, part, parts_in_all = sys.argv[1], int(sys.argv[2]), int(sys.argv[3])
model = WhisperModel("small.en", device="cpu", compute_type="int8")
plain = lambda it: re.sub(r"[^a-z0-9 ]", "", it.lower().replace("2×", "two times").replace("-", " ")).split()
bad = 0
for folder in sorted(pathlib.Path("/tmp/voices").iterdir()):
    if not (folder / "lines.json").exists() or folder.name != name:
        continue
    for index, text in enumerate(json.loads((folder / "lines.json").read_text("utf8"))):
        if index % parts_in_all != part:
            continue
        sound, rate = sf.read(folder / f"{index:04d}.wav", dtype="float32")
        # The model listens at 16 kHz.
        sound = np.interp(np.arange(0, len(sound), rate / 16000), np.arange(len(sound)), sound).astype("float32")
        parts, _ = model.transcribe(sound, language="en", beam_size=1)
        heard = " ".join(it.text for it in parts)
        score = difflib.SequenceMatcher(None, plain(text), plain(heard)).ratio()
        if score < 0.75:
            bad += 1
            print(f"{folder.name} {score:.2f} | {text} | {heard.strip()}", flush=True)
print("different:", bad)
