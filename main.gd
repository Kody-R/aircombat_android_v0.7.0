extends Control
const War = preload("res://warfare.gd")
const Sim = preload("res://simulation.gd")
var card_stats: Array
var pending: Dictionary = {}
var last_report: Dictionary = {}
var resolving = false
var selected_region = 0
var editing_plane = -1
const FORMATIONS = ["Balanced","Arrow","Shield","Reserve"]
var data: Dictionary
var variants: Array
var base_count: int
var research_filter = ""
var career: Dictionary
var root: VBoxContainer
var filter_text = ""
var owned_only = false
var category = "planes"
var notice = ""
const RARITIES = ["Common","Uncommon","Rare","Epic","Legendary","Prototype"]
const COLORS = ["cbd5e1","4ade80","38bdf8","c084fc","fbbf24","f87171"]
var rng := RandomNumberGenerator.new()
const SAVE = "user://career.json"
func read_json(path: String):
	return JSON.parse_string(FileAccess.get_file_as_string(path))
func _ready():
	rng.randomize()
	var ui_theme=Theme.new()
	for state in ["normal","hover","pressed","disabled","focus"]:
		var style=StyleBoxFlat.new()
		style.bg_color=Color("153249" if state in ["hover","pressed"] else "172638")
		style.border_color=Color("7dd3fc" if state=="focus" else "334b60")
		style.set_border_width_all(1); style.set_corner_radius_all(6)
		style.content_margin_left=10; style.content_margin_right=10
		ui_theme.set_stylebox(state,"Button",style)
	ui_theme.set_color("font_color","Button",Color("dbeafe"))
	ui_theme.set_color("font_disabled_color","Button",Color("718096"))
	theme=ui_theme
	data = read_json("res://data/catalog.json")
	variants = read_json("res://data/secret_variants.json")
	base_count = data.planes.size()
	card_stats = read_json("res://data/card_stats.json")
	for item in variants:
		var a = item.attributes
		data.planes.append([item.designation+" "+item.nickname,a.hull,a.payload,a.slots,a.evasion])
		data.compatibility.append(data.compatibility[int(item.parent_id)].duplicate())
		data.rarity.append(5)
	career = {"credits":1500,"owned":[0],"active":0,"wins":0,"sorties":0,"chapter":0}
	if FileAccess.file_exists(SAVE):
		var loaded = read_json(SAVE)
		if loaded is Dictionary and loaded.has_all(career.keys()):
			if int(loaded.get("schema",0))!=7: DirAccess.copy_absolute(ProjectSettings.globalize_path(SAVE),ProjectSettings.globalize_path("user://career.pre-v070.json"))
			career = loaded
			career.active = int(career.active)
			career.chapter = int(career.chapter)
		else:
			DirAccess.copy_absolute(ProjectSettings.globalize_path(SAVE),ProjectSettings.globalize_path("user://career.invalid.json"))
	for key in ["pilots","support","maneuvers"]:
		data[key] = read_json("res://data/"+key+".json")
	if not career.has("inventory"):
		career.inventory = {"weapons:0":2,"weapons:7":1,"equipment:0":1,"pilots:0":1,"support:0":1,"maneuvers:0":1}
	if not career.has("loadouts"): career.loadouts = {}
	if not career.has("scrap"): career.scrap = 0
	if not career.has("damage"): career.damage = {}
	for key in ["stats","upgrades"]:
		if not career.has(key): career[key] = {}
	if not career.has("war"): career.war = War.initial()
	for key in ["wingmen","maneuver_deck"]:
		if not career.has(key): career[key]=[]
	for key in ["pilot","support_card"]:
		if not career.has(key): career[key]=-1
	if not career.has("formation"): career.formation="Balanced"
	if not career.has("pilot_wins"): career.pilot_wins={}
	if not career.has("squadron_presets"): career.squadron_presets={}
	if not career.has("sim_history"): career.sim_history=[]
	career.schema=7
	persist()
	home()
func persist():
	var tmp = SAVE+".tmp"
	var f = FileAccess.open(tmp, FileAccess.WRITE)
	if f == null:
		push_error("Career save could not be opened")
		return
	f.store_string(JSON.stringify(career))
	f.close()
	if DirAccess.rename_absolute(ProjectSettings.globalize_path(tmp),ProjectSettings.globalize_path(SAVE))!=OK:
		push_error("Career save replacement failed; previous save retained")
func page(title: String):
	if is_instance_valid(root):
		remove_child(root)
		root.queue_free()
	root = VBoxContainer.new()
	add_child(root)
	root.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	root.offset_left = 18
	root.offset_right = -18
	root.offset_top = 12
	root.offset_bottom = -12
	root.add_theme_constant_override("separation",8)
	label(root,title,26,Color("7dd3fc"))
func label(parent: Node, value: String, size: int = 19, color: Color = Color("dbeafe")):
	var l = Label.new()
	l.text = value
	l.add_theme_font_size_override("font_size",size)
	l.add_theme_color_override("font_color",color)
	l.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	parent.add_child(l)
	return l
func button(parent: Node, value: String, action: Callable, enabled: bool = true):
	var b = Button.new()
	b.text = value
	b.custom_minimum_size = Vector2(0,44)
	b.add_theme_font_size_override("font_size",18)
	b.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	b.disabled = not enabled
	b.pressed.connect(action)
	parent.add_child(b)
	if enabled and not is_instance_valid(get_viewport().gui_get_focus_owner()): b.call_deferred("grab_focus")
	return b
func home():
	page("AIRCOMBAT  /  TACTICAL COMMAND  •  CARD COMMAND 0.7.0")
	label(root,"CREDITS  %d     VICTORIES  %d     SORTIES  %d" % [career.credits,career.wins,career.sorties])
	label(root,"ACTIVE AIRCRAFT  /  " + str(data.planes[int(career.active)][0]),25)
	var v = scroll_list()
	if not pending.is_empty(): button(v,"Return to deployment",deployment)
	button(v,"Aircraft duel / practice",duel_screen)
	button(v,"Career simulation history",sim_history)
	button(v,"Campaign / mission selection",campaign_screen)
	button(v,"Theater command / dynamic warfare",war_screen)
	button(v,"Repeatable patrol",func(): start_battle(0,false))
	button(v,"Hangar / acquire aircraft",hangar)
	button(v,"Skunk Works / research & development",archive)
	button(v,"Collection / card packs / market",cards)
	button(v,"Loadout editor / repairs",func(): editing_plane=-1; loadout())
	button(v,"Squadron command",squadron)
func scroll_list():
	var s = ScrollContainer.new()
	s.size_flags_vertical = Control.SIZE_EXPAND_FILL
	root.add_child(s)
	var v = VBoxContainer.new()
	v.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	s.add_child(v)
	return v
func hangar():
	page("HANGAR  /  %d credits" % career.credits)
	button(root,"Back to deployment" if not pending.is_empty() else "Back",deployment if not pending.is_empty() else home)
	var v = scroll_list()
	for i in range(data.planes.size()):
		var p = data.planes[i]
		var cost = 600 + int(data.rarity[i])*600
		var owned = count("planes",i)>0
		if i>=base_count and not owned: continue
		button(v,"%s  |  Hull %s  |  %s" % [p[0],p[1],"Deploy" if owned else str(cost)+" CR"],func(): select_plane(i,cost),owned or career.credits>=cost)
func select_plane(i: int,cost: int):
	if not career.owned.has(i) and not career.owned.has(float(i)):
		if i>=base_count or career.credits < cost: return
		career.credits -= cost
		career.owned.append(i)
	career.active = i
	career.wingmen.erase(i)
	career.wingmen.erase(float(i))
	persist()
	hangar()
func stats(i: int) -> Dictionary:
	return career.stats.get(str(i),{"sorties":0,"wins":0,"ranked_wins":0})
func mastery(i: int) -> int:
	var st = stats(i)
	return mini(10,int(st.wins/3)+int(st.sorties/5))
func research_ready(item: Dictionary) -> bool:
	var st = stats(int(item.parent_id))
	var r = item.research
	return count("planes",int(item.parent_id))>0 and st.sorties>=r.sorties and st.wins>=r.wins and st.ranked_wins>=r.ranked_wins and career.credits>=r.credits and career.scrap>=r.scrap
func unlock_variant(j: int):
	var item = variants[j]
	if count("planes",base_count+j)>0 or not research_ready(item): return
	career.credits-=item.research.credits
	career.scrap-=item.research.scrap
	career.owned.append(base_count+j)
	persist()
	archive()
func archive():
	page("SKUNK WORKS / %d CR • %d scrap" % [career.credits,career.scrap])
	var nav = HBoxContainer.new()
	root.add_child(nav)
	button(nav,"Back",home)
	button(nav,"Active aircraft upgrades",upgrades)
	var search = LineEdit.new()
	search.placeholder_text="Search aircraft or project; press Enter"
	search.text=research_filter
	root.add_child(search)
	search.text_submitted.connect(func(t): research_filter=t; archive())
	var v = scroll_list()
	for j in range(variants.size()):
		var item = variants[j]
		var i = int(item.parent_id)
		var r = item.research
		var st = stats(i)
		var owned = count("planes",base_count+j)>0
		var name = "%s → %s %s" % [item.parent_name,item.designation,item.nickname]
		if not (name+" "+str(item.focus)).to_lower().contains(research_filter.to_lower()): continue
		label(v,name,20,Color("fbbf24"))
		label(v,"Parent %s | Sorties %d/%d | Wins %d/%d | Ranked %d/%d | %d CR + %d scrap" % ["owned" if count("planes",i)>0 else "missing",st.sorties,r.sorties,st.wins,r.wins,st.ranked_wins,r.ranked_wins,r.credits,r.scrap],16)
		label(v,"%s | %s" % [item.focus,item.ability.name],16)
		button(v,"Deploy unlocked aircraft" if owned else "Authorize research",func(): select_plane(base_count+j,0) if owned else unlock_variant(j),owned or research_ready(item))
		button(v,"Parent flight trial",func(): trial(i),count("planes",i)>0)
func trial(i: int):
	if count("planes",i)==0: return
	career.active=i
	persist()
	start_battle(0,false,true)
func upgrade_level(i: int,key: String) -> int:
	return int(career.upgrades.get(str(i),{}).get(key,0))
func buy_upgrade(i: int,key: String):
	var n = upgrade_level(i,key)+1
	if n>3 or mastery(i)<[2,5,8][n-1] or career.credits<750*n or career.scrap<15*n: return
	if not career.upgrades.has(str(i)): career.upgrades[str(i)]={}
	career.upgrades[str(i)][key]=n
	career.credits-=750*n
	career.scrap-=15*n
	persist()
	upgrades()
func upgrades():
	var i = int(career.active)
	page("DEVELOPMENT / "+card_name("planes",i))
	button(root,"Back",archive)
	label(root,"Mastery %d/10 | %d CR | %d scrap" % [mastery(i),career.credits,career.scrap])
	for key in ["performance","survivability","systems"]:
		var n = upgrade_level(i,key)+1
		var requirement = [2,5,8][mini(n,3)-1]
		button(root,"%s %d/3 • next %d CR / %d scrap • mastery %d" % [key.capitalize(),n-1,750*n,15*n,requirement],func(): buy_upgrade(i,key),n<=3 and mastery(i)>=requirement and career.credits>=750*n and career.scrap>=15*n)
func count(key: String, i: int) -> int:
	if i<0 or i>=data[key].size(): return 0
	if key == "planes": return 1 if career.owned.has(i) or career.owned.has(float(i)) else 0
	return int(career.inventory.get(key+":"+str(i),0))
func rarity(key: String, i: int) -> int:
	if key == "planes": return int(data.rarity[i])
	if key == "weapons": return int(data.weapon_rarity[i])
	if key == "equipment": return int(data.equipment_rarity[i])
	return 0
func card_name(key: String, i: int) -> String:
	var item = data[key][i]
	return str(item.name) if item is Dictionary else str(item[0])
func grant(key: String, i: int):
	if key == "planes":
		if count(key,i)==0: career.owned.append(i)
		else: career.scrap += 10
	else:
		var id = key+":"+str(i)
		career.inventory[id] = count(key,i)+1
func cards():
	page("COLLECTION  /  %d CR  •  %d scrap" % [career.credits,career.scrap])
	var nav = HBoxContainer.new()
	root.add_child(nav)
	button(nav,"Back",home)
	button(nav,"Open pack • 500 CR",open_pack,career.credits>=500)
	button(nav,"Dealership",dealer)
	var tabs = HBoxContainer.new()
	root.add_child(tabs)
	for key in ["planes","weapons","equipment","pilots","support","maneuvers"]:
		button(tabs,key.capitalize(),func(): category=key; cards())
	var search = LineEdit.new()
	search.placeholder_text = "Search cards; press Enter"
	search.text = filter_text
	root.add_child(search)
	search.text_submitted.connect(func(t): filter_text=t; cards())
	button(root,"Owned only: "+str(owned_only),func(): owned_only=not owned_only; cards())
	var v = scroll_list()
	for i in range(data[category].size()):
		var key = category
		var name = card_name(key,i)
		var n = count(key,i)
		if owned_only and n==0: continue
		if not name.to_lower().contains(filter_text.to_lower()): continue
		var r = rarity(key,i)
		var panel = PanelContainer.new()
		var style = StyleBoxFlat.new()
		style.bg_color = Color("142131")
		style.border_color = Color(COLORS[r])
		style.set_border_width_all(2)
		panel.add_theme_stylebox_override("panel",style)
		v.add_child(panel)
		var row = HBoxContainer.new()
		panel.add_child(row)
		label(row,"%s | %s | Owned %d%s" % [name,RARITIES[r],n,(" | "+str(card_stats[i].role)) if key=="planes" else ""],18,Color(COLORS[r])).size_flags_horizontal=Control.SIZE_EXPAND_FILL
		if key != "planes":
			var cost = 150+100*r
			button(row,"Buy %d" % cost,func(): buy_card(key,i,cost),career.credits>=cost)
			button(row,"Recycle",func(): recycle(key,i),n>1 and not in_use(key,i))
		else:
			button(row,"Compare",func(): compare(i))
func buy_card(key: String,i: int,cost: int):
	if career.credits<cost: return
	career.credits-=cost
	grant(key,i)
	persist()
	cards()
func in_use(key: String,i: int) -> bool:
	var id = key+":"+str(i)
	for slots in career.loadouts.values():
		if slots.count(id)>=count(key,i): return true
	return false
func recycle(key: String,i: int):
	if count(key,i)<=1 or in_use(key,i): return
	career.inventory[key+":"+str(i)]-=1
	career.scrap+=5+rarity(key,i)*5
	persist()
	cards()
func open_pack():
	if career.credits<500: return
	career.credits-=500
	page("PACK REVEAL  /  3 CARDS")
	for j in range(3):
		var key = ["planes","weapons","equipment","pilots","support","maneuvers"][rng.randi_range(0,5)]
		var limit = base_count if key=="planes" else data[key].size()
		var i = rng.randi_range(0,limit-1)
		for attempt in range(30):
			if rng.randf() < pow(0.55,rarity(key,i)): break
			i=rng.randi_range(0,limit-1)
		grant(key,i)
		label(root,RARITIES[rarity(key,i)]+"  /  "+card_name(key,i),26,Color(COLORS[rarity(key,i)]))
	persist()
	button(root,"Continue",cards)
func dealer():
	page("ROTATING DEALERSHIP  /  %d CR" % career.credits)
	button(root,"Back",cards)
	var v = scroll_list()
	var ids = range(base_count)
	var rotation = RandomNumberGenerator.new()
	rotation.seed = int(career.sorties)+2026
	for j in range(ids.size()-1,0,-1):
		var k = rotation.randi_range(0,j)
		var tmp = ids[j]
		ids[j]=ids[k]
		ids[k]=tmp
	for i in ids.slice(0,12):
		var cost = 600+600*rarity("planes",i)
		button(v,card_name("planes",i)+"  /  %d CR" % cost,func(): career.credits-=cost; grant("planes",i); persist(); dealer(),count("planes",i)==0 and career.credits>=cost)
func compare(i: int):
	page("AIRCRAFT CARD COMPARISON")
	button(root,"Back",cards)
	var v=scroll_list()
	var row=HBoxContainer.new(); v.add_child(row)
	var active=int(career.active)
	stat_card(row,active,card_stats[active].stats,"ACTIVE • STOCK")
	stat_card(row,i,card_stats[i].stats,"SELECTED • STOCK")
func slots_for(i: int) -> Array:
	var id = str(i)
	if not career.loadouts.has(id):
		career.loadouts[id]=[]
		if count("weapons",7)>0 and (data.compatibility[i].has(7) or data.compatibility[i].has(7.0)): career.loadouts[id].append("weapons:7")
		if count("weapons",0)>0 and (data.compatibility[i].has(0) or data.compatibility[i].has(0.0)): career.loadouts[id].append("weapons:0")
	return career.loadouts[id]
func weight(slots: Array) -> int:
	var total = 0
	for id in slots:
		var parts = id.split(":")
		var item = data[parts[0]][int(parts[1])]
		total+=int(item[3] if parts[0]=="weapons" else item[1])
	return total
func loadout():
	var i = int(career.active) if editing_plane<0 else editing_plane
	var p = data.planes[i]
	var slots = slots_for(i)
	page("LOADOUT  /  "+str(p[0]))
	button(root,"Back",(deployment if not pending.is_empty() else home) if editing_plane<0 else squadron)
	var damage = int(career.damage.get(str(i),0))
	button(root,"Repair %d hull • %d CR" % [damage,damage*2],func(): career.credits-=damage*2; career.damage[str(i)]=0; persist(); loadout(),damage>0 and career.credits>=damage*2)
	label(root,"Payload %d/%d  |  Slots %d/%d" % [weight(slots),p[2],slots.size(),p[3]])
	var v = scroll_list()
	for j in range(slots.size()):
		var parts = slots[j].split(":")
		button(v,"Remove "+card_name(parts[0],int(parts[1])),func(): slots.remove_at(j); persist(); loadout())
	for key in ["weapons","equipment"]:
		for j in range(data[key].size()):
			var id = key+":"+str(j)
			if count(key,j)<=slots.count(id): continue
			if key=="weapons" and not data.compatibility[i].has(j) and not data.compatibility[i].has(float(j)): continue
			var w = weight([id])
			button(v,"Equip "+card_name(key,j),func(): slots.append(id); persist(); loadout(),slots.size()<int(p[3]) and weight(slots)+w<=int(p[2]))
func stat_card(parent: Node, i: int, values: Dictionary, caption: String):
	var panel=PanelContainer.new()
	var style=StyleBoxFlat.new()
	style.bg_color=Color("142131")
	style.border_color=Color(COLORS[rarity("planes",i)])
	style.set_border_width_all(2)
	style.set_corner_radius_all(8)
	style.content_margin_left=12; style.content_margin_right=12
	style.content_margin_top=8; style.content_margin_bottom=8
	panel.add_theme_stylebox_override("panel",style)
	panel.size_flags_horizontal=Control.SIZE_EXPAND_FILL
	parent.add_child(panel)
	var v=VBoxContainer.new()
	panel.add_child(v)
	label(v,caption,14,Color("94a3b8"))
	label(v,card_name("planes",i),22,Color(COLORS[rarity("planes",i)]))
	var image=TextureRect.new()
	image.texture=load("res://art/"+str(card_stats[i].role).to_lower()+".svg")
	image.custom_minimum_size=Vector2(0,110)
	image.expand_mode=TextureRect.EXPAND_IGNORE_SIZE
	image.stretch_mode=TextureRect.STRETCH_KEEP_ASPECT_CENTERED
	v.add_child(image)
	label(v,str(card_stats[i].role)+" • "+RARITIES[rarity("planes",i)],16)
	var grid=GridContainer.new(); grid.columns=2; v.add_child(grid)
	for k in Sim.ATTRS:
		label(grid,k.capitalize(),15)
		label(grid,"%.0f" % float(values[k]),15,Color("7dd3fc"))
func deck_for(i: int, leader: bool) -> Dictionary:
	var p=data.planes[i]
	var damage=int(career.damage.get(str(i),0))
	var pilot={}; var support={}; var maneuvers=[]; var ability={}
	if leader:
		if int(career.pilot)>=0:
			pilot=data.pilots[int(career.pilot)].duplicate()
			pilot.level=mini(5,int(career.pilot_wins.get(str(int(career.pilot)),0)/3))
		if int(career.support_card)>=0: support=data.support[int(career.support_card)]
		for j in career.maneuver_deck: maneuvers.append(data.maneuvers[int(j)])
	if i>=base_count: ability=variants[i-base_count].ability
	var adjusted=Sim.adjusted(card_stats[i].stats,slots_for(i),data,career.upgrades.get(str(i),{}),mastery(i),1.0-float(damage)/float(p[1]),pilot,support,maneuvers,ability)
	return {"id":i,"stats":adjusted,"hull":int(p[1]),"damage":damage}
func mission_for(index: int, campaign: bool, trial_mode: bool, op: Dictionary) -> Dictionary:
	var m=data.missions[index]
	var meta=data.mission_meta[index] if campaign else {}
	var kind="Deep strike" if m[1]=="ground" else "Air superiority"
	if trial_mode: kind="Prototype trial"
	if not op.is_empty(): kind=str(op.kind)
	var contacts=int(op.get("count",m[2]))
	var difficulty=int(career.war.difficulty)
	var weather=str(op.get("weather",meta.get("environment","Clear")))
	var ace=op.get("ace",meta.get("ace",""))
	if ace==null: ace=""
	if str(ace)!="" and op.is_empty(): kind="Ace hunt" if m[1]=="air" else kind
	var challenge=49.0+contacts*4.0+float(difficulty-1)*7.0+(float(index)/5.0 if campaign else 0.0)
	if str(ace)!="": challenge+=3+mini(5,int(career.war.rivals.get(str(ace),{}).get("wins",0)))
	if bool(meta.get("reinforcement",false)) or kind=="Survival": challenge+=4
	return {"index":index,"campaign":campaign,"trial":trial_mode,"op":op.duplicate(true),"name":str(m[0]) if op.is_empty() else kind+" / "+War.REGIONS[int(op.region)],"kind":kind,"weather":weather,"challenge":challenge,"contacts":contacts,"difficulty":difficulty,"ace":str(ace),"duel":false}
func start_battle(index: int, campaign: bool = true, flight_trial: bool = false, op: Dictionary = {}):
	pending=mission_for(index,campaign,flight_trial,op)
	if flight_trial: pending.name="Prototype flight trial"
	if not campaign and not flight_trial and op.is_empty(): pending.name="Repeatable patrol"
	deployment()
func duel_screen():
	page("AIRCRAFT DUEL / PRACTICE")
	button(root,"Back",home)
	label(root,"Select a rival card. Your leader deck faces its stock aircraft rating. No career rewards, damage or inventory changes.",16)
	var v=scroll_list()
	for i in range(data.planes.size()):
		button(v,card_name("planes",i),func(): select_duel(i))
func select_duel(i: int):
	pending={"name":"Duel vs "+card_name("planes",i),"kind":"Duel","challenge":0.0,"weather":"Clear","contacts":1,"difficulty":1,"ace":"","duel":true,"enemy":i,"campaign":false,"trial":false,"op":{},"index":0}
	deployment()
func deployment():
	if pending.is_empty(): home(); return
	page("DEPLOYMENT DECK  /  "+str(pending.name))
	var nav=HBoxContainer.new(); root.add_child(nav)
	button(nav,"Cancel",func(): pending={}; home())
	button(nav,"Hangar",hangar)
	button(nav,"Edit loadout",func(): editing_plane=-1; loadout())
	button(nav,"Squadron / cards",squadron)
	var issue=squadron_issue()
	if pending.duel and not career.wingmen.is_empty(): issue="Remove wingmen for a one-aircraft duel."
	var v=scroll_list()
	label(v,"%s • %s • %d contact(s) • %s" % [pending.kind,pending.weather,pending.contacts,["Normal","Hard","Elite"][int(pending.difficulty)-1]],17)
	if issue!="":
		label(v,issue,20,Color("fbbf24")); return
	var decks=[deck_for(int(career.active),true)]
	for raw in career.wingmen: decks.append(deck_for(int(raw),false))
	var s=Sim.squad_score(decks,str(career.formation))
	var enemy={}
	if pending.duel: enemy=card_stats[int(pending.enemy)].stats
	var prediction=Sim.plan(s,pending,enemy)
	label(v,"WIN CHANCE  %.1f%%     |     DECK %.1f  vs  CHALLENGE %.1f" % [prediction.probability*100,prediction.rating,prediction.challenge],24,Color("7dd3fc"))
	label(v,"Win at least 3 of 5 phases. The preview includes weather, cards, upgrades, condition and formation. All outcomes are computer-resolved.",16)
	var weights=Sim.WEIGHTS.get(pending.kind,{})
	for k in weights: label(v,"%s: %.1f  |  Weight %.0f%%" % [k.capitalize(),s[k],float(weights[k])*100],16)
	for p in prediction.phases: label(v,"%s — %.0f vs %.0f  •  %.0f%%" % [p.name,p.rating,p.target,p.probability*100],16)
	for d in decks:
		label(v,card_name("planes",d.id)+"  |  Condition %d/%d" % [d.hull-d.damage,d.hull],20,Color("7dd3fc"))
		for id in slots_for(d.id):
			var parts=id.split(":"); label(v,"  + "+card_name(parts[0],int(parts[1])),15)
	label(v,"Pilot: "+("None" if int(career.pilot)<0 else card_name("pilots",int(career.pilot))),16)
	label(v,"Support: "+("None" if int(career.support_card)<0 else card_name("support",int(career.support_card))),16)
	for raw in career.maneuver_deck: label(v,"Maneuver: "+card_name("maneuvers",int(raw)),15)
	var row=HBoxContainer.new(); v.add_child(row)
	stat_card(row,decks[0].id,decks[0].stats,"LEADER • ADJUSTED CARD")
	if pending.duel: stat_card(row,int(pending.enemy),enemy,"RIVAL • STOCK CARD")
	button(root,"SIMULATE MISSION  →",func(): run_simulation(prediction,decks))
func run_simulation(prediction: Dictionary, decks: Array):
	if pending.is_empty() or resolving: return
	resolving=true
	var mission=pending.duplicate(true)
	pending={}
	var result=Sim.resolve(prediction,decks,rng)
	var reward=0; var scrap=0
	if not mission.duel:
		career.sorties+=1
		if result.win:
			career.wins+=1
			reward=400+(100*int(mission.difficulty) if not mission.op.is_empty() else 0)+(200 if result.rank=="S" else 0)
			scrap=25 if mission.trial or not mission.op.is_empty() else 10
			career.credits+=reward; career.scrap+=scrap
			if int(career.pilot)>=0:
				var key=str(int(career.pilot)); career.pilot_wins[key]=int(career.pilot_wins.get(key,0))+1
			if mission.campaign and int(mission.index)==int(career.chapter):
				career.chapter=mini(data.missions.size(),int(career.chapter)+1)
				var unlock=data.mission_meta[int(mission.index)].get("reward")
				if unlock!=null: grant("planes",int(unlock))
		for d in decks:
			var id=str(d.id); career.damage[id]=result.damage[id]
			var st=stats(d.id); st.sorties+=1
			if result.win and int(result.damage[id])<int(d.hull):
				st.wins+=1
				if mission.campaign or mission.trial or not mission.op.is_empty(): st.ranked_wins+=1
			career.stats[id]=st
		if not mission.op.is_empty(): War.resolve(career.war,mission.op,result.win,result.rank)
		career.sim_history.append({"mission":mission.name,"rank":result.rank,"win":result.win,"credits":reward,"phases":result.phases})
		if career.sim_history.size()>100: career.sim_history.pop_front()
		persist()
	last_report={"mission":mission,"result":result,"prediction":prediction,"decks":decks,"reward":reward,"scrap":scrap}
	resolving=false
	debrief(0)
func debrief(revealed: int):
	var r=last_report.result
	page("SIMULATION  /  "+str(last_report.mission.name))
	var v=scroll_list()
	label(v,"Pre-deployment probability %.1f%%" % (last_report.prediction.probability*100),17)
	for i in range(r.phases.size()):
		var p=r.phases[i]
		if i>=revealed: label(v,p.name+"  •  awaiting reveal",18,Color("94a3b8")); continue
		label(v,"%s  |  %.0f vs %.0f  |  %s" % [p.name,p.rating,p.target,"PASS" if p.success else "FAIL"],20,Color("4ade80" if p.success else "f87171"))
	if revealed<5:
		var nav=HBoxContainer.new(); root.add_child(nav)
		button(nav,"Reveal next phase",func(): debrief(revealed+1))
		button(nav,"Instant debrief",func(): debrief(5))
		return
	label(v,("MISSION SUCCESS" if r.win else "MISSION FAILED")+"  /  RANK "+str(r.rank),28,Color("4ade80" if r.win else "f87171"))
	label(v,"Phases won: %d/5 • Credits +%d • Scrap +%d" % [r.wins,last_report.reward,last_report.scrap],18)
	for d in last_report.decks:
		var extra=int(r.damage[str(d.id)])-int(d.damage)
		label(v,"%s  |  Hull damage +%d%s" % [card_name("planes",d.id),extra," (practice only)" if last_report.mission.duel else ""],16)
	button(root,"Return to command",home)
func sim_history():
	page("CAREER / SIMULATED SORTIES")
	button(root,"Back",home)
	var v=scroll_list()
	for row in career.sim_history:
		label(v,"%s  |  %s  |  +%d CR" % [row.mission,row.rank,row.credits],19)

func campaign_screen():
	page("CAMPAIGN / %d of %d completed" % [career.chapter,data.missions.size()])
	button(root,"Back",home)
	var v=scroll_list()
	for i in range(data.missions.size()):
		var m=data.missions[i]
		var meta=data.mission_meta[i]
		button(v,"Chapter %s | %02d %s | %s" % [meta.chapter,i+1,m[0],"Complete" if i<int(career.chapter) else "Available" if i==int(career.chapter) else "Locked"],func(): briefing(i,true,{}),i<=int(career.chapter))
func briefing(index: int,campaign: bool,op: Dictionary):
	start_battle(index,campaign,false,op)
func war_screen():
	var w=career.war
	page("THEATER COMMAND / DAY %d" % w.day)
	var nav=HBoxContainer.new()
	root.add_child(nav)
	button(nav,"Back",home)
	button(nav,"Faction: "+w.faction,func(): w.faction="Verdant" if w.faction=="Solari" else "Solari"; persist(); war_screen())
	button(nav,["Normal","Hard","Elite"][int(w.difficulty)-1],func(): w.difficulty=int(w.difficulty)%3+1; persist(); war_screen())
	button(nav,"Rivals / history",war_history)
	label(root,"Reputation: Solari %d | Verdant %d" % [w.rep.Solari,w.rep.Verdant],16)
	var grid=GridContainer.new()
	grid.columns=3
	root.add_child(grid)
	for i in range(6):
		var b=button(grid,"%s\nSolari %d%% / Verdant %d%%" % [War.REGIONS[i],w.control[i],100-int(w.control[i])],func(): selected_region=i; war_screen())
		b.modulate=Color("7dd3fc") if i==selected_region else Color("ffffff")
	var op=War.offers(w)[selected_region]
	label(root,"%s | %s | %s" % [op.kind,op.weather,op.domain])
	button(root,"Brief operation",func(): briefing(0,false,op))
func war_history():
	page("RIVALS / OPERATION HISTORY")
	button(root,"Back",war_screen)
	var v=scroll_list()
	for ace in War.ACES:
		var r=career.war.rivals.get(ace,{"encounters":0,"wins":0})
		label(v,"%s | Encounters %d | Wins %d | Level %d" % [ace,r.encounters,r.wins,mini(5,int(r.wins))])
	for h in career.war.history:
		label(v,"Day %d | %s | %s | %s | %s" % [h.day,h.region,h.kind,h.faction,h.rank],16)

func squadron_issue() -> String:
	if career.wingmen.size()>3: return "Maximum three wingmen."
	if count("planes",int(career.active))==0: return "Leader not owned."
	for key in ["pilots","support"]:
		var selected=int(career["pilot" if key=="pilots" else "support_card"])
		if selected>=0 and count(key,selected)==0: return "Selected card not owned."
	for raw in career.maneuver_deck:
		if count("maneuvers",int(raw))==0: return "Selected maneuver not owned."
	var ids=[int(career.active)]
	for raw in career.wingmen:
		var i=int(raw)
		if ids.has(i) or count("planes",i)==0: return "Choose distinct owned aircraft."
		ids.append(i)
	var used={}
	for i in ids:
		var p=data.planes[i]
		if int(career.damage.get(str(i),0))>=int(p[1]): return "Repair grounded aircraft: "+card_name("planes",i)
		var slots=slots_for(i)
		if slots.size()>int(p[3]) or weight(slots)>int(p[2]): return "Invalid loadout: "+card_name("planes",i)
		for id in slots:
			var parts=id.split(":")
			var j=int(parts[1])
			if count(parts[0],j)<=0: return "Card not owned."
			if parts[0]=="weapons" and not data.compatibility[i].has(j) and not data.compatibility[i].has(float(j)): return "Incompatible weapon"
			used[id]=int(used.get(id,0))+1
			if used[id]>count(parts[0],j): return "Shared inventory shortage: "+card_name(parts[0],j)
	return ""

func squadron():
	page("SQUADRON DECK BUILDER")
	button(root,"Back to deployment" if not pending.is_empty() else "Back",deployment if not pending.is_empty() else home)
	var v=scroll_list()
	label(v,"Leader: "+card_name("planes",int(career.active)))
	var issue=squadron_issue()
	label(v,"Ready" if issue=="" else issue,16,Color("4ade80" if issue=="" else "fbbf24"))
	button(v,"Formation: "+career.formation,func(): career.formation=FORMATIONS[(FORMATIONS.find(career.formation)+1)%4]; persist(); squadron())
	for raw in career.wingmen.duplicate():
		var i=int(raw)
		label(v,"Wingman: "+card_name("planes",i))
		button(v,"Edit loadout / repair",func(): editing_plane=i; loadout())
		button(v,"Remove wingman",func(): career.wingmen.erase(raw); persist(); squadron())
	if career.wingmen.size()<3:
		for raw in career.owned:
			var i=int(raw)
			if i==int(career.active) or career.wingmen.has(i) or career.wingmen.has(float(i)): continue
			button(v,"Add "+card_name("planes",i),func(): career.wingmen.append(i); persist(); squadron())
	for key in ["pilots","support","maneuvers"]:
		button(v,"Select "+key,func(): squadron_cards(key))
	label(v,"Pilot: "+("None" if int(career.pilot)<0 else card_name("pilots",int(career.pilot))))
	label(v,"Support: "+("None" if int(career.support_card)<0 else card_name("support",int(career.support_card))))
	label(v,"Maneuvers: %d/3" % career.maneuver_deck.size())
	for slot in ["A","B","C"]:
		button(v,"Save preset "+slot,func(): career.squadron_presets[slot]={"wingmen":career.wingmen.duplicate(),"formation":career.formation,"pilot":career.pilot,"support_card":career.support_card,"maneuver_deck":career.maneuver_deck.duplicate()}; persist(); squadron())
		button(v,"Load preset "+slot,func(): career.merge(career.squadron_presets[slot].duplicate(true),true); persist(); squadron(),career.squadron_presets.has(slot))

func squadron_cards(key: String):
	page("SQUADRON / "+key.capitalize())
	button(root,"Back",squadron)
	var v=scroll_list()
	if key!="maneuvers":
		button(v,"Clear selection",func(): career["pilot" if key=="pilots" else "support_card"]=-1; persist(); squadron_cards(key))
	for i in range(data[key].size()):
		if count(key,i)==0: continue
		var selected=career.maneuver_deck.has(i) or career.maneuver_deck.has(float(i)) if key=="maneuvers" else int(career["pilot" if key=="pilots" else "support_card"])==i
		var detail=""
		if key=="pilots": detail=" | Level %d" % mini(5,int(career.pilot_wins.get(str(i),0)/3))
		button(v,("✓ " if selected else "")+card_name(key,i)+detail,func(): select_squadron_card(key,i),key!="maneuvers" or selected or career.maneuver_deck.size()<3)

func select_squadron_card(key: String,i: int):
	if count(key,i)==0: return
	if key=="maneuvers":
		if career.maneuver_deck.has(i) or career.maneuver_deck.has(float(i)): career.maneuver_deck.erase(i); career.maneuver_deck.erase(float(i))
		elif career.maneuver_deck.size()<3: career.maneuver_deck.append(i)
	else: career["pilot" if key=="pilots" else "support_card"]=i
	persist()
	squadron_cards(key)

