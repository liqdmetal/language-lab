import gzip
import hashlib
import json
import math
import os
from pathlib import Path
import statistics as st
import subprocess
import time

def run(schedulers, args):
    return subprocess.check_output(
        ['taskset','-c', '4' if schedulers==1 else '2-5',
         'otp/bin/erl', '+S', f'{schedulers}:{schedulers}', '-pa', 'ebin', '-noshell', *args],
        timeout=120)

def percentiles(samples):
    return [round(sorted(samples)[math.ceil(q*len(samples))-1]/1000,3) for q in (.5,.95,.99)]

def summary(trials):
    results = {}
    for mod in ('actors','baseline'):
        rows = [trial[mod] for trial in trials]
        stats = {}
        for k in ['single','pairs64','pairs1024']:
            times = [r[k] for r in rows]
            n = 100000 if k=='single' else 262144
            stats[k]=round(n*1e9/st.median(times))
        for k,n in [('latency',5000),('restart',200)]:
            samples = [x for r in rows for x in r[k]]
            assert len(samples)==8*n and min(samples)>0
            stats[k]=percentiles(samples)
        results[mod]=stats
    return results

out={'cpu':next(l.split(':')[1].strip() for l in open('/proc/cpuinfo') if l.startswith('model name')),
     'beam_sha256':hashlib.sha256(b''.join(p.read_bytes() for p in sorted(Path('ebin').glob('*.beam')))).hexdigest(),
     'load':os.getloadavg()}
for schedulers in (1,4):
    run(schedulers,['-s','driver','main'])
    data=json.loads(Path('raw.json').read_bytes())
    assert data['schedulers']==schedulers and data['jit']=='jit'
    data['otp']=bytes(data['otp']).decode().strip()
    with gzip.open(f'raw-{schedulers}.json.gz','wt') as f:
        json.dump(data,f)
    out[str(schedulers)]=summary(data['rounds'])
    out['otp']=data['otp']
    print(schedulers,out[str(schedulers)],flush=True)

out['math_ms']={}
for k,args,expected in [('nest','0,0',267550231),('meter','0,0,0,0,0,0,0',22769370697)]:
    values=[]
    expr=f'io:format("~p",[mathbench:{k}({args})]),halt().'
    for i in range(8):
        start=time.perf_counter_ns()
        answer=run(1,['-eval',expr])
        elapsed=(time.perf_counter_ns()-start)/1e6
        assert int(answer)==expected
        if i: values.append(elapsed)
    out['math_ms'][k]=values
    print(k,st.median(values),flush=True)
out['end_load']=os.getloadavg()
Path('summary.json').write_text(json.dumps(out,indent=2)+'\n')
