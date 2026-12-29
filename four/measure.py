import json, os, random, statistics, subprocess, time, hashlib
from pathlib import Path

def periodic(f, period, n):
    q, r = divmod(n, period)
    return sum(f(i)*(q+(i<r)) for i in range(period))

def sheet(i):
    w, h = 31+i%477, 23+i%359
    return max(a*(2443//h)+(1223-a*w)//h*(2443//w) for a in range(1223//w+1))

def reading(i):
    return (37*i+i//11)%997

def drift(i):
    offsets = [j for j in range(64) if (13*i+37*j)%101 == 0]
    return 65*min(offsets, default=64)+len(offsets)

n = 40000000
p = max(range(11*997), key=reading)
expected = dict(nest=periodic(sheet,477*359,2000000),
    meter=periodic(reading,11*997,n)+periodic(lambda j:reading(j*7),11*997,(n+6)//7)
          +reading(p)+(p+p//97)*900+(n-1)//97,
    replay=periodic(drift,101,1000000))
cpu = next(l.split(':')[1].strip() for l in open('/proc/cpuinfo') if l.startswith('model name'))
data = dict(cpu=cpu, affinity=sorted(os.sched_getaffinity(0)), expected=expected,
            load=os.getloadavg(), sha256={p.name:hashlib.sha256(p.read_bytes()).hexdigest()
            for p in [*Path('bin').iterdir(),Path('prelude.mjs')]}, ms={})
rng = random.Random(123)
for case, answer in expected.items():
    names = ['zig','mojo'] + ([] if case=='replay' else ['moon','gleam'])
    times = data['ms'][case] = {k:[] for k in names}
    for trial in range(8):
        rng.shuffle(names)
        for lang in names:
            cmd = ['bin/node',f'bin/{case}.mjs'] if lang=='gleam' else [f'bin/{lang}-{case}']
            start = time.perf_counter_ns()
            out = subprocess.check_output(cmd,stderr=subprocess.STDOUT,timeout=20)
            ms = (time.perf_counter_ns()-start)/1e6
            if int(out)!=answer:
                raise ValueError((case,lang,out,answer))
            if trial: times[lang].append(ms)
    print(case,{k:round(statistics.median(v),2) for k,v in times.items()},flush=True)
data['end_load']=os.getloadavg()
Path('result.json').write_text(json.dumps(data,indent=2)+'\n')
