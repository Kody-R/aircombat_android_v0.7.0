extends RefCounted
## Fictional card ratings only. No real-world aircraft or weapon modeling.
const ATTRS = ["air_combat","strike","agility","survivability","speed","payload","avionics","stealth","endurance","reliability","support","versatility"]
const PHASES = ["Preparation","Initial contact","Primary objective","Objective resolution","Recovery"]
const WEIGHTS = {
	"Scramble":{"air_combat":0.36,"speed":0.24,"avionics":0.23,"agility":0.17},
	"Air superiority":{"air_combat":0.42,"agility":0.23,"avionics":0.20,"survivability":0.15},
	"Deep strike":{"strike":0.42,"payload":0.19,"endurance":0.20,"survivability":0.19},
	"Reconnaissance":{"stealth":0.28,"avionics":0.38,"speed":0.15,"endurance":0.19},
	"Escort":{"air_combat":0.28,"reliability":0.23,"endurance":0.28,"support":0.21},
	"Fleet defense":{"air_combat":0.36,"avionics":0.24,"support":0.22,"endurance":0.18},
	"Survival":{"survivability":0.35,"agility":0.25,"reliability":0.22,"endurance":0.18},
	"Prototype trial":{"reliability":0.30,"versatility":0.25,"avionics":0.25,"agility":0.20},
	"Ace hunt":{"air_combat":0.45,"agility":0.28,"avionics":0.18,"speed":0.09},
	"Rescue":{"endurance":0.32,"support":0.32,"survivability":0.23,"reliability":0.13},
	"Tournament":{"air_combat":0.32,"agility":0.22,"versatility":0.23,"survivability":0.23},
	"Experimental encounter":{"air_combat":0.30,"avionics":0.27,"versatility":0.23,"reliability":0.20},
	"Duel":{"air_combat":0.45,"agility":0.25,"avionics":0.20,"survivability":0.10}}
const AUX = [{"reliability":0.5,"versatility":0.3,"endurance":0.2},{"avionics":0.4,"speed":0.25,"stealth":0.15,"agility":0.2},{},{"versatility":0.3,"reliability":0.3,"survivability":0.4},{"endurance":0.4,"survivability":0.35,"reliability":0.25}]
static func bump(s: Dictionary, key: String, amount: float):
	s[key]=float(s.get(key,0))+amount
static func score(s: Dictionary,w: Dictionary) -> float:
	var total=0.0
	for k in w: total+=float(s.get(k,0))*float(w[k])
	return total
static func effect(s: Dictionary, name: String, power: float):
	match name:
		"accuracy","focus","lock","scan": bump(s,"avionics",power)
		"guard","heal": bump(s,"survivability",power)
		"evade": bump(s,"agility",power)
		"energy","fuel": bump(s,"endurance",power)
		"range": bump(s,"speed",power)
		"damage": bump(s,"air_combat",power); bump(s,"strike",power*0.65)
		"assist": bump(s,"support",power); bump(s,"air_combat",power*0.5)
		"equipment": bump(s,"versatility",power)
static func equipment(s: Dictionary, item: Array):
	var name=str(item[0]).to_lower()
	var level=1+(1 if "mk ii" in name else 0)+(1 if "mk iii" in name else 0)+(2 if "advanced" in name else 0)
	var power=3.0+level*2.0
	if "radar" in name: bump(s,"avionics",power)
	elif "ecm" in name: bump(s,"stealth",power); bump(s,"survivability",power*0.5)
	elif "chaff" in name or "flares" in name: bump(s,"survivability",power)
	elif "fuel tank" in name: bump(s,"endurance",power)
	elif "targeting pod" in name: bump(s,"strike",power); bump(s,"avionics",power*0.5)
	elif "armor" in name: bump(s,"survivability",power); bump(s,"agility",-2)
	elif "flight computer" in name: bump(s,"reliability",power); bump(s,"versatility",power*0.5)
	elif "recon pod" in name: bump(s,"avionics",power); bump(s,"support",power*0.5)
	elif "engine upgrade" in name: bump(s,"speed",power); bump(s,"agility",power*0.5)
static func adjusted(base: Dictionary, slots: Array, data: Dictionary, upgrades: Dictionary, mastery: int, condition: float, pilot: Dictionary={}, support: Dictionary={}, maneuvers: Array=[], ability: Dictionary={}) -> Dictionary:
	var s=base.duplicate(true)
	for id in slots:
		var parts=str(id).split(":")
		var item=data[parts[0]][int(parts[1])]
		if parts[0]=="weapons":
			var bonus=clampf(float(item[1])*0.16+float(item[4])*0.6,2,12)
			if item[5] in ["air","both"]: bump(s,"air_combat",bonus)
			if item[5] in ["ground","both"]: bump(s,"strike",bonus)
		else: equipment(s,item)
	bump(s,"speed",2*int(upgrades.get("performance",0)))
	bump(s,"endurance",2*int(upgrades.get("performance",0)))
	bump(s,"survivability",3*int(upgrades.get("survivability",0)))
	bump(s,"avionics",2*int(upgrades.get("systems",0)))
	bump(s,"reliability",mastery*0.6)
	if not pilot.is_empty(): effect(s,str(pilot.effect),5+float(pilot.get("level",0)))
	if not support.is_empty(): effect(s,str(support.effect),8)
	for m in maneuvers: effect(s,str(m.effect),clampf(float(m.power)*0.25,2,8))
	if not ability.is_empty(): effect(s,str(ability.effect),clampf(float(ability.power)*0.3,3,12))
	for k in ATTRS: s[k]=clampf(float(s[k])*(0.65+0.35*clampf(condition,0,1)),0,115)
	return s
static func squad_score(decks: Array, formation: String) -> Dictionary:
	var out={}
	for k in ATTRS:
		var best=0.0
		var total=0.0
		for deck in decks:
			var n=float(deck.stats[k]); best=maxf(best,n); total+=n
		out[k]=0.65*best+0.35*total/maxi(1,decks.size())+3.0*maxi(0,decks.size()-1)
	match formation:
		"Arrow": bump(out,"air_combat",4)
		"Shield": bump(out,"survivability",4)
		"Reserve": bump(out,"endurance",4)
	return out
static func phase_rating(s: Dictionary, kind: String, i: int) -> float:
	var primary=score(s,WEIGHTS.get(kind,WEIGHTS["Air superiority"]))
	return primary if i==2 else primary*0.68+score(s,AUX[i])*0.32
static func plan(s: Dictionary, mission: Dictionary, enemy: Dictionary={}) -> Dictionary:
	var kind=str(mission.kind)
	var phases=[]
	var probabilities=[]
	var challenge=float(mission.challenge)
	var weather_penalty=3.0 if mission.get("weather","Clear") in ["Night","Storm","Interference"] else 0.0
	for i in range(5):
		var own=phase_rating(s,kind,i)-weather_penalty
		var target=phase_rating(enemy,kind,i) if not enemy.is_empty() else challenge+[ -3.0,0.0,3.0,1.0,-4.0][i]
		var p=clampf(1.0/(1.0+exp(-(own-target)/12.0)),0.08,0.92)
		probabilities.append(p)
		phases.append({"name":PHASES[i],"rating":own,"target":target,"probability":p})
	# Exact probability of at least three successes out of five independent phases.
	var dp=[1.0,0.0,0.0,0.0,0.0,0.0]
	for p in probabilities:
		for j in range(5,0,-1): dp[j]=dp[j]*(1-p)+dp[j-1]*p
		dp[0]*=1-p
	return {"phases":phases,"probability":dp[3]+dp[4]+dp[5],"rating":score(s,WEIGHTS.get(kind,WEIGHTS["Air superiority"])),"challenge":score(enemy,WEIGHTS.get(kind,WEIGHTS["Air superiority"])) if not enemy.is_empty() else challenge}
static func resolve(preview: Dictionary, decks: Array, rng: RandomNumberGenerator) -> Dictionary:
	var phases=preview.phases.duplicate(true)
	var wins=0
	for p in phases:
		p.success=rng.randf()<float(p.probability)
		if p.success: wins+=1
	var damage={}
	for d in decks:
		var exposure=(5-wins)*0.045+rng.randf_range(0.01,0.055)
		var protection=clampf(float(d.stats.survivability)/120.0,0,0.9)
		var extra=roundi(float(d.hull)*exposure*(1.0-protection*0.55))
		damage[str(d.id)]=mini(int(d.hull),int(d.damage)+extra)
	return {"win":wins>=3,"rank":["D","D","D","B","A","S"][wins],"wins":wins,"phases":phases,"damage":damage}
