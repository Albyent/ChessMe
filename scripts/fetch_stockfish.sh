#!/usr/bin/env bash
set -euo pipefail

# Downloads official Stockfish 19 Android binaries into core/engine/src/main/jniLibs/
# so Gradle bundles them into the offline APK without storing 192 MB of binaries in Git.

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TMP_DIR="$(mktemp -d)"
trap 'rm -rf "$TMP_DIR"' EXIT

BASE_URL="https://github.com/official-stockfish/Stockfish/releases/download/sf_19"

fetch_abi() {
    local archive="$1"
    local inner_bin="$2"
    local abi="$3"
    local dest_dir="$ROOT_DIR/core/engine/src/main/jniLibs/$abi"
    local dest_file="$dest_dir/libstockfish.so"

    mkdir -p "$dest_dir"
    echo "Downloading $archive..."
    curl -fL --retry 3 -o "$TMP_DIR/$archive" "$BASE_URL/$archive"
    tar -xzf "$TMP_DIR/$archive" -C "$TMP_DIR" "$inner_bin"
    mv "$TMP_DIR/$inner_bin" "$dest_file"
    chmod +x "$dest_file"
    echo "Installed $dest_file"
}

fetch_abi "stockfish-android-arm64-universal.tar.gz" "stockfish/stockfish-android-arm64-universal" "arm64-v8a"
fetch_abi "stockfish-android-armv7-neon.tar.gz" "stockfish/stockfish-android-armv7-neon" "armeabi-v7a"

echo "Done! Stockfish 19 binaries are ready for offline Gradle builds."
