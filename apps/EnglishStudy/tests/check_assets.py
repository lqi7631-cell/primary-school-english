import json
import pathlib
import sys
import wave
import zipfile
import array

root = pathlib.Path(__file__).resolve().parent.parent
assets = root / "app/src/main/assets"
lesson = json.loads((assets / "lessons.json").read_text(encoding="utf-8"))
manifest = json.loads((root / "scripts/audio-manifest.json").read_text(encoding="utf-8"))
assert len(lesson["letters"]) == 26
assert "".join(x["upper"] for x in lesson["letters"]) == "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
assert "".join(x["lower"] for x in lesson["letters"]) == "abcdefghijklmnopqrstuvwxyz"
assert len({x["ipa"] for x in lesson["phonemes"]}) == 44
references = set()
for letter in lesson["letters"]:
    assert letter["nameIpa"] and letter["nameAudio"]
    references.add(letter["nameAudio"])
    assert letter["variants"][0]["primary"] is True
    for variant in letter["variants"]:
        assert variant["words"]
        if not variant["silent"]:
            references.add(variant["audio"])
        for word in variant["words"]:
            assert word["text"] and word["ipa"] and word["meaning"]
            references.add(word["audio"])
for item in lesson["phonemes"]:
    references.add(item["audio"])
    for word in item["words"]:
        references.add(word["audio"])
assert references == set(manifest), (references - set(manifest), set(manifest) - references)
for key in sorted(references):
    path = assets / "audio" / (key + ".wav")
    with wave.open(str(path), "rb") as clip:
        assert clip.getnchannels() == 1
        assert clip.getsampwidth() == 2
        assert clip.getnframes() > 0
        samples = array.array("h", clip.readframes(clip.getnframes()))
        assert max(abs(n) for n in samples) >= 100, key
print(f"Course assets: 26 letters, 44 unique phonemes, {len(references)} non-silent audio files verified.")
if len(sys.argv) > 1:
    apk = pathlib.Path(sys.argv[1])
    with zipfile.ZipFile(apk) as archive:
        assert archive.testzip() is None
        assert "classes.dex" in archive.namelist()
        assert archive.read("classes.dex").startswith(b"dex\n")
        assert "AndroidManifest.xml" in archive.namelist()
        for key in references:
            name = "assets/audio/" + key + ".wav"
            assert archive.getinfo(name).compress_type == zipfile.ZIP_STORED, key
            assert archive.read(name) == (assets / "audio" / (key + ".wav")).read_bytes()
        assert archive.read("assets/lessons.json") == (assets / "lessons.json").read_bytes()
    print("APK: DEX, manifest, curriculum and uncompressed playable WAV assets verified.")
