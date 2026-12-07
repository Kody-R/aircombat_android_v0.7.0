extends RefCounted
const REGIONS = ["Sunreach","Green March","Silver Coast","Highlands","Amber Basin","North Gate"]
const TYPES = ["Scramble","Escort","Fleet defense","Reconnaissance","Survival","Prototype trial","Ace hunt","Rescue","Deep strike","Tournament","Experimental encounter"]
const ACES = ["Viper","Reaper","Ghost","Longbow","Blackout"]
static func initial() -> Dictionary:
	return {"day":0,"faction":"Solari","control":[70,30,50,50,60,40],"rep":{"Solari":0,"Verdant":0},"rivals":{},"history":[],"difficulty":1}
static func offers(w: Dictionary) -> Array:
	var r = RandomNumberGenerator.new()
	r.seed=int(w.day)+100
	var out = []
	for i in range(6):
		var kind = TYPES[(int(w.day)*3+i)%TYPES.size()]
		var objective = "eliminate"
		var goal = 0
		match kind:
			"Escort","Fleet defense": objective="survive"; goal=5
			"Rescue": objective="survive"; goal=4
			"Reconnaissance": objective="scan"; goal=3
			"Prototype trial": objective="scan"; goal=2
		out.append({"region":i,"kind":kind,"objective":objective,"goal":goal,"domain":"ground" if kind=="Deep strike" else "air","count":r.randi_range(1,3),"weather":["Clear","Storm","Interference"][r.randi_range(0,2)],"ace":ACES[r.randi_range(0,4)] if kind=="Ace hunt" else "","day":int(w.day)})
	return out
static func resolve(w: Dictionary, op: Dictionary, win: bool, rank: String) -> void:
	var region = int(op.region)
	var delta = (12 if win else -8)*(1 if w.faction=="Solari" else -1)
	w.control[region]=clampi(int(w.control[region])+delta,0,100)
	w.rep[w.faction]=maxi(0,int(w.rep[w.faction])+(10 if win else -2))
	if op.ace!="":
		var record = w.rivals.get(op.ace,{"encounters":0,"wins":0})
		record.encounters+=1
		if win: record.wins+=1
		w.rivals[op.ace]=record
	w.history.append({"day":w.day,"region":REGIONS[region],"kind":op.kind,"win":win,"rank":rank,"faction":w.faction})
	if w.history.size()>100: w.history.pop_front()
	w.day+=1
