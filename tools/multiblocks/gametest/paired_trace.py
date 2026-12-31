"""Write two independent records and reject incomplete, reordered or divergent evidence."""
import csv
import json
import re
import subprocess
from collections import Counter
from compare import digest

def paired(run, sim, name, case, fields, count, changes_at, setup, args, inspect, errors):
    log=run/"console.log"
    text=log.read_text(errors="replace")
    tag="M3845-"+name.upper()
    actual=[x.split(",") for x in re.findall(r"^"+tag+r" (.*)$",text,re.M)]
    process=subprocess.run([sim,name,*args],capture_output=True,text=True,check=True)
    expected=list(csv.reader(process.stdout.splitlines()))
    tests=re.findall(r"All (\d+) required tests passed", text)
    if (len(tests)!=1 or int(tests[0])<21 or text.count(tag+"-END OK\n")!=1 or
        text.count(tag+"-CONFIG ")!=1 or (run/"exit").read_text().strip()!="0"):
        errors.append("GameTest incomplete")
    paths=[]
    for label,rows in [("server",actual),("simulation",expected)]:
        p=run/f"{name}-{label}.csv"
        with p.open("w",newline="") as f:
            writer=csv.writer(f,lineterminator="\n")
            writer.writerow(fields)
            writer.writerows(rows)
        paths.append(p)
        if len(rows)!=count:
            errors.append(f"{label} has {len(rows)} ticks")
    mismatch=Counter()
    samples={}
    changes=[]
    different=0
    for t,(seen,ref) in enumerate(zip(actual,expected),1):
        if len(seen)!=len(fields) or len(ref)!=len(fields) or seen[0]!=str(t) or ref[0]!=str(t):
            errors.append(f"Bad sample at {t}")
            break
        if seen!=ref:
            different+=1
            for field,x,y in zip(fields,seen,ref):
                if x!=y:
                    mismatch[field]+=1
                    samples.setdefault(field,dict(tick=t,game=x,expected=y))
        transition=[seen[i] for i in changes_at]
        if not changes or transition!=changes[-1][1:]:
            changes.append([t,*transition])
    if different:
        errors.append(f"{different} divergent ticks")
    try:
        inspect(actual,errors)
    except (ValueError,IndexError):
        errors.append("Invalid or missing observation")
    result=dict(setup=setup,errors=errors,cases={case:dict(ticks=len(actual),different=different,changes=changes,
        counts=mismatch,first=samples,final=dict(zip(fields,actual[-1])) if actual else None)},
        sha256={p.name:digest(p) for p in [log,run/"launch.json",sim,*paths]})
    (run/f"{name}-comparison.json").write_text(json.dumps(result,indent=2)+"\n")
    print(json.dumps(result["cases"]))
    for error in errors:
        print(error)
    return not errors
