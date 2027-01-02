#!/usr/bin/env python3
"""Check the .10.2 drive registry and recovery resources without launching Minecraft."""
import json
import pathlib
import subprocess

ROOT = pathlib.Path(__file__).resolve().parents[2]
CORE = ROOT / 'mods/exile-core/src/main'
REFERENCE = '0dfe37565'
resources = [
    'assets/exile_core/blockstates/beam_face.json',
    'assets/exile_core/blockstates/drive_pulley.json',
    'assets/exile_core/models/block/beam_face.json',
    'assets/exile_core/models/block/beam_face_coupling.json',
    'assets/exile_core/models/block/beam_face_feet.json',
    'assets/exile_core/models/block/drive_pulley.json',
    'data/exile_core/loot_table/blocks/beam_face.json',
    'data/exile_core/loot_table/blocks/drive_pulley.json',
]
for name in resources:
    path = CORE / 'resources' / name
    old = subprocess.check_output(['git', 'show', f'{REFERENCE}:{path.relative_to(ROOT)}'], cwd=ROOT)
    assert json.loads(path.read_text()) == json.loads(old), name
source = (CORE / 'java/com/cybersicilian/exile_core/multiblock/form/DriveAttachments.java').read_text()
for fragment in ('registerBlock("drive_pulley"', 'registerBlock("beam_face"',
                 'TYPES.register("exterior_drive"', 'BlockStateProperties.HORIZONTAL_FACING',
                 'BooleanProperty.create("coupled")', 'job.rotate(m, server, DriveConversion.MOTOR_RPM)'):
    assert fragment in source, fragment
belt = (CORE / 'java/com/cybersicilian/exile_core/compat/belt/BeltDrives.java').read_text()
for fragment in ('DriveAttachments::pulley', 'DriveAttachments::lens', 'DriveAttachments.init(modBus)',
                 'new ItemStack(DRIVE_PULLEY.get())', 'new ItemStack(BEAM_FACE.get())'):
    assert fragment in belt, fragment
print('Drive IDs, state definitions, recovery resources and belt item hooks match the expected contracts.')
