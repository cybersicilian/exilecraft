#!/usr/bin/env python3
"""Private NeoForge machine comparison. Always uses the repository's shared Minecraft slot."""
import argparse
import hashlib
import json
import os
import re
import shutil
import subprocess
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
CORE = ROOT / 'mods/exile-core'
MD = CORE / 'build/moddev'
STOCK = ROOT / 'datapacks/exile-progression'
TESTS = ROOT / 'mods/exile-frontier/src/main/java/com/cybersicilian/exile_frontier/gametest'
SCRIPT = ROOT / 'tools/game-slot/game-slot.sh'
CACHE = Path(os.environ.get('GRADLE_USER_HOME', Path.home()/'.gradle'))/'caches/modules-2/files-2.1'

def sha(path):
    with path.open('rb') as f:
        return hashlib.file_digest(f, 'sha256').hexdigest()

def single(where, pattern):
    entries = sorted(where.glob(pattern))
    if len(entries) != 1:
        raise SystemExit(f'Expected one {pattern} under {where}, found {len(entries)}')
    return entries[0]

def clone(src, dest):
    dest.parent.mkdir(parents=True, exist_ok=True)
    if dest.exists():
        raise ValueError(f'Repeated input {dest.name}')
    shutil.copyfile(src, dest)
    if sha(src) != sha(dest):
        raise ValueError(f'Bad input copy {src}')

def prepare(args, directory, libraries):
    directory.mkdir(parents=True, exist_ok=False)
    (directory/'config').mkdir()
    (directory/'config/fml.toml').write_text('versionCheck = false\n')
    (directory/'server.properties').write_text(
        'server-ip=127.0.0.1\nserver-port=0\nenable-rcon=false\nenable-query=false\nview-distance=4\nsimulation-distance=4\n')
    mods = directory/'mods'
    classes = directory/'test-classes'
    data = args.resources
    modules = sorted(args.mods.glob('*.jar'))
    if not modules:
        raise SystemExit('Supply an isolated directory of compatible mod jars.')
    for jar in modules:
        clone(jar, mods/jar.name)
    for grade in ('brass','bronze','steel'):
        recipe = Path(f'data/exile_core/recipe/stock/hand/rod/{grade}.json')
        clone(STOCK/recipe, classes/recipe)
    clone(data/'data/exile_core/structure/empty.nbt', classes/'data/exile_qa/structure/empty.nbt')
    if not (args.classes/'META-INF/neoforge.mods.toml').exists() and not (data/'META-INF/neoforge.mods.toml').exists():
        if args.descriptor is None:
            raise SystemExit('Provide --descriptor with a resolved Exile Core neoforge.mods.toml.')
        clone(args.descriptor,classes/'META-INF/neoforge.mods.toml')
    src = [*sorted((HERE/'src').glob('*.java')), TESTS/'TestEnd.java', TESTS/'TestPlayers.java']
    cp = [args.classes, *modules, *libraries]
    cmd = [str(args.java/'javac'), '-J-XX:ActiveProcessorCount=4','-J-Xmx1800m','--release','21',
           '-proc:none','-sourcepath','','-encoding','UTF-8','-cp',os.pathsep.join(map(str,cp)),
           '-d',str(classes),*map(str,src)]
    guard = Path.home()/'.local/bin/agent-check'
    subprocess.run(([str(guard),'--'] if guard.is_file() else [])+cmd,check=True)
    return classes, modules, src

def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('directory', type=Path, help='New disposable test directory')
    p.add_argument('--classes',type=Path,required=True,help='Existing compiled Exile Core and exile-rules classes')
    p.add_argument('--resources',type=Path,default=CORE/'src/main/resources')
    p.add_argument('--descriptor',type=Path)
    p.add_argument('--mods',type=Path,required=True,help='Directory of selected mod jars only')
    p.add_argument('--mixinextras',type=Path,required=True)
    p.add_argument('--java',type=Path,default=Path(shutil.which('javac') or '/usr/bin/javac').parent,help='Java 21 bin')
    p.add_argument('--simulation',type=Path,required=True,help='Built machine_trace example')
    opts = p.parse_args()
    for k,v in vars(opts).items():
        if isinstance(v,Path):
            setattr(opts,k,v.resolve())
    d = opts.directory
    nf = single(MD/'artifacts','neoforge-21.1.267.jar')
    launcher = single(CACHE,'net.neoforged/DevLaunch/1.0.2/*/*.jar')
    animation = single(CACHE,'maven.modrinth/gedNE4y2/HJZB6bmA/*/*.jar')
    legacy = [Path(p) for p in (MD/'gameTestServerLegacyClasspath.txt').read_text().splitlines() if p]
    libs = [launcher, nf, animation, opts.mixinextras, *legacy]
    for file in [*libs,opts.simulation,opts.java/'java']:
        if not file.is_file():
            raise SystemExit(f'Unavailable input {file}')
    classes, mods, sources = prepare(opts,d,libs)
    vm = [a for a in (MD/'gameTestServerRunVmArgs.txt').read_text().splitlines()
          if not a.startswith(('-Dneoforge.enabledGameTestNamespaces','-Dfml.modFolders='))]
    folders = os.pathsep.join('exile_core%%'+str(p)for p in [classes,opts.classes,opts.resources])
    vm += ['-Dneoforge.enabledGameTestNamespaces=exile_qa','-Dfml.modFolders='+folders,
           '-Xms512m','-Xmx5G','-XX:ActiveProcessorCount=4','-Djava.awt.headless=true','-Dfile.encoding=UTF-8',
           '-cp',os.pathsep.join(map(str,libs)),'net.neoforged.devlaunch.Main','@'+str(MD/'gameTestServerRunProgramArgs.txt')]
    manifest=dict(revision=subprocess.check_output(['git','rev-parse','HEAD'],cwd=ROOT,text=True).strip(),
                  jars={j.name:sha(j) for j in [*libs,*mods]},harness={f.name:sha(f) for f in sources})
    (d/'launch.json').write_text(json.dumps(manifest,indent=2)+'\n')
    env={k:v for k,v in os.environ.items() if k in ('HOME','USER','LOGNAME','PATH','LANG','TMPDIR','XDG_CACHE_HOME','JAVA_HOME','LC_ALL')}
    subprocess.run(['bash',SCRIPT,'GameTest #3845 '+d.name],cwd=d,env=env,check=True)
    with (d/'console.log').open('wb') as log:
        result=subprocess.run([opts.java/'java',*vm],cwd=d,stdout=log,stderr=subprocess.STDOUT,env=env)
    (d/'exit').write_text(str(result.returncode)+'\n')
    result.check_returncode()
    log=(d/'console.log').read_text(errors='replace')
    tests=re.search(r'All (\d+) required tests passed',log)
    if not tests or int(tests[1])<16 or len(re.findall(r'^EXILE_FRAME_PART ',log,re.M))<29:
        raise SystemExit(f'Missing required tests or ingredients. See {d}/console.log')
    for script in ['compare.py','native_compare.py']:
        subprocess.run([sys.executable,'-B',HERE/script,d,opts.simulation],check=True)

if __name__=='__main__':
    main()
