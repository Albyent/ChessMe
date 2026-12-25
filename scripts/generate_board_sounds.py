#!/usr/bin/env python3
"""
Physical-modeling acoustic chess board sound generator for ChessMe (100% offline).
Generates 24 studio-grade 44.1 kHz 16-bit PCM WAV files across 4 distinct Sound Packs:
  1. Classic Wood   (sfx_wood_*)   - Weighted hardwood Staunton on hollow oak/walnut board
  2. Stone & Marble (sfx_marble_*) - Crisp polished stone/ceramic piece clack
  3. Modern Crisp   (sfx_crisp_*)  - Tight, punchy tournament-club tactile click-thud
  4. Soft Felt      (sfx_felt_*)   - Warm, muted plush-felt thud for quiet/late-night play

Events per pack: move, capture, castle, check, gameover, error.
"""

import math
import os
import random
import struct
import wave

SR = 44100
OUT_DIR = "/home/albyent/Projects/ChessMe/core/designsystem/src/main/res/raw"
os.makedirs(OUT_DIR, exist_ok=True)


class Biquad:
    """Second-order IIR biquad filter (RBJ Audio EQ Cookbook)."""
    def __init__(self, b0, b1, b2, a0, a1, a2):
        self.b0 = b0 / a0
        self.b1 = b1 / a0
        self.b2 = b2 / a0
        self.a1 = a1 / a0
        self.a2 = a2 / a0
        self.x1 = self.x2 = self.y1 = self.y2 = 0.0

    @classmethod
    def bandpass(cls, freq, q):
        w0 = 2.0 * math.pi * freq / SR
        alpha = math.sin(w0) / (2.0 * q)
        return cls(alpha, 0.0, -alpha, 1.0 + alpha, -2.0 * math.cos(w0), 1.0 - alpha)

    @classmethod
    def lowpass(cls, freq, q=0.707):
        w0 = 2.0 * math.pi * freq / SR
        c = math.cos(w0)
        alpha = math.sin(w0) / (2.0 * q)
        return cls((1.0 - c) / 2.0, 1.0 - c, (1.0 - c) / 2.0, 1.0 + alpha, -2.0 * c, 1.0 - alpha)

    @classmethod
    def highpass(cls, freq, q=0.707):
        w0 = 2.0 * math.pi * freq / SR
        c = math.cos(w0)
        alpha = math.sin(w0) / (2.0 * q)
        return cls((1.0 + c) / 2.0, -(1.0 + c), (1.0 + c) / 2.0, 1.0 + alpha, -2.0 * c, 1.0 - alpha)

    def process(self, x):
        y = self.b0 * x + self.b1 * self.x1 + self.b2 * self.x2 - self.a1 * self.y1 - self.a2 * self.y2
        self.x2, self.x1 = self.x1, x
        self.y2, self.y1 = self.y1, y
        return y


def add_strike(buf, start_sec, modes, noise_bands, gain=1.0, seed=42, pitch_scale=1.0, settle_delay_ms=None, settle_gain=0.14):
    """
    Synthesizes one realistic physical percussion impact:
      - Filtered broadband impact noise burst (the wooden/stone contact transient)
      - Damped inharmonic cavity & body modal resonators (the hollow board + piece resonance)
      - Optional tiny micro-bounce settle tap (real weighted pieces settle ~15ms after landing)
    """
    rng = random.Random(seed)
    start_idx = int(start_sec * SR)
    n_total = len(buf)

    # 1. Filtered impact transient noise (1.5ms - 14ms)
    transient_len = min(int(0.032 * SR), n_total - start_idx)
    if transient_len > 0:
        for center_f, q, decay_s, amp in noise_bands:
            bp = Biquad.bandpass(min(center_f * pitch_scale, SR * 0.45), q)
            for i in range(transient_len):
                t = i / SR
                # Fast attack (0.4ms) + sharp exponential decay
                attack = min(1.0, t / 0.00045)
                env = attack * math.exp(-t / decay_s)
                raw = rng.uniform(-1.0, 1.0)
                val = bp.process(raw) * env * amp * gain
                buf[start_idx + i] += val

    # 2. Damped physical modal resonators (board cavity + piece body)
    # Each mode: (freq_hz, decay_sec, amp, pitch_drop_ratio)
    max_mode_s = max(m[1] for m in modes) * 6.0 if modes else 0.05
    mode_len = min(int(max_mode_s * SR), n_total - start_idx)
    if mode_len > 0:
        for f0, decay_s, amp, drop in modes:
            f = f0 * pitch_scale
            phase = rng.uniform(0.0, 0.25)  # slight natural phase offset
            for i in range(mode_len):
                t = i / SR
                attack = min(1.0, t / 0.0008)
                env = attack * math.exp(-t / decay_s)
                # Subtle pitch bend on impact (physical membrane/wood flex)
                f_inst = f * (1.0 + drop * math.exp(-t / 0.005))
                phase += 2.0 * math.pi * f_inst / SR
                buf[start_idx + i] += math.sin(phase) * env * amp * gain

    # 3. Optional subtle felt/wood settle micro-bounce
    if settle_delay_ms is not None:
        add_strike(
            buf,
            start_sec + settle_delay_ms / 1000.0,
            modes=[(f * 1.06, d * 0.55, a, 0.02) for (f, d, a, _) in modes],
            noise_bands=[(f * 0.9, q, d * 0.6, a) for (f, q, d, a) in noise_bands],
            gain=gain * settle_gain,
            seed=seed + 99,
            pitch_scale=pitch_scale,
            settle_delay_ms=None,
        )


def add_wood_chime(buf, start_sec, freqs, decay_s=0.075, gain=0.22):
    """Warm acoustic rosewood marimba/woodblock harmonic accent (never electronic beep)."""
    start_idx = int(start_sec * SR)
    dur = min(int(decay_s * 6.5 * SR), len(buf) - start_idx)
    if dur <= 0:
        return
    for f_idx, f in enumerate(freqs):
        w = 1.0 / (1.0 + 0.35 * f_idx)
        for i in range(dur):
            t = i / SR
            attack = min(1.0, t / 0.0025)
            # Marimba-like fundamental + 4th harmonic (2x octave) decaying faster
            env1 = attack * math.exp(-t / decay_s)
            env2 = attack * math.exp(-t / (decay_s * 0.25))
            val = (math.sin(2.0 * math.pi * f * t) * env1 + 0.22 * math.sin(2.0 * math.pi * f * 3.98 * t) * env2)
            buf[start_idx + i] += val * gain * w


def finalize_and_write(path, buf, target_peak=0.84, lp_freq=None):
    # Remove tiny DC offset + optional warm mastering lowpass + gentle soft-clipper
    hp = Biquad.highpass(32.0, 0.707)
    lp = Biquad.lowpass(lp_freq, 0.75) if lp_freq else None
    out = []
    for x in buf:
        y = hp.process(x)
        if lp is not None:
            y = lp.process(y)
        out.append(y)

    # Fade out last 8ms cleanly to avoid clicks
    fade_n = min(int(0.008 * SR), len(out))
    for i in range(fade_n):
        out[len(out) - 1 - i] *= i / float(fade_n)

    peak = max((abs(v) for v in out), default=1.0) or 1.0
    scale = target_peak / peak

    pcm = bytearray()
    for v in out:
        s = math.tanh(v * scale * 1.08) / math.tanh(1.08)  # warm analog-style saturation
        iv = max(-32767, min(32767, int(round(s * 32767.0))))
        pcm.extend(struct.pack("<h", iv))

    with wave.open(path, "wb") as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)
        wf.setframerate(SR)
        wf.writeframes(pcm)


# Acoustic material profiles: (body_modes, transient_noise_bands, master_lp_hz, settle_ms)
PACKS = {
    # 1. CLASSIC WOOD — Warm hollow oak/walnut chessboard + heavy lacquered boxwood Staunton pieces
    "wood": {
        "modes": [
            (158.0, 0.036, 0.65, 0.14),   # Warm hollow wooden board cabinet thump
            (295.0, 0.024, 0.52, 0.10),   # Lower wood panel resonance
            (545.0, 0.015, 0.40, 0.06),   # Mid hardwood body
            (1080.0, 0.008, 0.34, 0.04),  # Boxwood piece click-wood
            (1890.0, 0.0045, 0.24, 0.02), # Crisp lacquered wood contact
        ],
        "noise": [
            (1250.0, 1.4, 0.0038, 1.15),  # Dry wooden knock transient
            (2600.0, 1.8, 0.0020, 0.72),  # Wood surface snap
            (420.0, 1.2, 0.0065, 0.85),   # Hollow board impulse
        ],
        "lp": 7200.0,
        "settle_ms": 17.0,
        "peak_move": 0.82,
    },
    # 2. STONE & MARBLE — Heavy weighted stone/marble board with crisp mineral clack
    "marble": {
        "modes": [
            (240.0, 0.022, 0.38, 0.05),
            (680.0, 0.014, 0.34, 0.03),
            (1640.0, 0.011, 0.48, 0.02),
            (2980.0, 0.0075, 0.44, 0.01),
            (4550.0, 0.0045, 0.28, 0.01),
        ],
        "noise": [
            (2400.0, 2.2, 0.0028, 1.35),
            (4400.0, 2.5, 0.0018, 1.05),
            (920.0, 1.5, 0.0045, 0.55),
        ],
        "lp": 11500.0,
        "settle_ms": 13.0,
        "peak_move": 0.78,
    },
    # 3. MODERN CRISP — Tight, snappy club/Lichess tactile tap
    "crisp": {
        "modes": [
            (195.0, 0.018, 0.62, 0.12),
            (410.0, 0.012, 0.46, 0.08),
            (960.0, 0.007, 0.36, 0.04),
            (2150.0, 0.0035, 0.26, 0.02),
        ],
        "noise": [
            (1800.0, 1.6, 0.0024, 1.20),
            (3400.0, 2.0, 0.0014, 0.65),
        ],
        "lp": 8500.0,
        "settle_ms": None,
        "peak_move": 0.80,
    },
    # 4. SOFT FELT — Cushioned plush felt-base wood thud (zero high-frequency harshness)
    "felt": {
        "modes": [
            (132.0, 0.042, 0.78, 0.16),
            (245.0, 0.028, 0.54, 0.10),
            (460.0, 0.016, 0.28, 0.05),
            (820.0, 0.008, 0.14, 0.02),
        ],
        "noise": [
            (620.0, 1.1, 0.0065, 0.95),
            (1350.0, 1.3, 0.0035, 0.35),
        ],
        "lp": 3200.0,
        "settle_ms": 19.0,
        "peak_move": 0.74,
    },
}


def build_pack(name, cfg):
    modes = cfg["modes"]
    noise = cfg["noise"]
    lp = cfg["lp"]
    settle = cfg["settle_ms"]

    # 1. MOVE — single decisive piece placement
    b = [0.0] * int(0.14 * SR)
    add_strike(b, 0.002, modes, noise, gain=1.0, seed=101, pitch_scale=1.0, settle_delay_ms=settle, settle_gain=0.13)
    finalize_and_write(os.path.join(OUT_DIR, f"sfx_{name}_move.wav"), b, target_peak=cfg["peak_move"], lp_freq=lp)

    # 2. CAPTURE — two-stage impact: piece knocking target piece aside + heavier authoritative slam
    b = [0.0] * int(0.19 * SR)
    add_strike(b, 0.002, modes, noise, gain=0.68, seed=202, pitch_scale=1.24, settle_delay_ms=None)
    add_strike(b, 0.026, modes, noise, gain=1.18, seed=203, pitch_scale=0.86, settle_delay_ms=settle, settle_gain=0.16)
    finalize_and_write(os.path.join(OUT_DIR, f"sfx_{name}_capture.wav"), b, target_peak=min(0.92, cfg["peak_move"] + 0.08), lp_freq=lp)

    # 3. CASTLE — authentic double placement (King lands, then Rook swings over and lands)
    b = [0.0] * int(0.26 * SR)
    add_strike(b, 0.002, modes, noise, gain=0.95, seed=301, pitch_scale=0.94, settle_delay_ms=settle, settle_gain=0.10)
    add_strike(b, 0.102, modes, noise, gain=0.92, seed=302, pitch_scale=1.12, settle_delay_ms=settle, settle_gain=0.12)
    finalize_and_write(os.path.join(OUT_DIR, f"sfx_{name}_castle.wav"), b, target_peak=cfg["peak_move"], lp_freq=lp)

    # 4. CHECK — sharp forceful piece strike + subtle warm rosewood alert overtone
    b = [0.0] * int(0.24 * SR)
    add_strike(b, 0.002, modes, noise, gain=1.05, seed=401, pitch_scale=1.08, settle_delay_ms=settle, settle_gain=0.11)
    add_wood_chime(b, 0.006, [587.33, 880.0], decay_s=0.055, gain=0.22)  # D5 + A5 warm acoustic fifth
    finalize_and_write(os.path.join(OUT_DIR, f"sfx_{name}_check.wav"), b, target_peak=min(0.88, cfg["peak_move"] + 0.05), lp_freq=lp)

    # 5. GAME OVER — firm final placement + warm acoustic marimba resolution
    b = [0.0] * int(0.42 * SR)
    add_strike(b, 0.002, modes, noise, gain=0.90, seed=501, pitch_scale=0.96, settle_delay_ms=None)
    add_wood_chime(b, 0.018, [392.00], decay_s=0.09, gain=0.24)         # G4
    add_wood_chime(b, 0.095, [493.88, 587.33], decay_s=0.12, gain=0.26) # B4 + D5
    finalize_and_write(os.path.join(OUT_DIR, f"sfx_{name}_gameover.wav"), b, target_peak=0.80, lp_freq=lp)

    # 6. ERROR — soft muted double low wood knock (gentle tactile cue, never harsh buzzer)
    b = [0.0] * int(0.21 * SR)
    add_strike(b, 0.002, modes, noise, gain=0.65, seed=601, pitch_scale=0.72, settle_delay_ms=None)
    add_strike(b, 0.072, modes, noise, gain=0.52, seed=602, pitch_scale=0.62, settle_delay_ms=None)
    finalize_and_write(os.path.join(OUT_DIR, f"sfx_{name}_error.wav"), b, target_peak=0.64, lp_freq=min(lp, 2600.0))


if __name__ == "__main__":
    for pack_name, cfg in PACKS.items():
        build_pack(pack_name, cfg)
    files = sorted(f for f in os.listdir(OUT_DIR) if f.startswith("sfx_") and f.endswith(".wav"))
    total_kb = sum(os.path.getsize(os.path.join(OUT_DIR, f)) for f in files) / 1024.0
    print(f"Generated {len(files)} acoustic board WAV files ({total_kb:.1f} KB total) in {OUT_DIR}")
