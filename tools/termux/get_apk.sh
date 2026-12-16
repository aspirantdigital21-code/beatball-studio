#!/data/data/com.termux/files/usr/bin/bash
set -euo pipefail
repo=aspirantdigital21-code/beatball-studio
gh auth status
trap 'echo "FAILED at line $LINENO. APK not installed." >&2' ERR
if [[ ${1:-} == --run-id ]]; then
    [[ $# == 2 && "$2" =~ ^[0-9]+$ ]] || { echo "Usage: $0 --run-id RUN_ID"; exit 2; }
    id=$2
elif [[ $# -gt 0 ]]; then
    [[ $# == 1 && "$1" =~ ^[0-9]+$ ]] || { echo "Usage: $0 [build-number]"; exit 2; }
    id=$(gh run list -R "$repo" --workflow android.yml -L 100 --json number,databaseId --jq ".[] | select(.number == $1) | .databaseId")
else
    id=$(gh run list -R "$repo" --workflow android.yml -L 1 --json databaseId --jq '.[0].databaseId')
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
    pinned="f29e31b9bff38e542dea9e47f963bac4efd2336e6a8c52080b266c121d65f143"
    expected=$(sed -n 's/^Signer SHA-256: //p' build-info.txt | tr '[:upper:]' '[:lower:]')
    reported=$(sed -nE 's/^(Signer #[0-9]+|V[0-9]+(\.[0-9]+)? Signer( #[0-9]+)?):? certificate SHA-256 digest: ([[:xdigit:]]{64})[[:space:]]*$/\4/p' signing.txt | tr '[:upper:]' '[:lower:]' | sort -u)
    if [[ "$number" == 4 && -z "$expected" ]]; then
        echo "Build #4 legacy metadata: using pinned signer and CI signing report."
        expected="$pinned"
    fi
    if [[ "$expected" != "$pinned" || "$reported" != "$pinned" ]]; then
        echo "ERROR: CI signer fingerprint mismatch." >&2
        exit 1
    fi
    if command -v apksigner >/dev/null 2>&1; then
        apksigner verify --print-certs app-debug.apk | tee local-signing.txt
        actual=$(sed -nE 's/^(Signer #[0-9]+|V[0-9]+(\.[0-9]+)? Signer( #[0-9]+)?):? certificate SHA-256 digest: ([[:xdigit:]]{64})[[:space:]]*$/\4/p' local-signing.txt | tr '[:upper:]' '[:lower:]' | sort -u)
        if [[ "$actual" != "$pinned" ]]; then
            echo "ERROR: Local APK signer fingerprint mismatch: $actual" >&2
            exit 1
        fi
        echo "Local APK signature: OK"
    else
        echo "CI signer report and local file SHA-256 verified; Android installer will verify the APK signature."
    fi
)
dir="/storage/emulated/0/Download/BeatBall/APK/Build-$number"
mkdir -p "$dir" || { echo "Storage access denied. Run termux-setup-storage and allow access." >&2; exit 1; }
cp "$tmp"/{app-debug.apk,SHA256SUMS,signing.txt,build-info.txt} "$dir/"
(cd "$dir" && sha256sum -c SHA256SUMS)
echo "Verified APK: $dir/app-debug.apk"
termux-open "$dir/app-debug.apk"
