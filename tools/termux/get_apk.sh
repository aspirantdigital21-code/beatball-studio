#!/data/data/com.termux/files/usr/bin/bash
set -euo pipefail
repo=aspirantdigital21-code/beatball-studio
gh auth status
gh run list -R "$repo" --workflow android.yml --branch main -L 5
if [[ $# -gt 0 ]]; then
    [[ "$1" =~ ^[0-9]+$ ]] || { echo "Usage: $0 [build-number]"; exit 2; }
    id=$(gh run list -R "$repo" --workflow android.yml --branch main -L 100 --json number,databaseId --jq ".[] | select(.number == $1) | .databaseId")
else
    id=$(gh run list -R "$repo" --workflow android.yml --branch main -L 1 --json databaseId --jq '.[0].databaseId')
fi
[[ "$id" =~ ^[0-9]+$ ]] || { echo "Build not found."; exit 1; }
number=$(gh run view "$id" -R "$repo" --json number --jq .number)
status=$(gh run view "$id" -R "$repo" --json status --jq .status)
echo "Checking build #$number (run $id)"
if [[ "$status" != completed ]]; then
    gh run watch "$id" -R "$repo" --exit-status
fi
[[ "$(gh run view "$id" -R "$repo" --json conclusion --jq .conclusion)" == success ]] || { echo "Build did not pass. No APK installed."; exit 1; }
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
gh release download "ci-debug-$id" -R "$repo" -p app-debug.apk -p SHA256SUMS -p signing.txt -p build-info.txt -D "$tmp"
(
    cd "$tmp"
    [[ -s app-debug.apk && -s SHA256SUMS && -s signing.txt && -s build-info.txt ]]
    grep -Fx "Build: $number" build-info.txt
    grep -Fx "Run: $id" build-info.txt
    [[ "$(wc -l < SHA256SUMS)" -eq 1 ]]
    grep -Eq '^[a-fA-F0-9]{64}  app-debug\.apk$' SHA256SUMS
    sha256sum -c SHA256SUMS
    cat build-info.txt
    if command -v apksigner >/dev/null 2>&1; then
        apksigner verify --print-certs app-debug.apk | tee local-signing.txt
        expected=$(sed -n 's/^Signer SHA-256: //p' build-info.txt)
        actual=$(sed -n 's/^Signer #1 certificate SHA-256 digest: //p' local-signing.txt)
        [[ -n "$actual" && "$actual" == "$expected" ]]
    else
        echo "APK signature verified by CI; local file SHA-256 verified."
    fi
)
dir="/storage/emulated/0/Download/BeatBall/APK/Build-$number"
mkdir -p "$dir"
cp "$tmp"/{app-debug.apk,SHA256SUMS,signing.txt,build-info.txt} "$dir/"
echo "Verified APK: $dir/app-debug.apk"
termux-open "$dir/app-debug.apk"
