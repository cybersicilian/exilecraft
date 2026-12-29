"""Compile the pure shape checks with Java 21 and Gson. The Gradle cache provides the local dependency."""
from pathlib import Path
from tempfile import TemporaryDirectory
import argparse
import os
import subprocess

import working_parts as parts


def check(root=parts.ROOT, plan_files=None, gson=None):
    project = root / 'libs/exile-rules/src/main/java/com/cybersicilian/exile/rules/multiblock'
    if not gson:
        cache = Path(os.getenv('GRADLE_USER_HOME', Path.home()/'.gradle')) / 'caches/modules-2/files-2.1/com.google.code.gson/gson'
        gson = next(cache.glob('2.11.0/*/gson-2.11.0.jar'), None)
    if not gson:
        raise SystemExit('Supply a cached Gson jar with --gson')
    with TemporaryDirectory() as work:
        sources = sorted(project.glob('*.java')) + sorted((project/'form').glob('*.java'))
        sources.extend(project.parent/'knapping'/(n+'.java') for n in ('CarveGrid', 'KnapGrid', 'PixelMask'))
        sources.append(project.parent/'forging/ForgeQuality.java')
        patterns = root/'mods/exile-tinkers/src/main/resources/data/exile_tinkers/exile/knapping'
        files = plan_files or sorted(root.glob('mods/*/src/main/resources/data/*/exile/multiblocks/*.json'))
        assert files and sources
        subprocess.run(['javac', '-J-Xmx200m','-J-XX:ActiveProcessorCount=2', '-proc:none', '-cp', gson,
                        '-d', work, *sources, parts.HERE/'FrameStockCheck.java'], check=True)
        subprocess.run(['java', '-Xmx384m', '-XX:ActiveProcessorCount=2', '-cp', os.pathsep.join([work, str(gson)]),
                        'FrameStockCheck', parts.HERE/'working_parts.json', patterns, *files], check=True)


if __name__ == '__main__':
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument('--gson', type=Path)
    check(gson=cli.parse_args().gson)
