import json
import statistics
from pathlib import Path

records=[json.loads(Path(f"{r}.json").read_text()) for r in (5090,3090)]
for key in ('messages','bytes','multi','fallback','replay_sha','lorca_sha','dispatcher_sha','spool_sha'):
    assert records[0][key]==records[1][key],key
for record in records:
    print(record['cpu'])
    assert len(record['trials'])==192
    for count,n in [(32,40),(record['messages'],8)]:
        for variant in ('python','prefilter','gleam1','gleam4'):
            rows=[r for r in record['trials'] if r['n']==count and r['variant']==variant]
            assert sorted(r['round'] for r in rows)==list(range(1,n+1))
            stats=[]
            for field in ('ram','first','retry'):
                values=sorted(r[field] for r in rows)
                assert min(values)>0
                stats.append(round(statistics.median(values),3))
            print(count,variant,stats)
