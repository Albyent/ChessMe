#!/usr/bin/env bash
set -euo pipefail

# Build the native Android executables from the pinned Stockfish 19 source.
root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ndk_version=28.2.13676358
sdk_dir="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
ndk_dir="${ANDROID_NDK_HOME:-$sdk_dir/ndk/$ndk_version}"
jobs="${STOCKFISH_BUILD_JOBS:-2}"
case "$(uname -s)" in
    Linux) host=linux-x86_64 ;;
    Darwin) host=darwin-x86_64 ;;
    *) printf 'Build the Android Stockfish binaries on Linux or macOS.\n' >&2; exit 1 ;;
esac
toolchain="$ndk_dir/toolchains/llvm/prebuilt/$host/bin"
if [[ ! -x "$toolchain/aarch64-linux-android26-clang++" ]] ||
    [[ "$(awk -F ' *= *' '$1 == "Pkg.Revision" { print $2 }' "$ndk_dir/source.properties")" != "$ndk_version" ]]; then
    printf 'Install Android NDK %s and point ANDROID_HOME or ANDROID_NDK_HOME to it.\n' "$ndk_version" >&2
    exit 1
fi
export PATH="$toolchain:$PATH"

revision=edb0d9db6731067ec50ce619ff372b463bc4dd5d
cache="$root/.assets-cache/stockfish/android-inputs"
mkdir -p "$cache"
scratch="$(mktemp -d "$cache/build.XXXXXXXX")"
trap 'rm -rf -- "$scratch"' EXIT

download_verified() {
    local filename="$1" checksum="$2" url="$3"
    if ! printf '%s  %s\n' "$checksum" "$cache/$filename" | shasum -a 256 --check --status 2>/dev/null; then
        curl --fail --location --retry 2 --connect-timeout 10 --max-time 480 \
            --output "$scratch/$filename" "$url"
        printf '%s  %s\n' "$checksum" "$scratch/$filename" | shasum -a 256 --check -
        mv -f -- "$scratch/$filename" "$cache/$filename"
    fi
}

archive="Stockfish-$revision.tar.gz"
network=nn-1a298aa575a0.nnue
download_verified "$archive" 4fc20699a5ecf7883b036ce180020f5e57979623ad719fd2a52839209521581b \
    "https://codeload.github.com/official-stockfish/Stockfish/tar.gz/$revision"
download_verified "$network" 1a298aa575a085434d29027978dc36867fe9c5bcea9376654b7a8eba1e52dfc2 \
    "https://tests.stockfishchess.org/api/nn/$network"

build_abi() {
    local abi="$1" architecture="$2" compiler="$3"
    local source_dir="$scratch/$abi"
    mkdir -p "$source_dir" "$scratch/jniLibs/$abi"
    tar -xzf "$cache/$archive" --strip-components=1 -C "$source_dir"
    ln "$cache/$network" "$source_dir/src/$network"
    make -C "$source_dir/src" -j"$jobs" build ARCH="$architecture" COMP=ndk COMPCXX="$compiler" \
        EXTRALDFLAGS="-static -Wl,-z,max-page-size=16384 -Wl,-z,common-page-size=16384"
    llvm-strip --strip-all "$source_dir/src/stockfish"
    install -m 755 "$source_dir/src/stockfish" "$scratch/jniLibs/$abi/libstockfish.so"
}

build_abi arm64-v8a arm64-universal aarch64-linux-android26-clang++
build_abi armeabi-v7a armv7-neon armv7a-linux-androideabi26-clang++
python3 "$root/qa/check_stockfish_elf.py" --directory "$scratch/jniLibs"

for abi in arm64-v8a armeabi-v7a; do
    destination="$root/core/engine/src/main/jniLibs/$abi"
    mkdir -p "$destination"
    mv -f -- "$scratch/jniLibs/$abi/libstockfish.so" "$destination/libstockfish.so"
done
