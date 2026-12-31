"""Check the work on a loaded Create shaft and the FE balance of two alternators."""
import argparse
import re
from pathlib import Path
from paired_trace import paired

DIRECT="tick,feed,input,flint,rpm,watts,accepted,stress_per_rpm,rotation,remaining,running,state".split(",")
POWER="tick,fast_rpm,fast_watts,fast_fe,slow_rpm,slow_watts,slow_fe,energy,fast_stress,slow_stress".split(",")

def inspect_direct(rows,errors):
    paid=0
    lost=0
    for t,seen in enumerate(rows,1):
        feed,stock,flint,rpm,watts,accepted,stress,angle,wait,run=map(int,seen[1:11])
        paid+=watts//20
        lost+=rpm-accepted
        if (stock+3*flint!=feed or min(stock,flint,angle,accepted,wait)<0 or accepted>rpm
                or angle>=1200 or watts!=20*rpm or rpm and stress!=2
                or paid!=angle+1200*flint+lost):
            errors.append(f"Shaft energy or gravel at {t}")
            break
    if rows[-1][1:4]!=["6","0","2"] or paid!=2432 or lost!=32:
        errors.append("Direct work incomplete")

def inspect_power(rows,errors):
    previous=work=heat=0
    for t,seen in enumerate(rows,1):
        fast,wf,outf,slow,ws,outs,stored,sf,ss=map(int,seen[1:])
        work+=(wf+ws)//20
        heat+=(wf+ws)//20-100*(outf+outs)
        if (min(stored,outf,outs,wf,ws)<0 or stored>16000 or stored!=previous+outf+outs
                or fast*sf*10!=wf or slow*ss*10!=ws or outf*2000>wf or outs*2000>ws
                or work!=100*stored+heat):
            errors.append(f"Unbalanced conversion at {t}")
            break
        previous=stored
    if previous!=16000 or heat!=236544 or rows[-1][-2:]!=["0","0"]:
        errors.append("Final fill, heat or release mismatch")

def compare(run,sim):
    text=(run/"console.log").read_text(errors="replace")
    ok=True
    for name,case,fields,config,changes,check in [
            ("rotor","direct",DIRECT,"64,2,1200",[4,7,10,11],inspect_direct),
            ("dynamo","alternators",POWER,"256,16,16000",[1,3,4,6],inspect_power)]:
        start=re.findall(r"^M3845-"+name.upper()+r"-CONFIG (\d+),"+config+"$",text,re.M)
        if len(start)!=1:
            print("Unexpected setup",name)
            ok=False
            continue
        if not paired(run,sim,name,case,fields,242,changes,dict(clock=int(start[0]),fixture=config),[],check,[]):
            ok=False
    return ok

if __name__=="__main__":
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("run",type=Path)
    p.add_argument("sim",type=Path)
    args=p.parse_args()
    raise SystemExit(int(not compare(args.run,args.sim.resolve())))
