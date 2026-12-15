#!/usr/bin/env bash
# Original LAME 3.100 source, encoder-only, dynamically linked.
set -euo pipefail
root="$(cd "$(dirname "$0")/../.." && pwd)"
dst="$root/app/src/main/cpp/lame_vendor"
mkdir -p "$dst" "$root/app/src/main/assets/piano/licenses"
archive="$dst/lame-3.100.tar.gz"
curl --retry 3 -fsSL 'https://deb.debian.org/debian/pool/main/l/lame/lame_3.100.orig.tar.gz' -o "$archive"
echo "ddfe36cab873794038ae2c1210557ad34857a4b6bdc515785d1da9e175b1da1e  $archive" | sha256sum -c -
tar -xzf "$archive" -C "$dst"
src="$dst/lame-3.100"
# Use an opaque asset extension to avoid Android gzip asset handling.
license_dir="$root/app/src/main/assets/piano/licenses"
rm -f "$license_dir/lame-3.100.tar.gz"
cp "$archive" "$license_dir/lame-3.100-source.bin"
cmp "$archive" "$license_dir/lame-3.100-source.bin"
printf '%s\n' 'lame-3.100-source.bin is the original, unmodified LAME 3.100 tar.gz archive. Rename to lame-3.100.tar.gz before extracting.' 'SHA-256: ddfe36cab873794038ae2c1210557ad34857a4b6bdc515785d1da9e175b1da1e' 'Source: https://deb.debian.org/debian/pool/main/l/lame/lame_3.100.orig.tar.gz' > "$license_dir/LAME-SOURCE-README.txt"
cp "$src/COPYING" "$root/app/src/main/assets/piano/licenses/LAME-COPYING.txt"
ndk="${ANDROID_HOME:?}/ndk/26.3.11579264/toolchains/llvm/prebuilt/linux-x86_64/bin"
for spec in 'arm64-v8a:aarch64-linux-android:aarch64-linux-android' 'armeabi-v7a:arm-linux-androideabi:armv7a-linux-androideabi' 'x86:i686-linux-android:i686-linux-android' 'x86_64:x86_64-linux-android:x86_64-linux-android'; do
    IFS=: read -r abi host target <<< "$spec"
    mkdir -p "$dst/config/$abi"
    (
      cd "$dst/config/$abi"
      CC="$ndk/${target}26-clang" AR="$ndk/llvm-ar" RANLIB="$ndk/llvm-ranlib" CFLAGS="-O2 -fPIC" "$src/configure" --build=x86_64-pc-linux-gnu --host="$host" --disable-decoder --disable-frontend --disable-nasm --disable-gtktest --disable-analyzer-hooks
      test -s config.h
      # Portable encoder: do not require optional NASM or SSE helper objects.
      printf '\n#undef HAVE_XMMINTRIN_H\n#undef MIN_ARCH_SSE\n#undef HAVE_NASM\n' >> config.h
    )
done
mkdir -p "$dst/config/host"
(cd "$dst/config/host" && "$src/configure" --disable-decoder --disable-frontend --disable-nasm --disable-gtktest --disable-analyzer-hooks && printf '\n#undef HAVE_XMMINTRIN_H\n#undef MIN_ARCH_SSE\n#undef HAVE_NASM\n' >> config.h)
