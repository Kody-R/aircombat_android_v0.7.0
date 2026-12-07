import random
from collections import Counter
PACKS={'Basic Supply':(500,3,'mixed',0),'Weapons Arsenal':(750,5,'weapons',0),'Equipment Depot':(750,5,'eq',0),'Fighter Collection':(1500,3,'owned',0),'Cold War Classics':(1500,3,'classic',0),'Ground Attack':(1750,5,'ground',0),'Advanced Warfare':(2500,5,'mixed',2),'Elite Squadron':(5000,7,'mixed',2),'Prototype Research':(10000,3,'owned',5)}
WEIGHTS=[40,28,18,9,4,1]
def grant(s,t,i):
 if t=='owned' and i in s[t]:s['scrap']+=50;return 'duplicate: +50 scrap'
 s[t].append(i);return 'added'
def open_pack(s,name,pools,rarities,rng=random):
 price,count,kind,minimum=PACKS[name]
 if s['credits']<price:return []
 candidates=[(t,i) for t,p in pools.items() for i,x in enumerate(p) if kind=='mixed' or kind==t or (kind=='classic' and t=='owned' and (i<4 or 18<=i<30)) or (kind=='ground' and ((t=='weapons' and x[5]=='ground') or (t=='owned' and i in (6,7,25,26,27,47))))]
 draws=[]
 for j in range(count):
  pool=[(t,i) for t,i in candidates if j or rarities[t][i]>=minimum]
  t,i=rng.choices(pool,weights=[WEIGHTS[rarities[t][i]] for t,i in pool])[0];draws.append((t,i,grant(s,t,i)))
 s['credits']-=price;return draws
def recycle(s,t,i):
 if t=='owned' or s[t].count(i)<2:return False
 s[t].remove(i);s['scrap']+=25;return True
