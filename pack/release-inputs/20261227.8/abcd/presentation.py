"""Apply A only to the private copy. Reuse the release resolver and Direct's original join implementation."""
import difflib,os,shutil,subprocess,tempfile
from inventory import HERE,ROOT,REF
from pathlib import Path
D=Path(os.environ.get('DIRECT',HERE.parents[2]/'exilecraft-direct-multiplayer-client/work/direct')).resolve()
def edit(src,out,name,pairs):
    old=new=src.read_text()
    for a,b in pairs:
        if new.count(a)!=1: raise ValueError(a)
        new=new.replace(a,b)
    out.write_text(new)
    return ''.join(difflib.unified_diff(old.splitlines(True),new.splitlines(True),'a/'+name,'b/'+name))
def check(t):
    src=REF/'launcher/src'
    marker='    record Plan(MemoryMode profile, Machine machine, Options options) {'
    patch=edit(src/'ClientFeatures.java',t/'ClientFeatures.java','launcher/src/ClientFeatures.java',[(marker,marker+'''
        // Launcher JVM only. Never write the expanded choices back to user preferences.
        Plan {
            if (Boolean.getBoolean("exilecraft.trial.presentation")
                    && profile.resolve(machine.ramMiB())==MemoryMode.COMPACT
                    && options.choice(LIGHT)==Choice.ON) {
                for (var feature : List.of(IRIS,FIRST,THIRD,AMBIENCE,FOOTSTEPS,ANIMATIONS,ITEMS))
                    if (options.choice(feature)==Choice.AUTO) options=options.with(feature,Choice.OFF);
            }
        }''')])
    (HERE/'presentation.patch').write_text(patch)
    start='var options = Options.AUTO.with(LIGHT, Choice.ON);'
    patch=edit(D/'launcher/DirectInstall.java',t/'DirectInstall.java','launcher/DirectInstall.java',[(start,start+'''
        if (Boolean.getBoolean("exilecraft.trial.presentation"))
            for (var key : List.of(IRIS,FIRST,THIRD,AMBIENCE,FOOTSTEPS,ANIMATIONS,ITEMS))
                options=options.with(key,target.options().choice(key));''')])
    (HERE/'direct.patch').write_text(patch)
    edit(D/'tests/CheckDirect.java',t/'CheckDirect.java','test',[
        ('new int[]{0,1,2,3,0}) {','''new int[]{0,1,2,3,4,7,0}) {
            System.setProperty("exilecraft.trial.presentation",Boolean.toString(mode>=4));'''),
        ('if ((mode&2)!=0) disabled.add("iris");','''if ((mode&2)!=0) disabled.add("iris");
            if(mode>=4) disabled.addAll(Set.of("iris","firstPerson","thirdPerson","ambience",
                    "footsteps","animations","items","creativecore"));'''),
        ('        Source source=fixture(tmp);','        Source source=fixture(tmp); Trial.files(source.dir().resolve(".minecraft"));'),
        ('5 configurations','7 configurations'),('        Hooks.check();','        Trial.check();')])
    jar=D.parent.parent/'outputs/Exilecraft-Direct.jar'
    import zipfile,hashlib
    assert hashlib.sha256(jar.read_bytes()).hexdigest()=='fa329ce5bce471b935b9a23b253adb351d5f49d2773b6e3ee7e55a179eb2ad8c'
    with zipfile.ZipFile(jar) as z: (t/'module.jar').write_bytes(z.read('exile_direct.jar'))
    dev=ROOT/'mods/exile-core/build/moddev'
    cp=os.pathsep.join(map(str,[t,jar,t/'module.jar',D.parent/'pins/core-abi.jar',
      dev/'artifacts/neoforge-21.1.267-merged.jar', dev/'artifacts/neoforge-21.1.267.jar',
      *(dev/'gameTestServerLegacyClasspath.txt').read_text().splitlines()]))
    (t/'evidence').mkdir()
    # Use the .8 engine with the private Direct UI, pin resources and module.
    names='Changes CompactMod Delivery GraphicsPolicy HeapLimit Instances MemoryMode Microsoft Offload Optimization Pack ProfileMemory Release SelfUpdate ServerList Target Theme'.split()
    subprocess.run(['javac','-J-XX:ActiveProcessorCount=1','-J-Xmx192m','-proc:none','--release','21','-cp',cp,'-d',t,
        *[src/(s+'.java') for s in names],*t.glob('*.java'),HERE/'Trial.java'],cwd=t,check=True)
    subprocess.run(['java','-XX:ActiveProcessorCount=1','-Xmx192m','-ea','-Djava.awt.headless=true','-Ddirect.root='+str(t),
                    '-cp',cp,'exile.CheckDirect',t],cwd=t,check=True)
if __name__=='__main__':
    with tempfile.TemporaryDirectory(dir=HERE.parent) as d: check(Path(d))
