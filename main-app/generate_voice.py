"""Generate Pacemaker's offline timer announcements with macOS speech synthesis."""
from pathlib import Path
import subprocess
import tempfile
import wave

output = Path(__file__).parent / "app/src/main/assets/voice"
output.mkdir(parents=True, exist_ok=True)
clips = {"time": "Elapsed time", "suffix": "minutes"}
for unit in ("hundred", "thousand", "million", "billion", "trillion"):
    clips[unit] = unit
for number in range(1, 100):
    clips[f"n{number}"] = str(number)
    clips[f"m{number}"] = "1 minute" if number == 1 else f"{number} minutes"

with tempfile.TemporaryDirectory() as folder:
    audio = Path(folder) / "speech.wav"
    for name, phrase in clips.items():
        subprocess.run([
            "say", "-v", "Samantha", "-o", str(audio),
            "--file-format=WAVE", "--data-format=LEI16@22050", phrase
        ], check=True)
        with wave.open(str(audio)) as recording:
            if recording.getnchannels() != 1 or recording.getnframes() == 0:
                raise ValueError(f"Invalid audio for {phrase}")
            samples = recording.readframes(recording.getnframes())
        (output / f"{name}.pcm").write_bytes(samples)
        audio.unlink()
