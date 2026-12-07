#!/usr/bin/env python3
"""Generate original 30-second synthesizer demos; no samples or game assets."""
import array
import math
import pathlib
import subprocess
import tempfile
import wave

OUT = pathlib.Path(__file__).resolve().parents[1] / 'app/src/main/assets/demo'
RATE = 24000
DURATION = 30
TAU = 2 * math.pi
DEMO = {
    'neon-drive': (120, [45, 48, 43, 41], [0, 7, 12, 7, 3, 7, 10, 7]),
    'after-hours': (96, [42, 38, 45, 40], [0, 3, 7, 10, 14, 10, 7, 3]),
    'coastline': (104, [48, 45, 41, 43], [0, 4, 7, 11, 12, 7, 4, 7]),
}

def hz(note):
    return 440 * 2 ** ((note - 69) / 12)

def render(bpm, roots, notes):
    step = 60 / bpm / 2
    out = array.array('h')
    for i in range(RATE * DURATION):
        t = i / RATE
        j = int(t / step)
        pos = t - j * step
        root = roots[(j // 8) % len(roots)]
        pluck = min(1, pos * 200) * math.exp(-pos * 10)
        f = hz(root + 24 + notes[j % 8])
        lead = pluck * (math.sin(TAU*f*pos) + .23*math.sin(TAU*2*f*pos))
        bass_f = hz(root - 12)
        bass = min(1, pos * 150) * math.exp(-pos * 7) * (math.sin(TAU*bass_f*pos)+.18*math.sin(TAU*2*bass_f*pos))
        kick = math.exp(-pos * 24) * math.sin(TAU*(46*pos + .8*(1-math.exp(-pos*95)))) if j % 2 == 0 else 0
        hat = math.exp(-pos * 90) * math.sin(TAU*3249*pos) * math.sin(TAU*1961*pos)
        fade = min(1, t/.05, (DURATION-t)/.05)
        out.append(int(16000 * fade * (.24*lead + .37*bass + .40*kick + .12*hat)))
    return out

OUT.mkdir(parents=True, exist_ok=True)
with tempfile.TemporaryDirectory() as td:
    for name, args in DEMO.items():
        pcm = pathlib.Path(td) / (name + '.wav')
        with wave.open(str(pcm),'wb') as wav:
            wav.setparams((1,2,RATE,0,'NONE','not compressed'))
            wav.writeframes(render(*args).tobytes())
        subprocess.run(['ffmpeg','-hide_banner','-loglevel','error','-y','-i',str(pcm),'-c:a','libmp3lame','-b:a','64k',str(OUT/(name+'.mp3'))],check=True)
