#!/usr/bin/env python3
"""Run the offline archive fixture against local cached Minecraft and rules dependencies."""
from pathlib import Path
import os
import subprocess
import tempfile

root = Path(__file__).resolve().parents[9]
cache = Path.home() / '.gradle/caches/modules-2/files-2.1'
jars = sorted(p for p in cache.rglob('*.jar') if not p.name.endswith(('-sources.jar', '-javadoc.jar')))
core = root / 'mods/exile-core'
rules = root / 'libs/exile-rules'
classpath = os.pathsep.join(map(str, [core / 'build/classes/java/main', rules / 'build/classes/java/main',
                                      core / 'build/moddev/artifacts/neoforge-21.1.267-merged.jar', *jars]))
package = 'com/cybersicilian/exile_core/matter'
sources = [core / 'src/main/java' / package / (name + '.java') for name in ('MaterialArchive', 'Specimens')]
sources += [core / 'src/test/java' / package / 'MaterialArchiveRoundTrip.java']
sources += [rules / 'src/main/java/com/cybersicilian/exile/rules/matter' / (name + '.java')
            for name in ('Discovery', 'WorldWeights')]
with tempfile.TemporaryDirectory(prefix='matter-archive-') as output:
    subprocess.run(['javac', '-proc:none', '-sourcepath', '', '-cp', classpath, '-d', output,
                    *map(str, sources)], check=True)
    subprocess.run(['java', '-cp', output + os.pathsep + classpath,
                    'com.cybersicilian.exile_core.matter.MaterialArchiveRoundTrip'], check=True)
