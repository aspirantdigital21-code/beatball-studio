#!/usr/bin/env bash
# Optional desktop-side neural separation. Audio stays on the local machine.
# Install Python 3.10/3.11, ffmpeg, and a compatible PyTorch/torchaudio build.
# In a dedicated environment: python -m pip install 'demucs==4.0.1'
set -euo pipefail
if [[ $# -ne 4 ]]; then
  echo "Usage: bash separate-stems.sh INPUT START_SECONDS DURATION_SECONDS OUTPUT_DIR" >&2
  exit 2
fi
input=$1; start=$2; duration=$3; out=$4
[[ -f "$input" ]] || { echo "Input file not found" >&2; exit 2; }
mkdir -p "$out"
out=$(cd "$out" && pwd)
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
ffmpeg -nostdin -hide_banner -loglevel error -ss "$start" -i "$input" -t "$duration" -vn -ar 44100 -ac 2 "$tmp/portion.wav"
python -m demucs -n htdemucs -o "$out" "$tmp/portion.wav"
echo "Import vocals.wav, bass.wav or other.wav from $out/htdemucs/portion into BeatBall Piano Studio, starting at 0 seconds."
