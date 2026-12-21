"""Generate deterministic, project-owned experience textures and UI sounds.

No third-party image, audio or model asset is read. Every output is synthesized
from mathematical fields and oscillators under the project author's ownership.
"""

from __future__ import annotations

import math
import struct
import wave
from pathlib import Path

import numpy as np
from PIL import Image, ImageFilter


ROOT = Path(__file__).resolve().parents[1]
TEXTURE_DIR = ROOT / "app/src/main/assets/experience/textures"
AUDIO_DIR = ROOT / "app/src/main/assets/experience/audio"
LICENSE_DIR = ROOT / "app/src/main/assets/experience/licenses"
SIZE = 2048


def smooth_noise(seed: int, cells: int) -> np.ndarray:
    rng = np.random.default_rng(seed)
    raw = rng.random((cells, cells), dtype=np.float32)
    image = Image.fromarray(np.uint8(np.clip(raw, 0, 1) * 255), mode="L")
    image = image.resize((SIZE, SIZE), Image.Resampling.BICUBIC)
    image = image.filter(ImageFilter.GaussianBlur(radius=SIZE / max(cells, 1) * 0.42))
    return np.asarray(image, dtype=np.float32) / 255.0


def fbm(seed: int) -> np.ndarray:
    layers = []
    for index, (cells, weight) in enumerate(((8, 0.38), (18, 0.24), (48, 0.18), (120, 0.12), (300, 0.08))):
        layers.append(smooth_noise(seed + index * 97, cells) * weight)
    field = np.sum(layers, axis=0)
    return (field - field.min()) / max(float(field.max() - field.min()), 1e-6)


def blend(a: np.ndarray, b: np.ndarray, t: np.ndarray) -> np.ndarray:
    return a * (1.0 - t[..., None]) + b * t[..., None]


def make_texture(name: str, seed: int, top: tuple[int, int, int], mid: tuple[int, int, int], bottom: tuple[int, int, int], accent: tuple[int, int, int]) -> None:
    yy, xx = np.mgrid[0:SIZE, 0:SIZE].astype(np.float32)
    x = xx / (SIZE - 1)
    y = yy / (SIZE - 1)
    coarse = fbm(seed)
    fine = fbm(seed + 1001)
    warped = np.clip(coarse + 0.16 * np.sin((x * 7.4 + y * 2.1 + fine) * math.tau), 0, 1)
    vertical = np.clip(y * 0.72 + warped * 0.46, 0, 1)
    base = blend(
        np.array(top, dtype=np.float32) / 255.0,
        np.array(mid, dtype=np.float32) / 255.0,
        vertical,
    )
    base = blend(base, np.array(bottom, dtype=np.float32) / 255.0, np.clip(vertical * 1.18 - 0.16, 0, 1))
    glow = np.exp(-((x - 0.76) ** 2 + (y - 0.18) ** 2) / 0.075) * (0.42 + 0.28 * warped)
    ribbon = np.exp(-((y - 0.68 - 0.08 * np.sin(x * math.tau * 1.3)) ** 2) / 0.0055) * (0.18 + 0.25 * fine)
    color = base + np.array(accent, dtype=np.float32)[None, None, :] / 255.0 * (glow + ribbon)[..., None]
    ridge = np.sin((x * 8.2 + y * 5.4 + warped * 2.2) * math.tau) * 0.5 + 0.5
    color += np.array(accent, dtype=np.float32)[None, None, :] / 255.0 * (ridge ** 8)[..., None] * 0.055
    rng = np.random.default_rng(seed + 2011)
    grain = rng.normal(0, 0.016, (SIZE, SIZE, 1)).astype(np.float32)
    color = np.clip(color + grain, 0, 1)
    vignette = np.clip(1.08 - 0.48 * ((x - 0.5) ** 2 + (y - 0.5) ** 2) * 2.0, 0.52, 1.0)
    color *= vignette[..., None]
    image = Image.fromarray(np.uint8(color * 255), mode="RGB")
    path = TEXTURE_DIR / f"{name}.webp"
    image.save(path, format="WEBP", quality=84, method=6)
    print(f"texture {path.name}: {path.stat().st_size} bytes")


def write_sound(name: str, notes: list[tuple[float, float, float]], duration: float, seed: int) -> None:
    sample_rate = 48_000
    count = int(duration * sample_rate)
    timeline = np.arange(count, dtype=np.float32) / sample_rate
    rng = np.random.default_rng(seed)
    signal = np.zeros(count, dtype=np.float32)
    for start, frequency, gain in notes:
        local = np.maximum(timeline - start, 0)
        gate = (timeline >= start).astype(np.float32)
        attack = np.minimum(local / 0.018, 1.0)
        decay = np.exp(-local / max(duration - start, 0.08) * 5.2)
        env = gate * attack * decay
        signal += gain * env * (
            np.sin(math.tau * frequency * local)
            + 0.14 * np.sin(math.tau * frequency * 2.01 * local)
            + 0.035 * np.sin(math.tau * frequency * 3.01 * local)
        )
    signal += rng.normal(0, 0.0009, count)
    # One-pole low-pass and a short diffuse tail keep the cues soft instead of
    # sounding like raw oscillator beeps.
    smoothed = np.empty_like(signal)
    previous = 0.0
    for index, value in enumerate(signal):
        previous += 0.17 * (float(value) - previous)
        smoothed[index] = previous
    for delay_ms, amount in ((53, 0.13), (97, 0.08), (151, 0.04)):
        delay = int(delay_ms * sample_rate / 1000)
        smoothed[delay:] += smoothed[:-delay] * amount
    signal = np.tanh(smoothed * 0.90)
    peak = max(float(np.max(np.abs(signal))), 1e-6)
    signal = signal / peak * 0.52
    pcm = (signal * 32767).astype(np.int16)
    path = AUDIO_DIR / f"{name}.wav"
    with wave.open(str(path), "wb") as out:
        out.setnchannels(1)
        out.setsampwidth(2)
        out.setframerate(sample_rate)
        out.writeframes(pcm.tobytes())
    print(f"audio {path.name}: {path.stat().st_size} bytes")


def main() -> None:
    TEXTURE_DIR.mkdir(parents=True, exist_ok=True)
    AUDIO_DIR.mkdir(parents=True, exist_ok=True)
    LICENSE_DIR.mkdir(parents=True, exist_ok=True)
    textures = [
        ("paper_light", 11, (244, 235, 213), (205, 205, 186), (104, 133, 142), (236, 181, 95)),
        ("dusk_glass", 23, (63, 45, 92), (155, 91, 105), (33, 49, 72), (242, 174, 91)),
        ("ink_depth", 37, (7, 17, 34), (19, 40, 63), (2, 9, 20), (52, 214, 221)),
        ("crystal_cyan", 41, (8, 35, 48), (21, 105, 113), (4, 20, 34), (112, 244, 222)),
        ("aurora_veil", 59, (22, 19, 70), (36, 121, 120), (11, 18, 49), (178, 110, 255)),
        ("ember_signal", 71, (46, 22, 29), (126, 54, 45), (18, 22, 31), (255, 139, 93)),
        ("jade_mist", 83, (13, 42, 35), (56, 122, 91), (8, 25, 28), (126, 232, 176)),
        ("silver_tide", 97, (32, 43, 58), (113, 132, 148), (12, 21, 34), (181, 214, 235)),
        ("rose_quartz", 109, (63, 35, 50), (151, 91, 110), (24, 20, 35), (255, 170, 187)),
        ("solar_brass", 127, (54, 38, 22), (151, 108, 48), (25, 22, 20), (255, 206, 112)),
    ]
    for name, seed, top, mid, bottom, accent in textures:
        make_texture(name, seed, top, mid, bottom, accent)
    sounds = [
        ("ai_complete", [(0.0, 392.0, 0.24), (0.10, 523.25, 0.20), (0.20, 659.25, 0.14)], 0.62, 105),
        ("success", [(0.0, 440.0, 0.22), (0.12, 554.37, 0.18)], 0.44, 106),
        ("error", [(0.0, 329.63, 0.20), (0.10, 261.63, 0.18)], 0.34, 107),
    ]
    for args in sounds:
        write_sound(*args)
    (LICENSE_DIR / "EXPERIENCE_ASSETS.txt").write_text(
        "理砚体验资源说明\n"
        "================\n"
        "本目录的高分辨率 WebP 纹理与柔和提示音由 tools/generate_experience_assets.py 使用数学场、噪声、"
        "带限振荡器、低通滤波和短扩散尾音确定性生成，"
        "不读取或复制任何第三方图片、音频、模型或字体。生成源脚本随项目保留，可完全复现。\n"
        "纹理用于全局氛围材质；音效仅用于用户主动开启的 AI 完成和重要结果提示，版权随理砚原创代码执行。\n",
        encoding="utf-8",
    )


if __name__ == "__main__":
    main()
