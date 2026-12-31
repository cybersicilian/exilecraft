"""Verify the exact work coordinates and cargo encoded for remote viewers."""
import argparse,csv,json,subprocess,re
from pathlib import Path
from compare import digest
from pem_compare import GASES

def expected(sim):
    result={}
    for machine,action,period in [('furnace','SMELT',66),('pulverizer','CRUSH',1)]:
        rows=csv.reader(subprocess.check_output([sim,machine],text=True).splitlines())
        result[machine]=[[machine,tick,action,feed,product,str(round(float(work)*240/period))]
            for name,tick,charge,feed,product,work,state,pause,formed in rows]
    # The window is sampled after the block tick and before the next player
    # interaction. Unwind that tick's external changes only in the prediction.
    def reaction(row):
        added=int(row[4])
        stock=int(row[6])-int(row[2])
        h=int(row[7])+(added if row[3]==GASES[0] else 0)
        o=int(row[8])+(added if row[3]==GASES[1] else 0)
        return ['pem',row[0],'SEPARATE',str(stock),str(h),str(o),str(round(float(row[9])*240))]
    result['pem']=[reaction(row) for row in csv.reader(subprocess.check_output([sim,'pem'],text=True).splitlines())]
    return result

def compare(folder,sim):
    log=folder/'console.log'
    raw=log.read_text(errors='replace')
    predictions=expected(sim)
    views={k:[] for k in predictions}
    for name,*fields in csv.reader(re.findall(r'^M3845-NATIVE-VIEW ([^\r\n]+)',raw,re.M)):
        views[name].append([name,*fields])
    files=[log,sim]
    for label,all_rows in [('server',views),('simulation',predictions)]:
        f=folder/('native-windows-'+label+'.csv')
        with f.open('w',newline='') as sink:
            w=csv.writer(sink,lineterminator='\n')
            for key in sorted(all_rows):
                w.writerows(all_rows[key])
        files.append(f)
    if views!=predictions:
        for key in predictions:
            for a,b in zip(views[key],predictions[key]):
                if a!=b: raise ValueError(f'Unexpected pose {a}, wanted {b}')
        raise ValueError('Window sample count '+str({k:len(v) for k,v in views.items()}))
    if not re.search(r'All \d+ required tests passed',raw) or (folder/'exit').read_text().strip()!='0':
        raise ValueError('Missing successful game result')
    count={k:len(samples)for k,samples in views.items()}
    proof={'readings':count,'differences':0,'sha256':{p.name:digest(p) for p in files}}
    (folder/'native-windows.json').write_text(json.dumps(proof,indent=2)+'\n')
    print('Replicated cargo and work positions match across',count)

if __name__=='__main__':
    command=argparse.ArgumentParser(description=__doc__)
    command.add_argument('folder',type=Path)
    command.add_argument('sim',type=Path)
    args=command.parse_args()
    compare(args.folder,args.sim.resolve())
