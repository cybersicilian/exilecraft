"""Compare repeated manual drive inputs, cooldown, effort and material balance."""
import argparse
import re
from pathlib import Path
from paired_trace import paired

FIELDS="tick,inserted,inputs,outputs,exported,effort_milli,remaining,crank,enabled,state".split(",")

def inspect(rows,errors):
    turns=[]
    for t,seen in enumerate(rows,1):
        feed,stock,made,sent,effort,remaining,crank,enabled=map(int,seen[1:9])
        if effort:
            turns.append(t)
        if (min(stock,made,sent,remaining)<0 or effort not in (0,4000)
                or feed!=min(12,(t+7)//8) or feed-stock!=3*(made+sent) or len(turns)!=made+sent
                or effort and (not crank or not enabled) or t==24 and effort):
            errors.append(f"Invalid effort, rate or stock balance at {t}")
            break
    if turns!=[30,70,118,154] or rows[-1][1:]!=["12","0","0","4","0","0","1","1","IDLE"]:
        errors.append("Incomplete manual cycle")

def compare(run,sim):
    text=(run/"console.log").read_text(errors="replace")
    setup=re.findall(r"^M3845-HAND-CONFIG (\d+),3,40,true$",text,re.M)
    if len(setup)!=1:
        print("Missing or unexpected manual configuration")
        return False
    return paired(run,sim,"hand","hand_riddle",FIELDS,196,[5,7,8,9],
                  dict(clock=int(setup[0]),cost=3,recovery=40,stamina=True),[],inspect,[])

if __name__=="__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("run",type=Path)
    parser.add_argument("sim",type=Path)
    args=parser.parse_args()
    raise SystemExit(int(not compare(args.run,args.sim.resolve())))
