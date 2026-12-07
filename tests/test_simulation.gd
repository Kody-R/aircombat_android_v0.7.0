extends SceneTree
const Sim=preload("res://simulation.gd")
const War=preload("res://warfare.gd")
var errors=0
func check(condition: bool, message: String):
	if not condition:
		printerr("FAIL: "+message); errors+=1
func read(path: String):
	return JSON.parse_string(FileAccess.get_file_as_string(path))
func _initialize():
	var catalog=read("res://data/catalog.json")
	var stats=read("res://data/card_stats.json")
	var variants=read("res://data/secret_variants.json")
	check(stats.size()==220,"220 aircraft")
	check(catalog.missions.size()==50,"50 missions")
	check(variants.size()==110,"110 variants")
	for i in range(stats.size()):
		check(stats[i].id==i,"stable aircraft id")
		for k in Sim.ATTRS: check(stats[i].stats.has(k) and stats[i].stats[k]>=1 and stats[i].stats[k]<=100,"stat bounds")
	for kind in Sim.WEIGHTS:
		var sum=0.0
		for k in Sim.WEIGHTS[kind]: sum+=float(Sim.WEIGHTS[kind][k])
		check(is_equal_approx(sum,1.0),"weight normalization: "+kind)
	var base=stats[0].stats
	var mission={"kind":"Air superiority","challenge":60.0,"weather":"Clear"}
	var clean=Sim.adjusted(base,[],catalog,{},0,1.0)
	var armed=Sim.adjusted(base,["weapons:0"],catalog,{},0,1.0)
	var damaged=Sim.adjusted(base,["weapons:0"],catalog,{},0,0.5)
	check(armed.air_combat>clean.air_combat,"weapon effect")
	check(damaged.air_combat<armed.air_combat,"condition effect")
	check(Sim.plan(armed,mission).probability>Sim.plan(clean,mission).probability,"loadout changes success")
	var low={}; var high={}
	for k in Sim.ATTRS: low[k]=25.0; high[k]=95.0
	check(Sim.plan(high,mission).probability>Sim.plan(low,mission).probability,"strong deck increases success")
	var deck=[{"id":0,"stats":armed,"hull":100,"damage":15}]
	var plan=Sim.plan(armed,mission)
	var rng=RandomNumberGenerator.new(); rng.seed=42
	var first=Sim.resolve(plan,deck,rng); rng.seed=42
	check(first==Sim.resolve(plan,deck,rng),"seeded resolution")
	check(first.damage["0"]>=15 and first.damage["0"]<=100,"damage bounds")
	check(first.win==(first.wins>=3),"victory rule")
	var win_count=0
	for i in range(5000):
		if Sim.resolve(plan,deck,rng).win: win_count+=1
	check(absf(float(win_count)/5000.0-plan.probability)<0.04,"observed and predicted probability")
	var w=War.initial(); var op=War.offers(w)[0]; War.resolve(w,op,true,"A")
	check(w.day==1 and w.control[0]==82 and w.rep.Solari==10,"war progression")
	print("Simulation tests: "+("PASS" if errors==0 else "FAIL (%d)" % errors))
	quit(0 if errors==0 else 1)
