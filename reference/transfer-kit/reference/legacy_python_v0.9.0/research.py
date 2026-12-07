import json
from pathlib import Path
VARIANTS=json.loads(Path(__file__).with_name('secret_variants.json').read_text())
PILOTS=json.loads(Path(__file__).with_name('pilots.json').read_text())
SUPPORT=json.loads(Path(__file__).with_name('support.json').read_text())
def unlock(s,v,base_count):
 i=v['parent_id']; k=base_count+i; r=v['research']; stat=s.get('stats',{}).get(str(i),{})
 if i not in s['owned'] or k in s['owned']:return False
 if any(stat.get(t,0)<r.get(t,0) for t in ('sorties','wins','ranked_wins')) or any(s.get(t,0)<r[t] for t in ('credits','scrap')):return False
 for t in ('credits','scrap'):s[t]-=r[t]
 s['owned'].append(k);return True


def progress(s,v,base_count):
 i=v['parent_id']; r=v['research']; stat=s.get('stats',{}).get(str(i),{})
 return {'owned':i in s['owned'],'unlocked':base_count+i in s['owned'],**{k:(stat.get(k,0),r.get(k,0)) for k in ('sorties','wins','ranked_wins')},**{k:(s.get(k,0),r[k]) for k in ('credits','scrap')}}

def milestones(s,base_count):
 count=sum(i>=base_count for i in set(s['owned'])); earned=s.setdefault('research_milestones',[])
 for n in (1,5,10,25,50,110):
  if count>=n and n not in earned:
   earned.append(n);s['credits']+=500*n;s['scrap']=s.get('scrap',0)+10*n
