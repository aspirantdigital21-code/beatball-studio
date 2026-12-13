#!/data/data/com.termux/files/usr/bin/bash
set -euo pipefail
repo="aspirantdigital21-code/beatball-studio"
build="${1:?build number required}"
run="${2:?run ID required}"
commit="${3:?commit required}"
[[ "$build" =~ ^[0-9]+$ && "$run" =~ ^[0-9]+$ && "$commit" =~ ^[0-9a-f]{40}$ ]]
[[ "$(gh run view "$run" -R "$repo" --json conclusion --jq .conclusion)" == success ]]
[[ "$(gh run view "$run" -R "$repo" --json number --jq .number)" == "$build" ]]
[[ "$(gh run view "$run" -R "$repo" --json headSha --jq .headSha)" == "$commit" ]]
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
gh release download "ci-debug-$run" -R "$repo" -p app-debug.apk -p SHA256SUMS -p signing.txt -p build-info.txt -D "$tmp"
(
    cd "$tmp"
    [[ -s app-debug.apk && -s SHA256SUMS && -s signing.txt && -s build-info.txt ]]
    grep -Fx "Build: $build" build-info.txt
    grep -Fx "Run: $run" build-info.txt
    grep -Fx "Commit: $commit" build-info.txt
    pinned="f29e31b9bff38e542dea9e47f963bac4efd2336e6a8c52080b266c121d65f143"
    grep -Fx "Signer SHA-256: $pinned" build-info.txt
    [[ "$(wc -l < SHA256SUMS)" -eq 1 ]]
    grep -Eq '^[a-fA-F0-9]{64}  app-debug\.apk$' SHA256SUMS
    sha256sum -c SHA256SUMS
    reported=$(sed -nE 's/^(Signer #[0-9]+|V[0-9]+(\.[0-9]+)? Signer( #[0-9]+)?):? certificate SHA-256 digest: ([[:xdigit:]]{64})[[:space:]]*$/\4/p' signing.txt | tr '[:upper:]' '[:lower:]' | sort -u)
    [[ "$reported" == "$pinned" ]]
    if command -v apksigner >/dev/null 2>&1; then
        apksigner verify --print-certs app-debug.apk | tee local-signing.txt
        actual=$(sed -nE 's/^(Signer #[0-9]+|V[0-9]+(\.[0-9]+)? Signer( #[0-9]+)?):? certificate SHA-256 digest: ([[:xdigit:]]{64})[[:space:]]*$/\4/p' local-signing.txt | tr '[:upper:]' '[:lower:]' | sort -u)
        [[ "$actual" == "$pinned" ]]
    fi
)
dir="/storage/emulated/0/Download/BeatBall/APK/Build-$build"
mkdir -p "$dir"
cp "$tmp"/{app-debug.apk,SHA256SUMS,signing.txt,build-info.txt} "$dir/"
(cd "$dir" && sha256sum -c SHA256SUMS)
echo "Verified Build-$build: $dir/app-debug.apk"
termux-open "$dir/app-debug.apk"
