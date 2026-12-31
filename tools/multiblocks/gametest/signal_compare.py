"""Compare the entire instrumented mill against an independent Exile Sim line."""
import argparse
import re
from pathlib import Path
from paired_trace import paired

FIELDS = "tick,inserted,inputs,outputs,exported,charge,sources,wire_fault,wire_milli,control_fault,demand_milli,enabled,state,next".split(",")
COUNT = 550

def compare(run, sim):
    log = run / "console.log"
    text = log.read_text(errors="replace")
    errors = []
    setup = re.findall(r"^M3845-SIGNAL-CONFIG (\d+),(-?\d+),(\d+)$", text, re.M)
    if len(setup)!=1 or text.count("M3845-SIGNAL-CONFIG ")!=1:
        print("Missing or repeated signal setup")
        return False
    start, pos, due = setup[0]
    if int(due) != int(start)+100:
        errors.append("Wrong initial work deadline")
    return paired(run,sim,"signal","controlled_mill",FIELDS,COUNT,range(9,13),
                  dict(clock=int(start),position=int(pos),next=int(due)),[start,pos],inspect,errors)

def inspect(actual,errors):
    for t,seen in enumerate(actual,1):
        try:
            feed,stock,made,sent,fe,sources = map(int,seen[1:7])
        except ValueError:
            errors.append(f"Invalid store at {t}")
            break
        used=feed-stock
        if (min(stock,made,sent,fe,used)<0 or feed!=2*min(t,6) or used*6!=made+sent or
            400*used+fe!=min(t,6)*800 or sources!=int(t<155 or t>=230) or t>=140 and made<1):
            errors.append(f"Conservation, reserve or source identity failed at {t}")
            break
    if not actual or actual[-1][1:6]!=["12","0","1","71","0"]:
        errors.append("Incomplete recovery")

if __name__=="__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("run",type=Path)
    parser.add_argument("sim",type=Path)
    args=parser.parse_args()
    raise SystemExit(int(not compare(args.run,args.sim.resolve())))
