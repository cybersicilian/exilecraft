"""Place the painted model beside its approved sheet, with no geometry edits."""
import sys
from pathlib import Path
from PIL import Image, ImageDraw
p = Path(__file__).resolve().parent
round_name = sys.argv[1]
ref = Image.open(p.parent / 'foundry_keeper_raw.png').convert('RGB')
model = Image.open(p / f'{round_name}_painted.png').convert('RGB')
h = 1000
ref.thumbnail((1500, h - 50), Image.Resampling.LANCZOS)
model.thumbnail((1200, h - 50), Image.Resampling.NEAREST)
out = Image.new('RGB', (ref.width + model.width + 32, h), (28, 26, 34))
out.paste(ref, (0, 50)); out.paste(model, (ref.width + 32, 50))
draw = ImageDraw.Draw(out)
draw.text((16, 15), 'APPROVED SHEET', fill='white')
draw.text((ref.width + 48, 15), round_name.upper(), fill='white')
out.save(p / f'{round_name}_comparison.png')
