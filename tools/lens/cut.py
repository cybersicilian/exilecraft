#!/usr/bin/env python3
"""tools/lens/cut.py CUTLIST.json: edits Exile Lens recordings (mods/exile-lens, "@record") into one film.

A cut list names the recordings in order, a title card before each, labels to put up at the recording's marks
("@mark <label>" in the tour, written to <recording>.marks.tsv in video seconds) and a music track under each part.
Title cards and labels are drawn with Pillow (this Homebrew ffmpeg has no drawtext) and laid over with ffmpeg; the
film is encoded with VideoToolbox. Paths in the cut list are relative to the repository root unless absolute.

  {
    "out": "pack-run/films/boss-trailer.mp4",
    "recordings": "mods/exile-lens/run/recordings",
    "font": "/System/Library/Fonts/Supplemental/Copperplate.ttc",
    "speed": 3,
    "open":  {"title": "EXILECRAFT", "sub": "The Bosses", "seconds": 3.5, "music": "...ogg"},
    "parts": [{"clip": "b1-tolling-ring", "kicker": "Rung 1", "title": "The Tolling Ring", "sub": "Brazen Herald",
               "from": "summon", "lead": 0.5, "labels": {"phase2": "Phase II"}, "music": "...ogg", "music_at": 20}],
    "close": {"title": "...", "sub": "...", "seconds": 4}
  }

A recording with a <name>.frames.tsv (when each frame was taken, LensRecorder) is put back on that clock frame by
frame; an older one plays at its nominal rate. "from" starts a part at that mark less "lead" seconds (else at 0). "speed" (top level, or per part) plays recordings
that many times faster: a shoot slowed with "/tick rate" (tools/lens/make_boss_trailer.py films at a third of speed so a
loaded machine still renders every frame the film needs) comes back to game speed. "lead" and "tail_trim" are in film
seconds. Needs ffmpeg/ffprobe on PATH and Pillow.
"""
import json
import pathlib
import subprocess
import sys
import tempfile

from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = pathlib.Path(__file__).resolve().parents[2]
W, H, FPS = 1920, 1080, 30
CARD_FADE = 0.6
LABEL_SECONDS = 2.8


def path(p):
    q = pathlib.Path(p)
    return q if q.is_absolute() else ROOT / q


def run(cmd):
    r = subprocess.run(cmd, capture_output=True, text=True)
    if r.returncode != 0:
        sys.exit(f'cut: {" ".join(str(c) for c in cmd[:6])} ... failed:\n{r.stderr[-2500:]}')
    return r.stdout


def duration(f):
    return float(run(['ffprobe', '-v', 'error', '-show_entries', 'format=duration', '-of', 'csv=p=0', str(f)]).strip())


def marks(clip_mp4):
    tsv = clip_mp4.with_name(clip_mp4.stem + '.marks.tsv')
    out = {}
    if tsv.exists():
        for line in tsv.read_text().splitlines():
            t, _, label = line.partition('\t')
            out.setdefault(label.strip(), float(t))
    return out


def font(face, size):
    return ImageFont.truetype(face, size)


def spaced(text, n=2):
    return (' ' * n).join(text) if len(text) < 24 else text


def card(face, out_png, title, sub=None, kicker=None):
    """A title card: black with a faint warm glow, a spaced kicker, the title and its epithet under a rule."""
    img = Image.new('RGB', (W, H), (6, 5, 6))
    glow = Image.new('L', (W, H), 0)
    ImageDraw.Draw(glow).ellipse((W * 0.2, H * 0.25, W * 0.8, H * 0.75), fill=46)
    img = Image.composite(Image.new('RGB', (W, H), (60, 36, 22)), img, glow.filter(ImageFilter.GaussianBlur(160)))
    d = ImageDraw.Draw(img)
    gold, pale = (214, 178, 112), (196, 188, 172)
    y = H // 2 - 70
    if kicker:
        f = font(face, 30)
        d.text((W // 2, y - 70), spaced(kicker.upper(), 1), font=f, fill=(150, 128, 96), anchor='mm')
    f = font(face, 96 if len(title) < 22 else 76)
    d.text((W // 2, y), title.upper(), font=f, fill=gold, anchor='mm')
    if sub:
        d.line((W // 2 - 220, y + 70, W // 2 + 220, y + 70), fill=(110, 92, 66), width=2)
        d.text((W // 2, y + 118), spaced(sub.upper(), 1), font=font(face, 40), fill=pale, anchor='mm')
    img.save(out_png)


def label(face, out_png, text):
    """A lower-left label for a beat of the fight, on a soft dark band."""
    img = Image.new('RGBA', (W, H), (0, 0, 0, 0))
    band = Image.new('L', (W, H), 0)
    ImageDraw.Draw(band).rectangle((0, H - 210, 900, H - 90), fill=150)
    img.putalpha(band.filter(ImageFilter.GaussianBlur(40)))
    img = Image.composite(Image.new('RGBA', (W, H), (0, 0, 0, 255)), Image.new('RGBA', (W, H), (0, 0, 0, 0)),
                          img.getchannel('A'))
    d = ImageDraw.Draw(img)
    d.text((110, H - 150), spaced(text.upper(), 1), font=font(face, 46), fill=(226, 196, 132, 255), anchor='lm')
    img.save(out_png)


def still(png, seconds, out):
    run(['ffmpeg', '-y', '-loglevel', 'error', '-loop', '1', '-framerate', str(FPS), '-t', f'{seconds:.3f}', '-i', str(png),
         '-vf', f'fade=t=in:d={CARD_FADE},fade=t=out:st={seconds - CARD_FADE:.3f}:d={CARD_FADE},format=yuv420p',
         '-c:v', 'h264_videotoolbox', '-b:v', '12M', '-r', str(FPS), str(out)])
    return seconds


FIT = f'scale={W}:{H}:force_original_aspect_ratio=decrease,pad={W}:{H}:(ow-iw)/2:(oh-ih)/2,setsar=1'


def frame_times(src):
    """The time each frame of a recording was taken (LensRecorder's <name>.frames.tsv), or None for an older one."""
    tsv = src.with_name(src.stem + '.frames.tsv')
    if not tsv.exists():
        return None
    return [float(line) for line in tsv.read_text().split()]


def retime(src, times, start, end, speed, encoder):
    """Feeds encoder.stdin the film's frames at FPS: for each, the last recorded frame taken by its moment, so the
    recording's own clock (not the mp4's nominal rate) sets the timing, sped up `speed` times."""
    size = W * H * 3
    dec = subprocess.Popen(['ffmpeg', '-v', 'error', '-i', str(src), '-vf', FIT, '-f', 'rawvideo', '-pix_fmt', 'rgb24', '-'],
                           stdout=subprocess.PIPE, stderr=subprocess.DEVNULL)  # cut off once the film has its frames
    frames = round((end - start) / speed * FPS)
    current, j, ahead = None, -1, None

    def read():
        b = dec.stdout.read(size)
        return b if len(b) == size else None

    for k in range(frames):
        at = start + k * speed / FPS
        while j + 1 < len(times) and times[j + 1] <= at:
            nxt = ahead if ahead is not None else read()
            ahead = None
            if nxt is None:
                break
            current, j = nxt, j + 1
        if current is None:  # nothing taken yet: the first frame stands in
            ahead = ahead or read()
            current = ahead
        encoder.stdin.write(current)
    encoder.stdin.close()
    dec.stdout.close()
    dec.wait()


def part_video(face, tmp, i, part, recordings, speed=1.0):
    """One recording, trimmed from its mark, played at speed, scaled to the frame, its labels laid over at their marks."""
    src = recordings / f'{part["clip"]}.mp4'
    if not src.exists():
        sys.exit(f'cut: no recording {src}')
    m = marks(src)
    times = frame_times(src)
    start = max(0.0, m.get(part.get('from', ''), 0.0) - part.get('lead', 0.0) * speed)
    end = (times[-1] if times else duration(src)) - part.get('tail_trim', 0.0) * speed
    length = (end - start) / speed
    if times:
        inputs = ['-f', 'rawvideo', '-pix_fmt', 'rgb24', '-s', f'{W}x{H}', '-framerate', str(FPS), '-i', '-']
        base = '[0:v]setsar=1'
    else:
        inputs = ['-ss', f'{start:.3f}', '-t', f'{end - start:.3f}', '-i', str(src)]
        base = f'[0:v]setpts=(PTS-STARTPTS)/{speed:g},{FIT},fps={FPS}'
    chain = [f'{base},fade=t=in:d=0.4,fade=t=out:st={length - 0.8:.3f}:d=0.8[v0]']
    n = 0
    for key, text in part.get('labels', {}).items():
        if key not in m:
            print(f'cut: {part["clip"]} has no mark {key}; label "{text}" left out')
            continue
        at = (m[key] - start) / speed + 0.4
        png = tmp / f'label-{i}-{n}.png'
        label(face, png, text)
        inputs += ['-loop', '1', '-framerate', str(FPS), '-t', f'{length:.3f}', '-i', str(png)]
        chain.append(f'[{n + 1}:v]format=rgba,fade=t=in:st={at:.3f}:d=0.35:alpha=1,'
                     f'fade=t=out:st={at + LABEL_SECONDS:.3f}:d=0.5:alpha=1[l{n}]')
        chain.append(f'[v{n}][l{n}]overlay=0:0:enable=\'between(t,{at:.3f},{at + LABEL_SECONDS + 0.5:.3f})\'[v{n + 1}]')
        n += 1
    out = tmp / f'part-{i}.mp4'
    cmd = ['ffmpeg', '-y', '-loglevel', 'error', *inputs, '-filter_complex', ';'.join(chain), '-map', f'[v{n}]',
           '-c:v', 'h264_videotoolbox', '-b:v', '16M', '-pix_fmt', 'yuv420p', '-r', str(FPS), str(out)]
    if times:
        enc = subprocess.Popen(cmd, stdin=subprocess.PIPE)
        retime(src, times, start, end, speed, enc)
        if enc.wait() != 0:
            sys.exit(f'cut: encoding {part["clip"]} failed')
    else:
        run(cmd)
    return out, length


def music(tmp, i, track, at, seconds):
    """A stretch of a track under one piece, faded in and out; silence when there is none."""
    out = tmp / f'audio-{i}.wav'
    if track:
        run(['ffmpeg', '-y', '-loglevel', 'error', '-ss', f'{at:.3f}', '-t', f'{seconds:.3f}', '-i', str(path(track)),
             '-af', f'aresample=48000,afade=t=in:d=1.2,afade=t=out:st={max(0.0, seconds - 1.8):.3f}:d=1.8',
             '-ac', '2', str(out)])
    else:
        run(['ffmpeg', '-y', '-loglevel', 'error', '-f', 'lavfi', '-t', f'{seconds:.3f}', '-i',
             'anullsrc=r=48000:cl=stereo', str(out)])
    return out


def main():
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    spec = json.loads(pathlib.Path(sys.argv[1]).read_text())
    face = spec.get('font', '/System/Library/Fonts/Supplemental/Copperplate.ttc')
    recordings = path(spec['recordings'])
    out = path(spec['out'])
    out.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(prefix='lens-cut-') as t:
        tmp = pathlib.Path(t)
        pieces, sounds = [], []

        def add_card(key, c):
            png = tmp / f'{key}.png'
            card(face, png, c['title'], c.get('sub'), c.get('kicker'))
            mp4 = tmp / f'{key}.mp4'
            return mp4, still(png, c.get('seconds', 3.0), mp4)

        if 'open' in spec:
            mp4, s = add_card('open', spec['open'])
            pieces.append(mp4)
            sounds.append(music(tmp, 'open', spec['open'].get('music'), spec['open'].get('music_at', 0), s))
        for i, part in enumerate(spec['parts']):
            cmp4, cs = add_card(f'card-{i}', {**part, 'seconds': part.get('card_seconds', 3.0)})
            pmp4, ps = part_video(face, tmp, i, part, recordings, float(part.get('speed', spec.get('speed', 1.0))))
            pieces += [cmp4, pmp4]
            sounds.append(music(tmp, i, part.get('music'), part.get('music_at', 0), cs + ps))
        if 'close' in spec:
            mp4, s = add_card('close', spec['close'])
            pieces.append(mp4)
            sounds.append(music(tmp, 'close', spec['close'].get('music'), spec['close'].get('music_at', 0), s))
        vlist = tmp / 'video.txt'
        vlist.write_text(''.join(f"file '{p}'\n" for p in pieces))
        alist = tmp / 'audio.txt'
        alist.write_text(''.join(f"file '{p}'\n" for p in sounds))
        run(['ffmpeg', '-y', '-loglevel', 'error', '-f', 'concat', '-safe', '0', '-i', str(vlist),
             '-f', 'concat', '-safe', '0', '-i', str(alist), '-map', '0:v', '-map', '1:a',
             '-c:v', 'copy', '-c:a', 'aac', '-b:a', '192k', '-shortest', '-movflags', '+faststart', str(out)])
    print(f'cut: {out} ({duration(out):.1f} s)')
    for name, height, total_mb in COPIES:
        small = out.with_name(f'{out.stem}-{name}{out.suffix}')
        copy(out, small, height, total_mb)
        print(f'cut: {small} ({small.stat().st_size / 1e6:.0f} MB)')


# Smaller copies beside the master: one to review on a desktop, one under a phone message's 30 MiB limit.
COPIES = (('review', 720, 60), ('phone', 540, 24))


def copy(src, dst, height, total_mb):
    """src scaled to that height at a bitrate that lands near total_mb megabytes."""
    seconds = duration(src)
    kbps = max(400, int(total_mb * 8000 / seconds) - 128)
    run(['ffmpeg', '-y', '-loglevel', 'error', '-i', str(src), '-vf', f'scale=-2:{height}', '-c:v', 'h264_videotoolbox',
         '-b:v', f'{kbps}k', '-maxrate', f'{int(kbps * 1.3)}k', '-bufsize', f'{kbps * 2}k', '-c:a', 'aac', '-b:a', '128k',
         '-movflags', '+faststart', str(dst)])


if __name__ == '__main__':
    main()
