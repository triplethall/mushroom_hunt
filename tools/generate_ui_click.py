"""Create distinct short UI clicks using only the Python standard library."""

from array import array
import math
from pathlib import Path
import random
import sys
import wave


SAMPLE_RATE = 44_100
AUDIO_DIR = Path(__file__).resolve().parents[1] / "assets" / "audio"


def write_sound(filename, duration, seed, profile):
    rng = random.Random(seed)
    frames = int(SAMPLE_RATE * duration)
    samples = array("h")

    for frame in range(frames):
        time = frame / SAMPLE_RATE
        if profile == "menu":
            snap = 0.12 * rng.uniform(-1.0, 1.0) * math.exp(-time / 0.003)
            body = (
                0.32 * math.sin(math.tau * 1_450 * time) * math.exp(-time / 0.012)
                + 0.20 * math.sin(math.tau * 760 * time) * math.exp(-time / 0.032)
                + 0.10 * math.sin(math.tau * 225 * time) * math.exp(-time / 0.045)
            )
        elif profile == "game":
            snap = 0.15 * rng.uniform(-1.0, 1.0) * math.exp(-time / 0.0025)
            body = (
                0.34 * math.sin(math.tau * 720 * time) * math.exp(-time / 0.018)
                + 0.22 * math.sin(math.tau * 330 * time) * math.exp(-time / 0.045)
                + 0.08 * math.sin(math.tau * 160 * time) * math.exp(-time / 0.060)
            )
        else:
            progress = time / duration
            start_frequency, end_frequency = 2_500.0, 1_450.0
            phase = math.tau * (
                start_frequency * time
                - 0.5 * (start_frequency - end_frequency) * time * progress
            )
            snap = 0.07 * rng.uniform(-1.0, 1.0) * math.exp(-time / 0.002)
            body = (
                0.30 * math.sin(phase) * math.exp(-time / 0.022)
                + 0.08 * math.sin(math.tau * 1_050 * time) * math.exp(-time / 0.030)
            )
        samples.append(max(-32_000, min(32_000, int((snap + body) * 30_000))))

    if sys.byteorder != "little":
        samples.byteswap()
    output = AUDIO_DIR / filename
    with wave.open(str(output), "wb") as wav:
        wav.setnchannels(1)
        wav.setsampwidth(2)
        wav.setframerate(SAMPLE_RATE)
        wav.writeframes(samples.tobytes())
    print(f"Created {output} ({output.stat().st_size:,} bytes)")


def main():
    AUDIO_DIR.mkdir(parents=True, exist_ok=True)
    write_sound("button_click_menu.wav", 0.095, 451, "menu")
    write_sound("button_click_game.wav", 0.11, 452, "game")
    write_sound("button_click_navigation.wav", 0.075, 453, "navigation")


if __name__ == "__main__":
    main()
