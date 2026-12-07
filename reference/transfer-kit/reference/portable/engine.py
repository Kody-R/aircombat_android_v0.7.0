"""Platform-neutral reproduction of v0.7.0 card simulation. Python stdlib only.
All numerical ratings are fictional game values. RNG algorithm differs from Godot.
"""
from pathlib import Path
import json, math, random, copy
ROOT = Path(__file__).resolve().parents[2]
RULES = json.loads((ROOT / 'data/portable/simulation_rules.json').read_text())
ATTRS, WEIGHTS, AUX, PHASES = (RULES[k] for k in ('attributes','weights','auxiliary_weights','phases'))
def clamp(x,lo,hi): return max(lo,min(hi,x))
def load_data():
    data = {p.stem:json.loads(p.read_text()) for p in (ROOT/'data/original').glob('*.json')}
    catalog = copy.deepcopy(data['catalog'])
    for key in ('pilots','support','maneuvers'): catalog[key]=data[key]
    for v in data['secret_variants']:
        a=v['attributes']; catalog['planes'].append([v['designation']+' '+v['nickname'],a['hull'],a['payload'],a['slots'],a['evasion']]); catalog['compatibility'].append(catalog['compatibility'][v['parent_id']][:]); catalog['rarity'].append(5)
    return catalog,data['card_stats'],data['secret_variants']
def score(s,w): return sum(s.get(k,0)*v for k,v in w.items())
def bump(s,k,n): s[k]=s.get(k,0)+n
def effect(s,name,power):
    if name in ('accuracy','focus','lock','scan'): bump(s,'avionics',power)
    elif name in ('guard','heal'): bump(s,'survivability',power)
    elif name=='evade': bump(s,'agility',power)
    elif name in ('energy','fuel'): bump(s,'endurance',power)
    elif name=='range': bump(s,'speed',power)
    elif name=='damage': bump(s,'air_combat',power); bump(s,'strike',power*.65)
    elif name=='assist': bump(s,'support',power); bump(s,'air_combat',power*.5)
    elif name=='equipment': bump(s,'versatility',power)
def equipment(s,item):
    name=item[0].lower(); level=1+('mk ii' in name)+('mk iii' in name)+2*('advanced' in name); power=3+level*2
    if 'radar' in name: bump(s,'avionics',power)
    elif 'ecm' in name: bump(s,'stealth',power); bump(s,'survivability',power*.5)
    elif 'chaff' in name or 'flares' in name: bump(s,'survivability',power)
    elif 'fuel tank' in name: bump(s,'endurance',power)
    elif 'targeting pod' in name: bump(s,'strike',power); bump(s,'avionics',power*.5)
    elif 'armor' in name: bump(s,'survivability',power); bump(s,'agility',-2)
    elif 'flight computer' in name: bump(s,'reliability',power); bump(s,'versatility',power*.5)
    elif 'recon pod' in name: bump(s,'avionics',power); bump(s,'support',power*.5)
    elif 'engine upgrade' in name: bump(s,'speed',power); bump(s,'agility',power*.5)
def adjusted(base,slots,data,upgrades=None,mastery=0,condition=1,pilot=None,support=None,maneuvers=(),ability=None):
    s=base.copy(); upgrades=upgrades or {}
    for id in slots:
        category,i=id.split(':'); item=data[category][int(i)]
        if category=='weapons':
            bonus=clamp(item[1]*.16+item[4]*.6,2,12)
            if item[5] in ('air','both'): bump(s,'air_combat',bonus)
            if item[5] in ('ground','both'): bump(s,'strike',bonus)
        else: equipment(s,item)
    for k,u,n in [('speed','performance',2),('endurance','performance',2),('survivability','survivability',3),('avionics','systems',2)]: bump(s,k,n*int(upgrades.get(u,0)))
    bump(s,'reliability',mastery*.6)
    if pilot: effect(s,pilot['effect'],5+pilot.get('level',0))
    if support: effect(s,support['effect'],8)
    for m in maneuvers: effect(s,m['effect'],clamp(m['power']*.25,2,8))
    if ability: effect(s,ability['effect'],clamp(ability['power']*.3,3,12))
    return {k:clamp(s[k]*(.65+.35*clamp(condition,0,1)),0,115) for k in ATTRS}
def squad_score(decks,formation='Balanced'):
    if not 1<=len(decks)<=4: raise ValueError('One to four aircraft required')
    out={k:.65*max(d['stats'][k] for d in decks)+.35*sum(d['stats'][k] for d in decks)/len(decks)+3*(len(decks)-1) for k in ATTRS}
    if formation in ('Arrow','Shield','Reserve'): bump(out,{'Arrow':'air_combat','Shield':'survivability','Reserve':'endurance'}[formation],4)
    return out
def phase_rating(s,kind,i):
    p=score(s,WEIGHTS.get(kind,WEIGHTS['Air superiority']))
    return p if i==2 else p*.68+score(s,AUX[i])*.32
def win_probability(probabilities):
    dp=[1.]+[0.]*5
    for p in probabilities:
        for j in range(5,0,-1): dp[j]=dp[j]*(1-p)+dp[j-1]*p
        dp[0]*=1-p
    return sum(dp[3:])
def plan(s,mission,enemy=None):
    kind=mission['kind']; challenge=mission['challenge']; penalty=3 if mission.get('weather','Clear') in ('Night','Storm','Interference') else 0; phases=[]
    for i,name in enumerate(PHASES):
        own=phase_rating(s,kind,i)-penalty; target=phase_rating(enemy,kind,i) if enemy else challenge+[-3,0,3,1,-4][i]
        p=clamp(1/(1+math.exp(-(own-target)/12)),.08,.92)
        phases.append(dict(name=name,rating=own,target=target,probability=p))
    w=WEIGHTS.get(kind,WEIGHTS['Air superiority'])
    return dict(phases=phases,probability=win_probability([p['probability'] for p in phases]),rating=score(s,w),challenge=score(enemy,w) if enemy else challenge)
def resolve(preview,decks,rng=None):
    rng=rng or random.Random(); phases=copy.deepcopy(preview['phases'])
    for p in phases: p['success']=rng.random()<p['probability']
    wins=sum(p['success'] for p in phases); damage={}
    for d in decks:
        exposure=(5-wins)*.045+rng.uniform(.01,.055); protection=clamp(d['stats']['survivability']/120,0,.9)
        extra=math.floor(d['hull']*exposure*(1-protection*.55)+.5)
        damage[str(d['id'])]=min(d['hull'],d['damage']+extra)
    return dict(win=wins>=3,rank=['D','D','D','B','A','S'][wins],wins=wins,phases=phases,damage=damage)
def mission_for(catalog,index,career,campaign=True,trial=False,op=None):
    op=op or {}; m=catalog['missions'][index]; meta=catalog['mission_meta'][index] if campaign else {}; war=career['war']; kind='Deep strike' if m[1]=='ground' else 'Air superiority'
    if trial: kind='Prototype trial'
    if op: kind=op['kind']
    contacts=int(op.get('count',m[2])); difficulty=int(war['difficulty']); weather=op.get('weather',meta.get('environment','Clear')); ace=op.get('ace',meta.get('ace','')) or ''
    if ace and not op and m[1]=='air': kind='Ace hunt'
    challenge=49+contacts*4+(difficulty-1)*7+(index/5 if campaign else 0)
    if ace: challenge+=3+min(5,war.get('rivals',{}).get(ace,{}).get('wins',0))
    if meta.get('reinforcement',False) or kind=='Survival': challenge+=4
    regions=['Sunreach','Green March','Silver Coast','Highlands','Amber Basin','North Gate']
    name=kind+' / '+regions[int(op['region'])] if op else ('Prototype flight trial' if trial else 'Repeatable patrol' if not campaign else m[0])
    return dict(index=index,campaign=campaign,trial=trial,op=copy.deepcopy(op),name=name,kind=kind,weather=weather,challenge=challenge,contacts=contacts,difficulty=difficulty,ace=ace,duel=False)
if __name__=='__main__':
    c,rows,v=load_data(); s=adjusted(rows[0]['stats'],['weapons:0','weapons:7'],c); deck=[dict(id=0,stats=s,hull=c['planes'][0][1],damage=0)]
    p=plan(squad_score(deck),{'kind':'Air superiority','challenge':53,'weather':'Clear'}); print(json.dumps({'preview':p,'result':resolve(p,deck,random.Random(42))},indent=2))
