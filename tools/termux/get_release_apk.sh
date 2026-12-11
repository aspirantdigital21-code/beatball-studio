#!/data/data/com.termux/files/usr/bin/bash
set -euo pipefail
repo=aspirantdigital21-code/beatball-studio
id="${1:?Usage: get_release_apk.sh RUN_ID COMMIT}"
commit="${2:?Expected commit SHA required}"
[[ "$id" =~ ^[0-9]+$ && "$commit" =~ ^[a-f0-9]{40}$ ]]
gh run watch "$id" -R "$repo" --exit-status
[[ "$(gh run view "$id" -R "$repo" --json conclusion --jq .conclusion)" == success ]]
[[ "$(gh run view "$id" -R "$repo" --json headSha --jq .headSha)" == "$commit" ]]
number=$(gh run view "$id" -R "$repo" --json number --jq .number)
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
gh release download "ci-release-$id" -R "$repo" -p app-release.apk -p SHA256SUMS -p signing.txt -p build-info.txt -D "$tmp"
(
  cd "$tmp"
  grep -Fx "Build: $number" build-info.txt
  grep -Fx "Run: $id" build-info.txt
  grep -Fx "Commit: $commit" build-info.txt
  pinned="f29e31b9bff38e542dea9e47f963bac4efd2336e6a8c52080b266c121d65f143"
  grep -Fx "Signer SHA-256: $pinned" build-info.txt
  [[ "$(wc -l < SHA256SUMS)" -eq 1 ]]
  grep -Eq '^[a-fA-F0-9]{64}  app-release\.apk$' SHA256SUMS
  sha256sum -c SHA256SUMS
  reported=$(sed -nE 's/^(Signer #[0-9]+|V[0-9]+(\.[0-9]+)? Signer( #[0-9]+)?):? certificate SHA-256 digest: ([[:xdigit:]]{64})[[:space:]]*$/\4/p' signing.txt | tr '[:upper:]' '[:lower:]' | sort -u)
  [[ "$reported" == "$pinned" ]]
  if command -v apksigner >/dev/null 2>&1; then
    apksigner verify --print-certs app-release.apk | tee local-signing.txt
    actual=$(sed -nE 's/^(Signer #[0-9]+|V[0-9]+(\.[0-9]+)? Signer( #[0-9]+)?):? certificate SHA-256 digest: ([[:xdigit:]]{64})[[:space:]]*$/\4/p' local-signing.txt | tr '[:upper:]' '[:lower:]' | sort -u)
    [[ "$actual" == "$pinned" ]]
  else
    echo "CI signer report and checksum verified; Android installer verifies signature."
  fi
)
dir="/storage/emulated/0/Download/BeatBall/APK/Release-$number"
mkdir -p "$dir"
cp "$tmp"/{app-release.apk,SHA256SUMS,signing.txt,build-info.txt} "$dir/"
(cd "$dir" && sha256sum -c SHA256SUMS)
termux-open "$dir/app-release.apk"
