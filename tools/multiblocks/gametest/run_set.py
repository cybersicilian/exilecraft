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
    (directory/'config/fml.toml').write_text('versionCheck = false\nmaxThreads = 1\n')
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
    if not (args.quantum or args.wet or args.atlas or args.heat or args.sites or args.vessels or args.drawings or args.registry):
        # The supplied CelesTech recipe still uses its mod's gases. Include
        # the actual higher-priority Exilecraft recipe alongside the tank mixin.
        pack=directory/'stock/testpacks/progression'
        path=Path('data/celestech/recipe/electrolizador/agua.json')
        clone(STOCK/path,pack/path)
        header=json.loads((STOCK/'pack.mcmeta').read_text())['pack']
        (pack/'pack.mcmeta').write_text(json.dumps({'pack':header}))
    if args.heat:
        tag=Path('data/c/tags/item/coal_coke.json')
        clone(STOCK/tag,classes/tag)
    if args.wet:
        for name in ('hydrochloric_acid','oxygen','argon'):
            reagent = Path(f'data/c/tags/fluid/{name}.json')
            clone(STOCK/reagent, classes/reagent)
    for namespace in ('exile_qa','exile_reboot','exile_migration','exile_mixed','exile_atlas','exile_wet','exile_heat','exile_sites','exile_vessel','exile_drawing','exile_bridge','exile_registry'):
        clone(data/'data/exile_core/structure/empty.nbt', classes/f'data/{namespace}/structure/empty.nbt')
    if not (args.classes/'META-INF/neoforge.mods.toml').exists() and not (data/'META-INF/neoforge.mods.toml').exists():
        if args.descriptor is None:
            raise SystemExit('Provide --descriptor with a resolved Exile Core neoforge.mods.toml.')
        clone(args.descriptor,classes/'META-INF/neoforge.mods.toml')
    src = sorted((HERE/'src').glob('*.java'))
    if args.quantum:
        src = [HERE/'quantum/QuantumLinkTest.java']
        clone(data/'data/exile_core/structure/empty.nbt', classes/'data/exile_quantum/structure/empty.nbt')
    if not (args.quantum or args.wet or args.atlas or args.heat or args.sites or args.vessels or args.drawings or args.registry):
        src.extend([TESTS/'TestEnd.java', TESTS/'TestPlayers.java'])
    if args.portable:
        src.extend(sorted((HERE/'portable').glob('*.java')))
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
    p.add_argument('--simulation',type=Path,help='Built machine_trace example, except for --quantum')
    pair=p.add_mutually_exclusive_group()
    pair.add_argument('--quantum',action='store_true',help='Test real Enderic Lasers and four prisms in three dimensions')
    pair.add_argument('--migrate',type=Path,help='Reopen an isolated 1.2.14 fixture using this Oritech 1.2.15 candidate jar')
    pair.add_argument('--mixed',action='store_true',help='Two reloads of a mixed 1.2.15 fixture')
    pair.add_argument('--vessels',action='store_true',help='Trace latex press and digester inputs, tanks and blocked stores')
    pair.add_argument('--registry',action='store_true',help='Survey real native block entities and construct controller footprints in the atlas profile')
    pair.add_argument('--drawings',action='store_true',help='Regression tests for native work blocks with atlas supplies')
    pair.add_argument('--heat',action='store_true',help='Run 39 naturally heated glass and iron installations')
    pair.add_argument('--sites',action='store_true',help='Trace original and fitted fortifications and storage')
    pair.add_argument('--wet',action='store_true',help='Trace six fitted wet processes with the complete atlas profile and chemical supplies')
    pair.add_argument('--atlas',action='store_true',help='Build all drawings and compare their structures and paid hand strokes')
    pair.add_argument('--restart',action='store_true',help='Save a paused line and resume a verified world copy in a second JVM')
    p.add_argument('--portable',action='store_true',help='Also load the programmed filter check with Exile Compat and Create')
    opts = p.parse_args()
    if not opts.quantum and opts.simulation is None:
        p.error('--simulation is required for the machine comparisons')
    if opts.portable and (opts.quantum or opts.migrate or opts.restart or opts.mixed or opts.wet or opts.atlas or opts.heat or opts.sites or opts.vessels or opts.drawings or opts.registry):
        p.error('--portable belongs to the standard line suite')
    for k,v in vars(opts).items():
        if isinstance(v,Path):
            setattr(opts,k,v.resolve())
    d = opts.directory
    nf = single(MD/'artifacts','neoforge-21.1.267.jar')
    launcher = single(CACHE,'net.neoforged/DevLaunch/1.0.2/*/*.jar')
    animation = single(CACHE,'maven.modrinth/gedNE4y2/HJZB6bmA/*/*.jar')
    legacy = [Path(p) for p in (MD/'gameTestServerLegacyClasspath.txt').read_text().splitlines() if p]
    libs = [launcher, nf, animation, opts.mixinextras, *legacy]
    if opts.simulation is not None:
        libs_to_check = [*libs, opts.simulation]
    else:
        libs_to_check = libs
    for file in [*libs_to_check, opts.java/'java']:
        if not file.is_file():
            raise SystemExit(f'Unavailable input {file}')
    classes, mods, sources = prepare(opts,d,libs)
    vm = [a for a in (MD/'gameTestServerRunVmArgs.txt').read_text().splitlines()
          if not a.startswith(('-Dneoforge.enabledGameTestNamespaces','-Dfml.modFolders='))]
    folders = os.pathsep.join('exile_core%%'+str(p)for p in [classes,opts.classes,opts.resources,d/'stock'] if p.exists())
    namespace='exile_mixed' if opts.mixed else 'exile_migration' if opts.migrate else 'exile_reboot' if opts.restart else 'exile_qa'
    if opts.quantum:
        namespace='exile_quantum'
    if opts.vessels:
        namespace='exile_vessel'
    if opts.drawings:
        namespace='exile_drawing'
    if opts.heat:
        namespace='exile_heat'
    if opts.sites:
        namespace='exile_sites'
    if opts.wet:
        namespace='exile_wet'
    if opts.atlas:
        namespace='exile_atlas'
    if opts.registry:
        namespace='exile_registry'
        vm.append('-Dexile.qa.paid=true')
    vm += ['-Dneoforge.enabledGameTestNamespaces='+namespace,'-Dfml.modFolders='+folders,
           '-Xms512m','-Xmx5G','-XX:ActiveProcessorCount=4','-Djava.awt.headless=true','-Dfile.encoding=UTF-8',
           '-cp',os.pathsep.join(map(str,libs)),'net.neoforged.devlaunch.Main','@'+str(MD/'gameTestServerRunProgramArgs.txt')]
    overrides={str(f.relative_to(d/'stock/testpacks')):sha(f) for f in (d/'stock/testpacks').rglob('*.json')}
    manifest=dict(overrides=overrides,revision=subprocess.check_output(['git','rev-parse','HEAD'],cwd=ROOT,text=True).strip(),
                  jars={j.name:sha(j) for j in [*libs,*mods]},harness={f.name:sha(f) for f in sources})
    env={k:v for k,v in os.environ.items() if k in ('HOME','USER','LOGNAME','PATH','LANG','TMPDIR','XDG_CACHE_HOME','JAVA_HOME','LC_ALL')}

    if opts.quantum:
        env['EXILE_GAMETEST_BATCHES']='quantum_link'

    def launch(folder,phase):
        artifacts={p.name:sha(p) for p in [*libs,*sorted((folder/'mods').glob('*.jar'))]}
        (folder/'launch.json').write_text(json.dumps(dict(manifest,phase=phase,jars=artifacts),indent=2)+'\n')
        subprocess.run(['bash',SCRIPT,'GameTest #3845 '+folder.name+' '+phase],cwd=folder,env=env,check=True)
        with (folder/'console.log').open('wb') as log:
            result=subprocess.run([opts.java/'java','-Dexile.test.phase='+phase,*vm],cwd=folder,stdout=log,stderr=subprocess.STDOUT,env=env)
        (folder/'exit').write_text(str(result.returncode)+'\n')
        result.check_returncode()
        return (folder/'console.log').read_text(errors='replace')

    def copy_world(source,destination,replacement=None):
        destination.mkdir()
        for name in ['config/fml.toml','server.properties',*[Path('mods')/j.name for j in mods]]:
            if replacement and source/name==replacement[0]:
                clone(replacement[1],destination/'mods'/replacement[1].name)
            else:
                clone(source/name,destination/name)
        hashes={}
        for path in (source/'world').rglob('*'):
            if path.is_symlink():
                raise ValueError('Links are not expected in a disposable world')
            if path.is_file():
                name=path.relative_to(source)
                clone(path,destination/name)
                hashes[str(name)]=sha(destination/name)
        (destination/'resume.json').write_text(json.dumps(hashes,indent=2)+'\n')

    if opts.quantum:
        single(d/'mods','oritech-neoforge-*1.2.15.jar')
        log=launch(d,'quantum')
        if 'All 1 required tests passed' not in log or 'QUANTUM #3876 reroute 192/96' not in log:
            raise SystemExit('Missing three-dimension power and isolation checks')
        return
    if opts.vessels:
        launch(d,'vessels')
        from vessel_compare import compare
        compare(d,opts.simulation)
        return
    if opts.drawings:
        launch(d,'drawings')
        log=(d/'console.log').read_text(errors='replace')
        if 'All 20 required tests passed' not in log or log.count('M3845-DRAWING ')!=20 or 'gametest skipped' in log.lower():
            raise SystemExit('Missing or skipped drawing test')
        return
    if opts.heat:
        launch(d,'heat')
        from hearth_compare import compare
        compare(d,opts.simulation)
        return
    if opts.sites:
        launch(d,'sites')
        from atlas_compare import compare
        compare(d,opts.simulation,opts.resources/'data/exile_core/exile')
        return
    if opts.registry:
        launch(d,'registry')
        from registry_compare import compare as registry
        registry(d)
        from native_frame_compare import check as rails
        rails(d,opts.resources/'data/exile_core/exile/native_frames.json',opts.simulation)
        return
    if opts.atlas or opts.wet:
        launch(d,'atlas' if opts.atlas else 'wet')
        if opts.wet:
            from wet_compare import compare
            compare(d,opts.simulation)
        else:
            from atlas_compare import compare as structure
            from stroke_compare import compare
            assets=opts.resources/'data/exile_core/exile'
            structure(d,opts.simulation,assets)
            compare(d,opts.simulation,assets)
        return
    if opts.mixed:
        from mixed_compare import compare
        single(d/'mods','oritech-neoforge-*1.2.15.jar')
        second,third=[d.with_name(d.name+'-'+name) for name in ('first','second')]
        if second.exists() or third.exists():
            raise SystemExit('Existing mixed test output')
        if 'M3845-MIXED-WRITE bits=5' not in launch(d,'write'):
            raise SystemExit('Mixed palette missing')
        copy_world(d,second)
        launch(second,'first')
        copy_world(second,third)
        launch(third,'second')
        compare(d,second,third)
        return

    if opts.restart or opts.migrate:
        if opts.migrate:
            if not opts.migrate.is_file() or not re.fullmatch(r'oritech-neoforge-.*1\.2\.15\.jar',opts.migrate.name):
                raise SystemExit('Supply the prebuilt Oritech 1.2.15 test jar')
            original=single(d/'mods','oritech-neoforge-*1.2.14.jar')
            from migration_compare import compare
        else:
            from restart_compare import compare, inspect_world
        second = d.with_name(d.name+'-resume')
        if second.exists():
            raise SystemExit(f'Existing resume directory {second}')
        marker='M3845-MIGRATION' if opts.migrate else 'M3845-BOOT'
        if marker+' save OK' not in launch(d,'save'):
            raise SystemExit('Initial GameTest did not write a complete paused machine.')
        if opts.restart:
            inspect_world(d,True)
        copy_world(d,second,(original,opts.migrate) if opts.migrate else None)
        launch(second,'resume')
        compare(d,second,opts.simulation)
        return
    log=launch(d,'line')
    tests=re.search(r'All (\d+) required tests passed',log)
    if opts.portable and log.count('M3845-PORTABLE OK\n')!=1:
        raise SystemExit('Programmed filter check missing')
    if not tests or int(tests[1])<(28 if opts.portable else 27) or len(re.findall(r'^EXILE_FRAME_PART ',log,re.M))<39:
        raise SystemExit(f'Missing required tests or ingredients. See {d}/console.log')
    for script in ['compare.py','native_compare.py','pem_compare.py','native_window_compare.py','signal_compare.py','hand_compare.py','rotor_compare.py']:
        subprocess.run([sys.executable,'-B',HERE/script,d,opts.simulation],check=True)

if __name__=='__main__':
    main()
