#!/usr/bin/env bash
set -euo pipefail
root="$(cd "$(dirname "$0")/.." && pwd)"
dir="$root/.assets-cache/stockfish"
mkdir -p "$dir"
archive="$(mktemp)"
trap 'rm "$archive"' EXIT
curl --fail --location --retry 3 --output "$archive" \
  https://github.com/official-stockfish/Stockfish/releases/download/sf_19/stockfish-linux-x86-64-universal.tar.gz
echo "9defc0d4e55d49c65a6d042f3e571a39fcea499ade6dbe741b53b8c65e03611f  $archive" | sha256sum --check -
tar -xOzf "$archive" stockfish/stockfish-linux-x86-64-universal > "$dir/stockfish-linux-x64"
chmod +x "$dir/stockfish-linux-x64"
