"""Persistent fictional campaign board; all values are abstract game mechanics."""
import random
REGIONS=['Sunreach','Green March','Silver Coast','Highlands','Amber Basin','North Gate']
TYPES=['Scramble','Escort','Fleet defense','Reconnaissance','Survival','Prototype trial','Ace hunt','Rescue','Deep strike','Tournament','Experimental encounter']
ACES=['Viper','Reaper','Ghost','Longbow','Blackout']
def state(s):
    return s.setdefault('war',dict(day=0,faction='Solari',control=[70,30,50,50,60,40],reputation={'Solari':0,'Verdant':0},rivals={},trials={}))
def offers(s):
    w=state(s); rng=random.Random(w['day']+100); out=[]
    for i in range(6):
        t=TYPES[(w['day']*3+i)%len(TYPES)]; n=rng.randint(1,3); kind='ground' if t=='Deep strike' else 'air'; ace=rng.choice(ACES) if t=='Ace hunt' else None
        out.append(dict(region=i,type=t,mission=[f'{t}: {REGIONS[i]}',kind,n],ace=ace,environment=rng.choice(['Clear','Storm','Interference']),reinforcement=t=='Survival'))
    return out
def resolve(s,op,win,rank,pid):
    w=state(s); i=op['region']; f=w['faction']; sign=1 if f=='Solari' else -1
    w['control'][i]=max(0,min(100,w['control'][i]+sign*(12 if win else -8)))
    w['day']+=1; w['reputation'][f]=max(0,w['reputation'][f]+(10 if win else -2))
    if op['ace']:
        r=w['rivals'].setdefault(op['ace'],{'encounters':0,'wins':0});r['encounters']+=1;r['wins']+=int(win)
    if win:
        s['scrap']=s.get('scrap',0)+15+(15 if rank in ('S','A') else 0)
        if op['type']=='Prototype trial':
            w['trials'][str(pid)]=w['trials'].get(str(pid),0)+1;s['scrap']+=35
    return w

def mastery(stat):return min(10,stat.get('wins',0)//3+stat.get('sorties',0)//5)
def dealership(s,ids):
    ids=list(ids);random.Random(state(s)['day']+700).shuffle(ids);return ids[:12]
