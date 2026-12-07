"""Persistent, abstract career progression."""
import warfare
BRANCHES=('Performance','Survivability','Systems')
REQUIREMENTS=(2,5,8)
def levels(s,pid):
    return s.get('upgrades',{}).get(str(pid),{})
def purchase(s,pid,branch):
    if pid not in s['owned'] or branch not in BRANCHES:return False
    n=levels(s,pid).get(branch,0)
    if n>=3 or warfare.mastery(s.get('stats',{}).get(str(pid),{}))<REQUIREMENTS[n]:return False
    cost=750*(n+1); scrap=15*(n+1)
    if s['credits']<cost or s.get('scrap',0)<scrap:return False
    s['credits']-=cost;s['scrap']-=scrap
    s.setdefault('upgrades',{}).setdefault(str(pid),{})[branch]=n+1
    return True
def bonuses(s,pid):
    l=levels(s,pid)
    return tuple(l.get(b,0) for b in BRANCHES)
def challenges(s,planes,base):
    owned=set(s['owned']); stats=s.get('stats',{}); w=warfare.state(s)
    def mastered(ids):return sum(warfare.mastery(stats.get(str(i),{}))==10 for i in ids)
    def family(prefix):return [i for i,p in enumerate(planes[:base]) if p[0].startswith(prefix)]
    tom=family('F-14'); phantom=family('F-4')
    return [('Cold War Legends',sum(stats.get(str(i),{}).get('wins',0) for i in range(min(10,base))),20),('Tomcat Legacy',mastered(tom),max(1,len(tom))),('Phantom Heritage',mastered(phantom),max(1,len(phantom))),('Experimental Division',sum(w['trials'].values()),10),('Squadron Elite',mastered(owned),4),('The Collector',len(owned),len(planes)),('Skunk Works Director',sum(i>=base for i in owned),base),('Ace of Aces',sum(r['wins'] for r in w['rivals'].values()),10),('War Hero',max(w['reputation'].values()),100),('Career Veteran',s['wins'],50)]
def claim(s,planes,base):
    claimed=s.setdefault('legendary_claimed',[]); rewards=[]
    for name,n,target in challenges(s,planes,base):
        if n>=target and name not in claimed:
            claimed.append(name);s['credits']+=2500;s['scrap']+=50;rewards.append(name)
    return rewards
def rival_level(s,name):return min(5,warfare.state(s)['rivals'].get(name,{}).get('wins',0))
def pilot_level(s,pid):return min(5,s.get('pilot_wins',{}).get(str(pid),0)//3)
