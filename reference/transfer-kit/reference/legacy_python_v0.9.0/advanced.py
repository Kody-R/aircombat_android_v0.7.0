"""Abstract game-only progression and combat rules."""
import json
from pathlib import Path
CARDS=json.loads(Path(__file__).with_name('maneuvers.json').read_text())
FORMATIONS={'Balanced':(0,0),'Shield':(12,0),'Arrow':(0,5),'Reserve':(4,2)}
def attributes(p,role):
    return dict(speed=75 if role=='Interceptor' else 60,agility=min(95,45+p[4]),avionics=75 if role in ('Stealth','Multirole') else 55,stealth=85 if role=='Stealth' else 25,endurance=80 if role=='Heavy' else 60,hull=p[1],payload=p[2],energy=75 if role=='Agile' else 60)
def objective(op):
    return {'Reconnaissance':('scan',3),'Escort':('survive',5),'Rescue':('survive',4),'Fleet defense':('survive',5),'Prototype trial':('ability',2)}.get((op or {}).get('type'),('eliminate',0))
def achieved(goal,progress,turn):
    kind,n=goal
    return (kind=='survive' and turn>=n) or (kind in ('scan','ability') and progress>=n)
def reward(s,pid,level):
    key=str(pid); old=s.setdefault('mastery_claimed',{}).get(key,0)
    if level>old:
        s['credits']+=100*(level-old);s['mastery_claimed'][key]=level
        return 100*(level-old)
    return 0
