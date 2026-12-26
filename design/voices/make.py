"""Records the lines of the guide with an open voice model. The app plays the recordings, so it sounds the same on each phone.

The lines come from the code: the first text of each Txt("...") in the Kotlin files, and the texts of the iPhone guide.
Each voice gives one file with all recordings, and one list that says where each line is.
"""
import json, pathlib, re, subprocess, sys

import numpy as np
import soundfile as sf
from kokoro import KPipeline

ROOT = pathlib.Path(__file__).resolve().parents[2]
CODE = ROOT / "app/src/main/java/com/aayanrehman/realphotostudio"
WEB = ROOT / "docs/iphone"
ASSETS = ROOT / "app/src/main/assets/voices"
RATE = 24000
# Name of the file, voice of the model, speed.
VOICES = [("ava", "af_heart", 0.94), ("max", "am_michael", 0.94), ("emma", "bf_emma", 0.96)]


def clean(text):
    return text.replace('\\"', '"').replace("\\'", "'").replace("\\u00d7", "×").strip()


def lines():
    found = {}
    def add(text):
        text = clean(text)
        if len(text.split()) > 1 or text.endswith("."):
            found.setdefault(text, None)
    string = r'"((?:[^"\\]|\\.)*)"'
    for name in ["director/Talk.kt", "director/Subjects.kt", "director/Tips.kt", "director/Around.kt"]:
        path = CODE / name
        if path.exists():
            for text in re.findall(r"Txt\(\s*" + string, path.read_text("utf8")):
                if "$" not in text:
                    add(text)
    models = (CODE / "director/Models.kt").read_text("utf8")
    for text in re.findall(r"^\s+[A-Z_]+\(" + string, models, re.M) + re.findall(r"Cue\.[A-Z_]+ to \(" + string, models):
        add(text)
    # A pose has a title, then four steps, then sometimes a thing to hold.
    for block in (CODE / "shoot/Guides.kt").read_text("utf8").split("PoseGuide(\n")[1:]:
        for text in re.findall(r"Txt\(\s*" + string, block)[1:5]:
            add(text)
    for text in re.findall(r"^\s+(?:place|body|hands|face): " + string, (WEB / "js/guides.js").read_text("utf8"), re.M):
        add(text)
    brain = (WEB / "js/brain.js").read_text("utf8")
    for part in [brain[brain.index("const CUES"):brain.index("const FIXED")], brain[brain.index("const START"):brain.index("export function pick")]]:
        for a, b in re.findall(r"'((?:[^'\\\n]|\\.)*)'|" + string, part):
            text = clean(a or b)
            if " " in text or text.endswith("."):
                add(text)
    for text in ["Turn around slowly. Show me the place.", "Stop. This is the place.", "Turn right", "Turn left", "It is dark. Night mode is on.", "Move into the outline"]:
        add(text)
    return list(found)


def trim(sound):
    """Removes the silence at both ends. A short fade stops clicks."""
    loud = np.abs(sound) > 0.012
    if not loud.any():
        raise ValueError("silent")
    first, last = loud.argmax(), len(loud) - loud[::-1].argmax()
    sound = sound[max(0, first - int(0.03 * RATE)):last + int(0.09 * RATE)].copy()
    fade = int(0.012 * RATE)
    sound[:fade] *= np.linspace(0, 1, fade)
    sound[-fade:] *= np.linspace(1, 0, fade)
    return sound


def even(sound):
    """All lines get the same loudness."""
    voiced = sound[np.abs(sound) > 0.02]
    sound = sound * (0.11 / max(1e-4, float(np.sqrt(np.mean(voiced ** 2)))))
    return np.tanh(sound * 1.05) * 0.95


def encode(sound, path, *options):
    wav = path.with_suffix(".wav")
    sf.write(wav, sound, RATE)
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", str(wav), "-ac", "1", *options, str(path)], check=True)
    wav.unlink()
    return path.read_bytes()


def spoken(text):
    # The model needs an end mark for a natural fall of the voice.
    text = text.replace("2×", "two times")
    return text if text[-1] in ".!?" else text + "."


def main(names):
    wanted = lines()
    print(len(wanted), "lines")
    temp = pathlib.Path("/tmp/voices")
    temp.mkdir(exist_ok=True)
    (WEB / "voices").mkdir(exist_ok=True)
    ASSETS.mkdir(parents=True, exist_ok=True)
    for name, voice, speed in VOICES:
        if names and name not in names:
            continue
        talk = KPipeline(lang_code=voice[0], repo_id="hexgrad/Kokoro-82M")
        # To record all lines again, for example with a new speed, delete the files of the voice first.
        old = {}
        for kind, folder in {"m4a": WEB / "voices", "ogg": ASSETS}.items():
            if (folder / f"{name}.json").exists():
                old[kind] = json.loads((folder / f"{name}.json").read_text("utf8")), (folder / f"{name}.{kind}").read_bytes()
        packs = {"m4a": bytearray(), "ogg": bytearray()}
        places = {"m4a": {}, "ogg": {}}
        check = temp / name
        check.mkdir(exist_ok=True)
        seconds = 0
        fresh = []
        for index, text in enumerate(wanted):
            if len(old) == 2 and all(text in known for known, _ in old.values()):
                # This line has a good recording from an earlier run.
                for kind, (known, data) in old.items():
                    first, size = known[text]
                    places[kind][text] = [len(packs[kind]), size]
                    packs[kind] += data[first:first + size]
                continue
            fresh.append(text)
            parts = [part.audio.numpy() for part in talk(spoken(text), voice=voice, speed=speed)]
            sound = even(trim(np.concatenate(parts)))
            seconds += len(sound) / RATE
            sf.write(check / f"{len(fresh) - 1:04d}.wav", sound, RATE)
            for kind, options in {"m4a": ["-c:a", "aac", "-b:a", "28k", "-movflags", "+faststart"], "ogg": ["-c:a", "libopus", "-b:a", "16k", "-application", "voip"]}.items():
                data = encode(sound, temp / f"clip.{kind}", *options)
                places[kind][text] = [len(packs[kind]), len(data)]
                packs[kind] += data
        (check / "lines.json").write_text(json.dumps(fresh, ensure_ascii=False), "utf8")
        for kind, folder in {"m4a": WEB / "voices", "ogg": ASSETS}.items():
            (folder / f"{name}.{kind}").write_bytes(packs[kind])
            (folder / f"{name}.json").write_text(json.dumps(places[kind], ensure_ascii=False, separators=(",", ":")), "utf8")
        print(name, len(fresh), "new", f"{seconds / 60:.1f} min", {kind: f"{len(it) / 1e6:.2f} MB" for kind, it in packs.items()}, flush=True)


if __name__ == "__main__":
    if sys.argv[1:] == ["--list"]:
        print("\n".join(lines()))
    else:
        main(sys.argv[1:])
