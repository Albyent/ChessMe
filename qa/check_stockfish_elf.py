"""Verify Stockfish and other packaged native binaries for Android's 16 KiB pages."""

import argparse
import os
from pathlib import Path, PurePosixPath
import struct
import sys
from zipfile import ZIP_DEFLATED, ZIP_STORED, ZipFile

PAGE_SIZE = 16384
# Each tuple contains the ELF class and e_machine for the Android ABI.
ANDROID_ABIS = {
    "arm64-v8a": (2, 183),
    "armeabi-v7a": (1, 40),
    "x86_64": (2, 62),
    "x86": (1, 3),
}
ENGINE_ABIS = {"armeabi-v7a", "arm64-v8a"}


def inspect_elf(stream, abi, size, engine):
    header = stream.read(64)
    elf_class, machine = ANDROID_ABIS[abi]
    if len(header) < 64 or header[:6] != b"\x7fELF" + bytes((elf_class, 1)):
        raise ValueError(f"expected little-endian ELF for {abi}")
    elf_type, actual_machine = struct.unpack_from("<HH", header, 16)
    if actual_machine != machine or elf_type not in (2, 3):
        raise ValueError(f"unexpected ELF type or architecture for {abi}")
    if elf_class == 2:
        table_offset = struct.unpack_from("<Q", header, 32)[0]
        entry_size, entry_count = struct.unpack_from("<HH", header, 54)
        program_header = struct.Struct("<IIQQQQQQ")
    else:
        table_offset = struct.unpack_from("<I", header, 28)[0]
        entry_size, entry_count = struct.unpack_from("<HH", header, 42)
        program_header = struct.Struct("<IIIIIIII")
    if entry_size != program_header.size or not entry_count or table_offset + entry_size * entry_count > size:
        raise ValueError("invalid program headers")
    stream.seek(table_offset)
    alignments = []
    executable = False
    for _ in range(entry_count):
        data = program_header.unpack(stream.read(entry_size))
        if elf_class == 2:
            kind, flags, offset, address, _, file_size, memory_size, align = data
        else:
            kind, offset, address, _, file_size, memory_size, flags, align = data
        if engine and kind == 3:  # PT_INTERP
            raise ValueError("the Stockfish executable must be self-contained")
        if kind != 1:  # PT_LOAD
            continue
        if offset + file_size > size or memory_size < file_size:
            raise ValueError("invalid load segment extent")
        if engine or elf_class == 2:
            if align < PAGE_SIZE or align & (align - 1) or (address - offset) % PAGE_SIZE:
                raise ValueError(f"load segment at 0x{offset:x} is not 16 KiB aligned (p_align 0x{align:x})")
        alignments.append(align)
        executable |= bool(flags & 1)
    if not alignments or not executable:
        raise ValueError("ELF has no executable load segment")
    return min(alignments)


def verify_directory(directory):
    for abi in sorted(ENGINE_ABIS):
        binary = directory / abi / "libstockfish.so"
        if not binary.is_file() or not os.access(binary, os.X_OK):
            raise ValueError(f"missing executable {binary}. Run ./scripts/fetch_stockfish.sh")
        try:
            with binary.open("rb") as stream:
                alignment = inspect_elf(stream, abi, binary.stat().st_size, engine=True)
        except (ValueError, struct.error) as error:
            raise ValueError(f"{binary}: {error}. Rebuild with ./scripts/fetch_stockfish.sh") from error
        print(f"{abi}/libstockfish.so: minimum PT_LOAD alignment {alignment} bytes")


def verify_apk(apk):
    engine_abis = set()
    with ZipFile(apk) as package, apk.open("rb") as payload:
        for entry in package.infolist():
            parts = PurePosixPath(entry.filename).parts
            if len(parts) != 3 or parts[0] != "lib" or not parts[-1].endswith(".so"):
                continue
            _, abi, name = parts
            engine = name == "libstockfish.so"
            if engine:
                if entry.compress_type != ZIP_DEFLATED:
                    raise ValueError(f"{entry.filename} must be extracted for process launch")
                engine_abis.add(abi)
            try:
                with package.open(entry) as stream:
                    alignment = inspect_elf(stream, abi, entry.file_size, engine)
                if entry.compress_type == ZIP_STORED and ANDROID_ABIS[abi][0] == 2:
                    # The local header is 30 bytes plus variable filename and extra field data.
                    payload.seek(entry.header_offset + 26)
                    name_size, extra_size = struct.unpack("<HH", payload.read(4))
                    if (entry.header_offset + 30 + name_size + extra_size) % PAGE_SIZE:
                        raise ValueError("uncompressed ZIP payload is not 16 KiB aligned")
            except (ValueError, struct.error, KeyError) as error:
                raise ValueError(f"{entry.filename}: {error}") from error
            print(f"{entry.filename}: minimum PT_LOAD alignment {alignment} bytes")
    if not ENGINE_ABIS <= engine_abis:
        raise ValueError("the APK must include both supported ARM Stockfish binaries")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    inputs = parser.add_mutually_exclusive_group(required=True)
    inputs.add_argument("--directory", type=Path)
    inputs.add_argument("--apk", type=Path)
    args = parser.parse_args()
    try:
        if args.apk:
            verify_apk(args.apk)
        else:
            verify_directory(args.directory)
    except (ValueError, OSError) as error:
        sys.exit(str(error))


if __name__ == "__main__":
    main()
