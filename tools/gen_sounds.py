#!/usr/bin/env python3
"""
EmptyJar sound synthesis — pure stdlib (wave, math, random, struct).

Generates 44.1 kHz, 16-bit, mono WAVs into app/src/main/res/raw/:

  paper_rustle.wav  ~0.35s  filtered noise bursts, amplitude envelope
  glass_tap.wav     ~0.25s  sine partials 2093/3136/4186 Hz, exp decay + click
  paper_thud.wav    ~0.12s  lowpassed noise burst + 180 Hz body
  lid_open.wav      ~0.30s  click + rising slide noise
  lid_close.wav     ~0.30s  slide down + clunk
  unfold.wav        ~0.50s  paper sweep, time-varying bandpass approx
  shatter.wav       ~0.80s  burst of short high partials + noise (break ceremony)
  slip_drop.wav     ~0.20s  soft whoosh + tick

Run:  python3 tools/gen_sounds.py [output_dir]
Deterministic: every sound uses its own fixed seed.
"""

import math
import os
import random
import struct
import sys
import wave

SR = 44100  # sample rate, Hz


# --------------------------------------------------------------------------
# Small DSP helpers (all sample buffers are lists of floats in [-1, 1])
# --------------------------------------------------------------------------

def n_samples(seconds):
    return int(round(seconds * SR))


def silence(seconds):
    return [0.0] * n_samples(seconds)


def add_into(dst, src, start_s=0.0, gain=1.0):
    """Mix src into dst starting at start_s seconds."""
    start = n_samples(start_s)
    for i, s in enumerate(src):
        j = start + i
        if 0 <= j < len(dst):
            dst[j] += s * gain
    return dst


def normalize(samples, peak=0.9):
    m = max((abs(s) for s in samples), default=0.0)
    if m <= 1e-9:
        return samples
    g = peak / m
    return [s * g for s in samples]


def fade(samples, fade_in_s=0.003, fade_out_s=0.01):
    """Short raised-cosine fades so nothing clicks at the edges."""
    out = list(samples)
    fi = min(n_samples(fade_in_s), len(out))
    fo = min(n_samples(fade_out_s), len(out))
    for i in range(fi):
        out[i] *= 0.5 - 0.5 * math.cos(math.pi * i / max(fi, 1))
    for i in range(fo):
        idx = len(out) - 1 - i
        out[idx] *= 0.5 - 0.5 * math.cos(math.pi * i / max(fo, 1))
    return out


def _lp_coeff(cutoff_hz):
    cutoff_hz = max(20.0, min(cutoff_hz, SR * 0.45))
    return 1.0 - math.exp(-2.0 * math.pi * cutoff_hz / SR)


def lowpass(samples, cutoff_hz):
    a = _lp_coeff(cutoff_hz)
    out = []
    y = 0.0
    for x in samples:
        y += a * (x - y)
        out.append(y)
    return out


def highpass(samples, cutoff_hz):
    lp = lowpass(samples, cutoff_hz)
    return [x - y for x, y in zip(samples, lp)]


def bandpass(samples, lo_hz, hi_hz):
    return highpass(lowpass(samples, hi_hz), lo_hz)


def noise(seconds, rng):
    return [rng.uniform(-1.0, 1.0) for _ in range(n_samples(seconds))]


def sine(freq, seconds, phase=0.0):
    return [math.sin(phase + 2.0 * math.pi * freq * i / SR)
            for i in range(n_samples(seconds))]


def exp_decay_env(seconds, tau_s, attack_s=0.002):
    """Attack then exponential decay with time constant tau."""
    out = []
    atk = max(n_samples(attack_s), 1)
    for i in range(n_samples(seconds)):
        t = i / SR
        env = math.exp(-t / tau_s)
        if i < atk:
            env *= i / atk
        out.append(env)
    return out


def apply_env(samples, env):
    return [s * e for s, e in zip(samples, env)]


def partial(freq, seconds, tau_s, gain=1.0):
    return apply_env(sine(freq, seconds), exp_decay_env(seconds, tau_s)) \
        if gain == 1.0 else [s * gain for s in
                             apply_env(sine(freq, seconds),
                                       exp_decay_env(seconds, tau_s))]


def sweep_bandpass_noise(seconds, rng, lo_start, lo_end, hi_start, hi_end,
                         env_fn):
    """
    Noise through a time-varying bandpass (one-pole LP then HP with
    per-sample coefficients). env_fn(t01) returns the amplitude envelope
    for normalised time t01 in [0, 1].
    """
    total = n_samples(seconds)
    out = []
    lp_y = 0.0   # lowpass state
    hp_lp_y = 0.0  # lowpass state inside the highpass
    for i in range(total):
        t01 = i / max(total - 1, 1)
        # Ease the sweep so it lingers at the ends a little.
        e = t01 * t01 * (3.0 - 2.0 * t01)
        hi = hi_start + (hi_end - hi_start) * e
        lo = lo_start + (lo_end - lo_start) * e
        x = rng.uniform(-1.0, 1.0)
        lp_y += _lp_coeff(hi) * (x - lp_y)
        hp_lp_y += _lp_coeff(lo) * (lp_y - hp_lp_y)
        out.append((lp_y - hp_lp_y) * env_fn(t01))
    return out


# --------------------------------------------------------------------------
# The eight sounds
# --------------------------------------------------------------------------

def paper_rustle():
    rng = random.Random(101)
    out = silence(0.35)
    # Several short crinkle bursts at irregular times.
    t = 0.01
    while t < 0.30:
        dur = rng.uniform(0.03, 0.07)
        burst = bandpass(noise(dur, rng), 1400, 6500)
        env = []
        atk = n_samples(0.005)
        for i in range(len(burst)):
            e = math.exp(-(i / SR) / rng.uniform(0.012, 0.03)) \
                if i >= atk else i / atk
            env.append(e)
        add_into(out, apply_env(burst, env), t, gain=rng.uniform(0.5, 1.0))
        t += rng.uniform(0.03, 0.07)
    return fade(normalize(out, 0.85), 0.005, 0.03)


def glass_tap():
    rng = random.Random(202)
    dur = 0.25
    out = silence(dur)
    add_into(out, partial(2093, dur, 0.070, 1.0))
    add_into(out, partial(3136, dur, 0.050, 0.55))
    add_into(out, partial(4186, dur, 0.035, 0.32))
    add_into(out, partial(6279, dur, 0.018, 0.10))
    click = apply_env(highpass(noise(0.01, rng), 2500),
                      exp_decay_env(0.01, 0.002, attack_s=0.0005))
    add_into(out, click, 0.0, gain=0.5)
    return fade(normalize(out, 0.9), 0.001, 0.02)


def paper_thud():
    rng = random.Random(303)
    dur = 0.12
    out = silence(dur)
    body = apply_env(lowpass(noise(dur, rng), 420), exp_decay_env(dur, 0.028))
    add_into(out, body, gain=1.2)
    add_into(out, partial(180, dur, 0.035, 0.9))
    add_into(out, partial(92, dur, 0.045, 0.5))
    return fade(normalize(out, 0.92), 0.002, 0.015)


def lid_open():
    rng = random.Random(404)
    dur = 0.30
    out = silence(dur)
    # Initial click.
    click = apply_env(highpass(noise(0.015, rng), 1800),
                      exp_decay_env(0.015, 0.003, attack_s=0.0005))
    add_into(out, click, gain=0.9)
    add_into(out, partial(1250, 0.05, 0.012, 0.35))
    # Rising slide: bandpass sweeps up, envelope swells then settles.
    def env(t01):
        swell = math.sin(math.pi * min(t01 * 1.15, 1.0)) ** 1.5
        return 0.25 + 0.75 * swell
    slide = sweep_bandpass_noise(0.24, rng, 350, 1100, 900, 3600, env)
    add_into(out, slide, 0.03, gain=0.9)
    # Faint glass ring as the lid clears the rim.
    add_into(out, partial(2093, 0.10, 0.04, 0.12), 0.22)
    return normalize(fade(out, 0.002, 0.025), 0.9)


def lid_close():
    rng = random.Random(505)
    dur = 0.30
    out = silence(dur)
    # Slide down.
    def env(t01):
        return 0.35 + 0.65 * math.sin(math.pi * t01) ** 1.2
    slide = sweep_bandpass_noise(0.19, rng, 1000, 300, 3400, 800, env)
    add_into(out, slide, 0.0, gain=0.85)
    # Clunk at the end of the slide.
    clunk = apply_env(lowpass(noise(0.10, rng), 500),
                      exp_decay_env(0.10, 0.03))
    add_into(out, clunk, 0.185, gain=1.2)
    add_into(out, partial(145, 0.11, 0.04, 0.9), 0.185)
    add_into(out, partial(2093, 0.08, 0.03, 0.15), 0.185)
    add_into(out, partial(3136, 0.06, 0.02, 0.08), 0.185)
    return fade(normalize(out, 0.92), 0.004, 0.02)


def unfold():
    rng = random.Random(606)
    dur = 0.50
    # Bandpass centre sweeps up then back down (paper opening out),
    # envelope: soft attack, wobbling sustain, gentle release.
    def env(t01):
        attack = min(t01 / 0.16, 1.0)
        release = min((1.0 - t01) / 0.25, 1.0)
        wobble = 0.82 + 0.18 * math.sin(2.0 * math.pi * 6.5 * t01 * dur * 2)
        return attack * release * wobble
    total = n_samples(dur)
    out = []
    lp_y = 0.0
    hp_lp_y = 0.0
    for i in range(total):
        t01 = i / max(total - 1, 1)
        centre = 650 + 1900 * math.sin(math.pi * t01) ** 1.3  # 650→2550→650
        hi = centre * 1.9
        lo = centre * 0.45
        x = rng.uniform(-1.0, 1.0)
        lp_y += _lp_coeff(hi) * (x - lp_y)
        hp_lp_y += _lp_coeff(lo) * (lp_y - hp_lp_y)
        out.append((lp_y - hp_lp_y) * env(t01))
    # A few micro-crinkles on top.
    for t in (0.08, 0.21, 0.33, 0.42):
        crinkle = apply_env(bandpass(noise(0.03, rng), 1800, 7000),
                            exp_decay_env(0.03, 0.01))
        add_into(out, crinkle, t, gain=0.5)
    return fade(normalize(out, 0.88), 0.01, 0.04)


def shatter():
    rng = random.Random(707)
    dur = 0.80
    out = silence(dur)
    # Initial crash: bright noise burst + low body.
    crash = apply_env(highpass(noise(0.30, rng), 1600),
                      exp_decay_env(0.30, 0.09))
    add_into(out, crash, gain=1.1)
    add_into(out, partial(118, 0.25, 0.07, 0.7))
    add_into(out, partial(2093, dur, 0.25, 0.25))
    add_into(out, partial(3136, dur, 0.18, 0.15))
    # Many short high partials ("shards"), denser early, sparser later.
    for _ in range(46):
        t = (rng.random() ** 1.6) * 0.65
        freq = rng.uniform(1900, 9200)
        tau = rng.uniform(0.008, 0.05)
        gain = rng.uniform(0.08, 0.4) * (1.0 - 0.6 * t / dur)
        add_into(out, partial(freq, 0.18, tau, gain), t)
    # Secondary tinkle clusters.
    for base_t in (0.22, 0.45):
        for _ in range(7):
            t = base_t + rng.uniform(0, 0.08)
            add_into(out, partial(rng.uniform(2600, 7800), 0.12,
                                  rng.uniform(0.01, 0.03),
                                  rng.uniform(0.06, 0.18)), t)
    return fade(normalize(out, 0.95), 0.001, 0.06)


def slip_drop():
    rng = random.Random(808)
    dur = 0.20
    out = silence(dur)
    # Soft whoosh sweeping down.
    def env(t01):
        return math.sin(math.pi * t01) ** 1.4
    whoosh = sweep_bandpass_noise(0.16, rng, 700, 260, 3200, 850, env)
    add_into(out, whoosh, 0.0, gain=0.8)
    # Landing tick.
    add_into(out, partial(2480, 0.05, 0.012, 0.4), 0.155)
    tick = apply_env(highpass(noise(0.008, rng), 2200),
                     exp_decay_env(0.008, 0.0018, attack_s=0.0004))
    add_into(out, tick, 0.155, gain=0.5)
    add_into(out, partial(180, 0.05, 0.015, 0.25), 0.155)
    return fade(normalize(out, 0.85), 0.004, 0.015)


SOUNDS = {
    "paper_rustle": paper_rustle,
    "glass_tap": glass_tap,
    "paper_thud": paper_thud,
    "lid_open": lid_open,
    "lid_close": lid_close,
    "unfold": unfold,
    "shatter": shatter,
    "slip_drop": slip_drop,
}


def write_wav(path, samples):
    frames = b"".join(
        struct.pack("<h", int(max(-1.0, min(1.0, s)) * 32767))
        for s in samples
    )
    with wave.open(path, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)  # 16-bit
        w.setframerate(SR)
        w.writeframes(frames)


def main():
    if len(sys.argv) > 1:
        out_dir = sys.argv[1]
    else:
        repo_root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
        out_dir = os.path.join(repo_root, "app", "src", "main", "res", "raw")
    os.makedirs(out_dir, exist_ok=True)

    total_bytes = 0
    for name, fn in SOUNDS.items():
        samples = fn()
        path = os.path.join(out_dir, name + ".wav")
        write_wav(path, samples)
        size = os.path.getsize(path)
        total_bytes += size
        print(f"{name}.wav  {len(samples) / SR:.3f}s  {size} bytes")
    print(f"total {total_bytes} bytes ({total_bytes / 1024:.1f} KiB) "
          f"in {out_dir}")


if __name__ == "__main__":
    main()
