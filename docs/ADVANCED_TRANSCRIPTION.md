# Advanced model interoperability (Build 122)

The APK continues to run Demucs and Basic Pitch locally. YourMT3+, Aria-AMT
and ByteDance are **not native Android backends** in this build. Import their
MIDI output using AI Song to Piano Studio > Advanced Models. This uses a new
SMF format 0/1 reader rather than the legacy MIDI attack-only importer.

## Local computer workflow

- Use a legally available recording, ideally an isolated piano stem for
  Aria-AMT or ByteDance. YourMT3+ targets mixed instruments.
- Install the official runtime in a separate environment. Read the model
  and checkpoint terms before downloading. Use trusted checkpoint files.
- For ByteDance install a compatible PyTorch and FFmpeg setup, then
  `python -m pip install piano-transcription-inference==0.0.6`.
  For Aria-AMT use its documented Python 3.11 environment and checkpoint.
- Run `python tools/piano/transcribe_local.py bytedance INPUT.wav OUTPUT.mid --checkpoint MODEL.pth --sha256 TRUSTED_HASH --start 10 --duration 20`.
  For Aria substitute `aria` and its safetensors checkpoint. The helper
  executes the actual upstream model, not a heuristic. First obtain the
  expected checksum from a trusted source. Do not trust arbitrary PyTorch
  pickle checkpoints. No automatic downloads or uploads occur in our helper.
- YourMT3+ remains an independent external runtime; follow its upstream
  local instructions and import its MIDI. No GPL code is bundled.
- Transfer the resulting MIDI to Android. Open Advanced Models and import.
  Preview it, select SoundFont or compact piano, optionally arrange, then
  Render & Use.

Import supports PPQ tempo changes, polyphony, duration and velocity.
No extra 0.9-second intro is added. MIDI file duration comes from its end
events (not the original recording length). Percussion, out-of-range and
unterminated notes are omitted and reported. Independent multi-channel
pedal events cannot be represented by the global piano pedal and are
omitted. All pitched instruments are rendered as piano.

## Benchmark

Install pretty_midi==0.2.10, mir_eval==0.8.2, numpy==1.26.4 in a separate
environment. Run
`python tools/piano/benchmark_transcription.py reference.mid basic.mid aria.mid`.
Reference MIDI must be aligned to the same source portion and use the same
pitch selection. Reports note onset and onset+offset precision/recall/F1.
Do not equate these metrics with subjective musical quality.

## References

- https://github.com/mimbres/YourMT3 (GPL-3.0 repository)
- https://github.com/EleutherAI/aria-amt (Apache-2.0 repository)
- https://github.com/bytedance/piano_transcription
- https://pypi.org/project/piano-transcription-inference/0.0.6/

External inference and accuracy benchmarking require actual compatible
model environments and a reference dataset; Android CI does not establish
their performance. Mobile export, quantization and native inference remain
future work. YAMNet and MP3 export also remain pending.
