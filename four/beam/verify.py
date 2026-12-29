"""Recompute report fields from captured samples without launching Erlang."""
import gzip
import json
import statistics
import sys
from pathlib import Path

folder=Path(sys.argv[1])
expected=json.loads((folder/'summary.json').read_text())
for n in (1,4):
    with gzip.open(folder/f'raw-{n}.json.gz') as f:
        data=json.load(f)
    assert data['schedulers']==n and data['jit']=='jit'
    assert len(data['rounds'])==8
    for mod in ('actors','baseline'):
        stats=expected[str(n)][mod]
        rows=[x[mod] for x in data['rounds']]
        for key,count in [('single',100000),('pairs64',262144),('pairs1024',262144)]:
            values=[x[key] for x in rows]
            assert min(values)>0
            assert round(count*1e9/statistics.median(values))==stats[key]
            print(n,mod,key,'M/s range',round(count*1000/max(values),2),round(count*1000/min(values),2))
        for key,size in [('latency',40000),('restart',1600)]:
            values=sorted(v for row in rows for v in row[key])
            assert len(values)==size and values[0]>0
            assert [values[size*p//100-1]/1000 for p in (50,95,99)]==stats[key]
print('Verified',expected['cpu'])
