"""Generate offline WAV and audit the selected eSpeak phoneme sequence against the course IPA."""
import argparse
import array
import csv
import json
import pathlib
import re
import subprocess
import sys
import wave
from collections import defaultdict

sys.stdout.reconfigure(encoding="utf-8")
ROOT = pathlib.Path(__file__).resolve().parent.parent
ASSETS = ROOT / "app" / "src" / "main" / "assets"
VOWELS = re.compile(r"iː|ɑː|ɔː|uː|ɜː|eɪ|aɪ|ɔɪ|əʊ|aʊ|ɪə|eə|ʊə|[iɪeæɒʊʌəu]")
CONTEXT = {"sound_21": "bag", "sound_23": "dog", "sound_25": "goat", "sound_35": "jam"}

def normalize(ipa):
    # eSpeak phonetic variants /ɛ/ and /ɹ/ correspond to the course's broad /e/, /r/.
    # Some GB speakers have a closer first component [iə] in NEAR.
    return (ipa.translate(str.maketrans({"ɛ": "e", "ɹ": "r", "ɡ": "g"}))
            .replace("iə", "ɪə").replace("/", "").replace(".", "").replace(" ", "").replace("͡", ""))

def segments(ipa):
    return normalize(ipa).replace("ˈ", "").replace("ˌ", "")

def primary_stress(ipa):
    normalized = normalize(ipa)
    if len(VOWELS.findall(segments(normalized))) <= 1 or "ˈ" not in normalized:
        return None
    return len(VOWELS.findall(normalized.split("ˈ")[0]))

def expected_ipa(lesson):
    expected = defaultdict(set)
    for letter in lesson["letters"]:
        expected[letter["nameAudio"]].add(letter["nameIpa"])
        for variant in letter["variants"]:
            if not variant["silent"]:
                expected[variant["audio"]].add(variant["ipa"])
            for word in variant["words"]:
                expected[word["audio"]].add(word["ipa"])
    for item in lesson["phonemes"]:
        expected[item["audio"]].add(item["ipa"])
        for word in item["words"]:
            expected[word["audio"]].add(word["ipa"])
    return expected

def matches(expected, actual):
    expected_stress = primary_stress(expected)
    return (segments(expected) == segments(actual)
            and (expected_stress is None or expected_stress == primary_stress(actual)))

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--espeak", required=True)
    parser.add_argument("--audit-only", action="store_true", help="Check engine IPA without replacing WAV files")
    args = parser.parse_args()
    exe = pathlib.Path(args.espeak).resolve()
    manifest = json.loads((ROOT / "scripts" / "audio-manifest.json").read_text(encoding="utf-8"))
    lesson = json.loads((ASSETS / "lessons.json").read_text(encoding="utf-8"))
    expected = expected_ipa(lesson)
    if set(expected) != set(manifest):
        raise ValueError("Mismatch between lesson audio references and manifest")
    output = ASSETS / "audio"
    output.mkdir(parents=True, exist_ok=True)
    rows = []
    failures = []
    # Check the phonemic representation of every clip before generating any updated files.
    for key, item in manifest.items():
        voice = item.get("voice", "en-gb-x-rp")
        common = [str(exe), "--path=" + str(exe.parent), "-v", voice]
        actual = subprocess.check_output(common + ["-q", "--ipa", item["input"]], encoding="utf-8").strip()
        targets = expected["word_" + CONTEXT[key]] if key in CONTEXT else expected[key]
        passed = any(matches(target, actual) for target in targets)
        rows.append([key, item["label"], voice, " | ".join(sorted(targets)), actual, "PASS" if passed else "FAIL"])
        if not passed:
            failures.append((key, sorted(targets), actual, voice))
    report = ROOT / "docs" / "pronunciation-audit.csv"
    report.parent.mkdir(parents=True, exist_ok=True)
    with report.open("w", encoding="utf-8-sig", newline="") as file:
        writer = csv.writer(file)
        writer.writerow(["audio_key", "label", "voice", "expected_ipa_or_context_word", "engine_ipa", "result"])
        writer.writerows(rows)
    print("IPA and primary stress:", len(rows) - len(failures), "/", len(rows), "passed")
    if failures:
        print("Mismatches:", failures)
        raise SystemExit(2)
    if args.audit_only:
        return
    for key, item in manifest.items():
        voice = item.get("voice", "en-gb-x-rp")
        path = output / (key + ".wav")
        subprocess.run([str(exe), "--path=" + str(exe.parent), "-v", voice, "-s", "135", "-w", str(path), item["input"]],
                       check=True, capture_output=True)
        with wave.open(str(path), "rb") as clip:
            params = clip.getparams()
            samples = array.array("h", clip.readframes(clip.getnframes()))
        peak = max((abs(n) for n in samples), default=0)
        if params.nframes <= 0 or peak < 100:
            failures.append((key, item["label"], peak))
            continue
        gain = min(8.0, 18000.0 / peak)
        normalized = array.array("h", (max(-32768, min(32767, round(sample * gain))) for sample in samples))
        with wave.open(str(path), "wb") as clip:
            clip.setparams(params)
            clip.writeframes(normalized.tobytes())
    print("WAV clips:", len(manifest), "silent/very quiet:", failures)
    if failures:
        raise SystemExit(3)

if __name__ == "__main__":
    main()
