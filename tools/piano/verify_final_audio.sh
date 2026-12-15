#!/usr/bin/env bash
# Public pinned dependencies and smoke tests for the final piano build.
set -euo pipefail
cd "$(dirname "$0")/../.."
dst=app/src/main/assets/piano
mkdir -p "$dst"
curl --retry 3 -fsSL 'https://storage.googleapis.com/mediapipe-models/audio_classifier/yamnet/float32/latest/yamnet.tflite' -o "$dst/yamnet.tflite"
echo "4d8b4a53282dc83ef04e3e7dbc4fbc98082e34e44ed798e16c3a0cdd4c584faf  $dst/yamnet.tflite" | sha256sum -c -
python - <<'PY'
import zipfile, pathlib, numpy as np
from tflite_runtime.interpreter import Interpreter
dst=pathlib.Path('app/src/main/assets/piano')
path=dst/'yamnet.tflite'
with zipfile.ZipFile(path) as z:
    labels=z.read('yamnet_label_list.txt').decode('utf-8').splitlines()
assert len(labels)==521
(dst/'yamnet_labels.txt').write_text('\n'.join(labels)+'\n',encoding='utf-8')
(dst/'YAMNET_NOTICE.txt').write_text('Google YAMNet; AudioSet label ontology CC BY-SA 4.0 https://creativecommons.org/licenses/by-sa/4.0/ ; https://github.com/tensorflow/models/tree/master/research/audioset/yamnet')
model=Interpreter(model_path=str(path),num_threads=2)
model.allocate_tensors()
inp=model.get_input_details();out=model.get_output_details()
assert len(inp)==len(out)==1
assert np.prod(inp[0]['shape'])==15600 and np.prod(out[0]['shape'])==521
assert inp[0]['dtype']==out[0]['dtype']==np.float32
audio=(.2*np.sin(2*np.pi*440*np.arange(15600)/16000)).astype(np.float32).reshape(inp[0]['shape'])
model.set_tensor(inp[0]['index'],audio);model.invoke()
scores=model.get_tensor(out[0]['index'])
assert np.isfinite(scores).all() and np.max(scores)>0
print('Real YAMNet inference verified')
PY
bash tools/piano/prepare_lame.sh
vendor=app/src/main/cpp/lame_vendor
src="$vendor/lame-3.100"
names=(VbrTag bitstream encoder fft gain_analysis id3tag lame newmdct presets psymodel quantize quantize_pvt reservoir set_get tables takehiro util vbrquantize version mpglib_interface)
sources=()
for name in "${names[@]}"; do sources+=("$src/libmp3lame/$name.c"); done
cc -shared -fPIC -O2 -DHAVE_CONFIG_H -DNDEBUG -I"$vendor/config/host" -I"$src/include" -I"$src/libmp3lame" -I"$src/mpglib" "${sources[@]}" -lm -o /tmp/libbeatball_lame.so
cc -O2 -I"$src/include" tools/piano/mp3_smoke.c -L/tmp -lbeatball_lame -Wl,-rpath,/tmp -lm -o /tmp/mp3-smoke
/tmp/mp3-smoke /tmp/test-piano.mp3
ffmpeg_bin="$(python -c 'import imageio_ffmpeg; print(imageio_ffmpeg.get_ffmpeg_exe())')"
"$ffmpeg_bin" -v error -i /tmp/test-piano.mp3 -f s16le -ac 2 -ar 44100 /tmp/decoded-piano.pcm
python - <<'PY'
import numpy as np
pcm=np.fromfile('/tmp/decoded-piano.pcm',dtype='<i2')
assert abs(pcm.size-88200)<=2304 and np.max(np.abs(pcm.astype(np.int32)))>1000, pcm.size
print('Real MP3 encode/decode and duration verified')
PY
g++ -std=c++17 -fsyntax-only -I"$JAVA_HOME/include" -I"$JAVA_HOME/include/linux" -I"$src/include" app/src/main/cpp/mp3_jni.cpp
