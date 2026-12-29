import hashlib
import json
import os
from pathlib import Path
import random
import statistics
import subprocess
import tempfile
import time

import fixture
import fleet_mcp


def sha(path):
    return hashlib.sha256(Path(path).read_bytes()).hexdigest()


rules, expected, encoded, multi = fixture.load()
items = dict(zip(expected, encoded, strict=True))
results = dict(cpu=next(l.split(':')[1].strip() for l in open('/proc/cpuinfo')
                        if l.startswith('model name')),
               replay_sha=sha('replay.jsonl'), lorca_sha=sha('fleet_mcp.py'),
               dispatcher_sha=sha('ebin/dispatcher.beam'), spool_sha=sha('ebin/spool.beam'),
               messages=len(items), bytes=sum(map(len,encoded)), multi=multi,
               fallback=sum(i==len(rules) for i in expected.values()), trials=[])
rng = random.Random(112)
variants = ['python','prefilter','gleam1','gleam4']
# The export contains literal alternatives. Guard against new regex syntax.
import re
terms=[]
for pattern in rules:
    match=re.fullmatch(r"\\b\(\?:([a-z0-9 |\-]+)\)\\b", pattern.pattern)
    if not match:
        raise ValueError("Unexpected rule syntax")
    terms.append(match[1].split('|'))


def python_run(ids, mode, variant):
    out = {}
    start = time.perf_counter_ns()
    for mid in ids:
        if mode=='ram':
            m = json.loads(items[mid])
        else:
            m = fleet_mcp.read_message('chef',mid)['message']
        text=m['task_id']+' '+m['body']
        if variant=='prefilter' and text.isascii():
            lower=text.lower()
            out[m['id']]=next((i for i,r in enumerate(rules)
                               if any(t in lower for t in terms[i]) and r.search(text)),len(rules))
        else:
            out[m['id']]=next((i for i,r in enumerate(rules) if r.search(text)),len(rules))
    elapsed=time.perf_counter_ns()-start
    assert out=={k:expected[k] for k in ids}
    return elapsed


def run(ids, mode, variant):
    if variant in ('python','prefilter'):
        ns=python_run(ids,mode,variant)
    else:
        vm.stdin.write(json.dumps(dict(root=str(root),mode=mode,workers=int(variant[-1]),ids=ids))+'\n')
        vm.stdin.flush()
        ns=int(vm.stdout.readline())
    if mode!='ram':
        assert not any(new.iterdir())
        assert set(p.stem for p in cur.iterdir())==set(ids)
    return ns/1e6


with tempfile.TemporaryDirectory(dir=Path.cwd()) as tmp:
    root=Path(tmp)
    os.environ['FLEET_HOME']=str(root)
    assert fleet_mcp.home().resolve()==root
    new,cur=[root/'inbox'/'chef'/s for s in ('new','cur')]
    new.mkdir(parents=True)
    cur.mkdir()
    with subprocess.Popen(['../otp/bin/erl','+S','4:4','-noshell','-pa','ebin','-s','spool','start'],
                          stdin=subprocess.PIPE,stdout=subprocess.PIPE,text=True) as vm:
        assert vm.stdout.readline().strip()=='ready'
        for size, rounds in [(32,40),(len(items),8)]:
            for i in range(rounds+1):
                start=rng.randrange(len(items)-size+1)
                ids=list(items)[start:start+size]
                for mid in ids:
                    (new/(mid+'.json')).write_bytes(items[mid])
                rng.shuffle(variants)
                for variant in variants:
                    trial=dict(n=size,round=i,variant=variant)
                    for mode in ('ram','first','retry'):
                        trial[mode]=run(ids,mode,variant)
                    if i: results['trials'].append(trial)
                    for mid in ids:
                        (cur/(mid+'.json')).rename(new/(mid+'.json'))
                for mid in ids:
                    (new/(mid+'.json')).unlink()
            for variant in variants:
                group=[r for r in results['trials'] if r['n']==size and r['variant']==variant]
                print(size,variant,[round(statistics.median(r[m] for r in group),3)
                                   for m in ('ram','first','retry')],flush=True)
        vm.stdin.close()
        assert vm.wait(timeout=10)==0
Path('results.json').write_text(json.dumps(results,indent=2)+'\n')
