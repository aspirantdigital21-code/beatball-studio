"""Local PC helper for real piano transcription, not an Android runtime.
Install a compatible PyTorch environment, piano-transcription-inference==0.0.6
and librosa; or install aria-amt from its official repository separately.
Use only trusted model checkpoints. No audio uploads.
"""
import argparse
import hashlib
import json
from pathlib import Path
import subprocess
import tempfile
import time

def digest(path):
    with open(path, "rb") as f:
        return hashlib.file_digest(f, "sha256").hexdigest()

def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("model", choices=["bytedance", "aria"])
    p.add_argument("audio", type=Path)
    p.add_argument("output", type=Path)
    p.add_argument("--checkpoint", type=Path, required=True)
    p.add_argument("--sha256", required=True, help="Trusted checkpoint SHA-256")
    p.add_argument("--start", type=float, default=0)
    p.add_argument("--duration", type=float, default=30)
    p.add_argument("--device", choices=["cpu", "cuda"], default="cpu", help="ByteDance only; Aria uses its own device selection")
    a = p.parse_args()
    if not (0 <= a.start < 86400 and .5 <= a.duration <= 90):
        p.error("Choose 0.5–90 seconds of source audio")
    if digest(a.checkpoint).lower() != a.sha256.lower():
        p.error("Checkpoint hash mismatch")
    if a.output.suffix.lower() not in (".mid", ".midi") or a.output.exists():
        p.error("Choose a new MIDI output filename")
    a.output.parent.mkdir(parents=True, exist_ok=True)
    start = time.monotonic()
    with tempfile.TemporaryDirectory() as temp:
        root = Path(temp)
        wav = root / "portion.wav"
        subprocess.run(["ffmpeg", "-nostdin", "-v", "error", "-ss", str(a.start), "-i", str(a.audio), "-t", str(a.duration), "-vn", "-ac", "1", "-ar", "44100", str(wav)], check=True)
        if a.model == "bytedance":
            import librosa
            from piano_transcription_inference import PianoTranscription, sample_rate
            from importlib.metadata import version
            if version("piano-transcription-inference") != "0.0.6":
                raise RuntimeError("Use pinned inference package 0.0.6")
            audio, _ = librosa.load(str(wav), sr=sample_rate, mono=True)
            result = root / "result.mid"
            PianoTranscription(device=a.device, checkpoint_path=str(a.checkpoint)).transcribe(audio, str(result))
        else:
            dest = root / "aria"
            dest.mkdir()
            subprocess.run(["aria-amt", "transcribe", "medium-double", str(a.checkpoint), "-load_path", str(wav), "-save_dir", str(dest), "-bs", "1"], check=True)
            candidates = sorted(list(dest.rglob("*.mid")) + list(dest.rglob("*.midi")))
            if len(candidates) != 1:
                raise RuntimeError("Expected exactly one Aria MIDI result")
            result = candidates[0]
        data = result.read_bytes()
        if not data.startswith(b"MThd") or not 14 <= len(data) <= 8*1024*1024:
            raise RuntimeError("Invalid MIDI result")
        with a.output.open("xb") as f:
            f.write(data)
    report = {"model": a.model, "checkpoint_sha256": a.sha256.lower(), "source_sha256": digest(a.audio), "selection_start": a.start, "selection_duration": a.duration, "midi_sha256": digest(a.output), "elapsed_seconds": time.monotonic()-start}
    a.output.with_suffix(a.output.suffix+".json").write_text(json.dumps(report, indent=2), encoding="utf-8")
    print("Import this MIDI in BeatBall Advanced Models:", a.output)

if __name__ == "__main__":
    main()
