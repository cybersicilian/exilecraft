"""Original positional effects from the Tempest film, separated by gameplay event.

Run with numpy, scipy and soundfile. Short channel pulses are started on the
server clock so cancellation, speedups and repeated casts need no looping voice.
"""
from pathlib import Path

import numpy as np
from scipy.signal import butter, sosfilt
import soundfile as sf

OUT = Path(__file__).resolve().parents[2] / "mods/exile-core/src/main/resources/assets/exile_core/sounds/ritual"
RATE = 48000
rng = np.random.default_rng(3712)


def times(duration):
    return np.arange(round(RATE*duration))/RATE


def noise(t, low, high):
    x = sosfilt(butter(2, [low, high], btype="band", fs=RATE, output="sos"), rng.normal(size=len(t)))
    return x / (np.std(x)+1e-7)


def damp(t, life, attack=.001):
    return (1-np.exp(-t/attack))*np.exp(-t/life)


def add(track, start, clip):
    offset = round(start*RATE)
    part = track[offset:offset+len(clip)]
    part += clip[:len(part)]


def strike(freq):
    t = times(1.8)
    return sum(np.sin(2*np.pi*t*freq*ratio)*amp*damp(t, life, .002)
               for ratio, amp, life in [(1,1,.32), (1.018,.32,.47), (2.77,.23,.2),
                                        (5.14,.16,.1), (7.52,.078,.06)])


def pop(freq):
    t = times(.12)
    return np.sin(np.pi*2*freq*t*(1+3.4*t))*damp(t,.018,.0018)


def pour():
    track = times(2.1)*0
    t = times(1)
    env = np.sin(np.pi*t)**.65
    add(track,0,(.018*noise(t,340,2200)+.024*noise(t,90,400))*env)
    for _ in range(20):
        v = rng.random()
        add(track,v*.9,pop(rng.uniform(160,510)*(1+.92*v))*rng.uniform(.019,.061))
    add(track,.96,strike(735)*.055)
    add(track,.94,pop(193)*.12)
    return track


def pulse():
    # Client playback changes pitch from 0.68 to 1.6. Keep each tail short.
    t = times(.66)
    track = .044*strike(593)[:len(t)]
    track += (.037*noise(t,58,112)+.009*noise(t,270,440)+.004*noise(t,1300,3300))*damp(t,.265,.055)
    for i in range(4):
        q = times(.17)
        add(track,i*.125,noise(q,1650,5700)*damp(q,.023)*rng.uniform(.011,.042))
    return track


def release():
    track = times(3.6)*0
    add(track,0,strike(726)*.077)
    for a, volume in [(.005,1),(.28,.31),(1.57,.53)]:
        t = times(3.7)
        crack = (noise(t,350,3800)*.107+noise(t,1500,7500)*.058)*damp(t,.049)
        thud = noise(t,72,248)*.159*damp(t,.24,.003)+noise(t,29,130)*.104*damp(t,.99,.012)
        add(track,a,volume*(crack+thud))
    # The weather system supplies the sustained rain.
    return track


def write(name, track):
    for delay, level in [(.051,.13),(.149,.096),(.267,.051),(.481,.049)]:
        k = round(delay*RATE)
        track[k:] += track[:-k]*level
    track[-2400:] *= np.linspace(1,0,2400)
    samples = np.tanh(track * (1.6/np.max(np.abs(track))))*.92
    sf.write(OUT / (name+".ogg"), samples, RATE, subtype="VORBIS")


if __name__ == "__main__":
    OUT.mkdir(exist_ok=True, parents=True)
    write("chalice",pour())
    write("tempest_pulse",pulse())
    write("tempest_release",release())
