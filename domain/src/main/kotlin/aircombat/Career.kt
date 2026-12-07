package aircombat

import java.util.UUID

/** Versioned native envelope; legacy keys retained for future features. */
data class Career(val raw: Obj, val revision: Int = 0, val lastResult: Obj? = null) {
    val credits get()=raw.i("credits"); val scrap get()=raw.i("scrap"); val wins get()=raw.i("wins"); val sorties get()=raw.i("sorties")
    val chapter get()=raw.i("chapter")
    val difficulty get()=raw.o("war").i("difficulty",1)
    val campaignRecords get()=raw.o("campaign_records")
    fun campaignRecord(index:Int)=campaignRecords.o("mission:$index")
    val active get()=raw.i("active"); val owned get()=raw.a("owned").map { it.int() }; val inventory get()=raw.o("inventory").mapValues { it.value.int() }
    val pilot get()=raw.i("pilot",-1); val support get()=raw.i("support_card",-1); val maneuvers get()=raw.a("maneuver_deck").map { it.int() }
    val wingmen get()=raw.a("wingmen").map { it.int() }
    val formation get()=raw.s("formation","Balanced")
    val squadIds get()=listOf(active)+wingmen
    val presets get()=raw.o("squadron_presets")
    fun damage(id: Int)=raw.o("damage").i(id.toString())
    fun record(id: Int)=raw.o("stats").o(id.toString())
    fun mastery(id: Int)=minOf(10,record(id).i("wins")/3+record(id).i("sorties")/5)
    fun pilotWins(id: Int)=raw.o("pilot_wins").i(id.toString())
    fun slots(p: Card): List<String> = raw.o("loadouts")[p.index.toString()]?.arr()?.map { it.str() } ?: listOf("weapons:7","weapons:0").filter { it in p.compatible && (inventory[it] ?: 0)>0 }
    fun encode()=Json.stringify(mapOf("native_schema" to 1,"revision" to revision,"career" to raw,"last_result" to lastResult))
    companion object { fun decode(s: String): Career { val j=Json.parse(s).obj(); require(j.i("native_schema")==1) { "Unsupported native save version" }; return Career(j.getValue("career").obj(),j.i("revision"),j["last_result"]?.obj()) }; fun starter(s: String)=Career(Json.parse(s).obj()) }
}
data class Deployment(val id: String, val revision: Int, val mission: Mission,val decks: List<Deck>,val preview: Preview,val pilot: Int,val formation:String) {
    val deck get()=decks.first()
}
class CareerService(val catalog: Catalog, val engine: Engine = Engine(catalog)) {
    private fun requireThat(b:Boolean, message:String) { require(b) { message } }
    fun validateSlots(c: Career,p: Card,slots: List<String>) {
        requireThat(slots.size<=p.slots,"Slot capacity exceeded")
        val cards=slots.map { catalog.card(it) }
        requireThat(cards.all { it.category=="equipment" || (it.category=="weapons" && it.id in p.compatible) },"Incompatible weapon or equipment")
        requireThat(cards.sumOf { it.weight }<=p.capacity,"Payload capacity exceeded")
        requireThat(slots.groupingBy { it }.eachCount().all { (k,n)->n<=(c.inventory[k] ?: 0) },"Not enough inventory copies")
    }
    fun validate(c: Career) {
        require(c.revision>=0 && c.raw.i("schema")==7 && c.credits>=0 && c.scrap>=0 && c.sorties>=0 && c.wins in 0..c.sorties)
        require(c.owned.isNotEmpty() && c.owned.distinct()==c.owned && c.owned.all { it in 0..219 } && c.active in c.owned)
        require(c.inventory.all { (k,v)-> catalog.byId[k]?.let { it.category!="planes" }==true && v in 0..100000 })
        require(c.raw.o("damage").all { (k,v)-> val id=k.toInt(); id in c.owned && v.int() in 0..catalog.plane(id).hull })
        require(c.raw.o("stats").all { (k,v)-> k.toInt() in c.owned && v.obj().let { it.i("sorties")>=0 && it.i("wins") in 0..it.i("sorties") && it.i("ranked_wins") in 0..it.i("wins") } })
        require(c.raw.o("upgrades").all { (k,v)-> k.toInt() in c.owned && v.obj().all { (branch,n)->branch in listOf("performance","survivability","systems") && n.int() in 0..3 } })
        require(c.raw.o("pilot_wins").all { (k,v)-> k.toInt() in 0..29 && v.int()>=0 })
        require(c.raw.o("war").i("difficulty") in 1..3 && c.raw.i("chapter") in 0..50)
        c.campaignRecords.forEach { (key,value) ->
            val index=catalog.missions.indexOfFirst { it.s("id")==key };require(index in 0..minOf(c.chapter,49))
            val record=value.obj();val attempts=record.i("attempts");val wins=record.i("wins")
            require(attempts>0 && wins in 0..attempts && attempts<=c.sorties && (wins==0 || index<c.chapter))
            require(record.s("best_rank") in (if(wins==0) listOf("D") else listOf("B","A","S")))
            require(record.s("last_rank") in listOf("D","B","A","S") && record.i("last_difficulty") in 1..3)
        }
        validateRoster(c,c.wingmen,c.formation,c.active)
        c.presets.forEach { (key,value) ->
            require(key in PRESET_KEYS); val p=value.obj()
            validateRoster(c,p.a("wingmen").map { it.int() },p.s("formation"),null)
            validateCrew(c,p.i("pilot",-1),p.i("support_card",-1),p.a("maneuver_deck").map { it.int() })
        }
        require(c.raw.a("sim_history").size<=100)
        c.raw.o("loadouts").forEach { (k,v)->val p=catalog.plane(k.toInt());require(p.index in c.owned);validateSlots(c,p,v.arr().map { it.str() }) }
        validateCrew(c,c.pilot,c.support,c.maneuvers)
        if (c.raw.containsKey("last_pack")) {
            require(c.raw.a("last_pack").size == Economy.PACK_SIZE)
            c.raw.a("last_pack").forEach { row -> val r = row.obj(); val card = catalog.card(r.s("card_id")); require(!card.classified && r["duplicate_aircraft"] is Boolean && (r["duplicate_aircraft"] != true || card.category == "planes")) }
        }
        c.lastResult?.let { r -> require(r.s("id").isNotBlank() && r.a("passes").size==5 && r.a("passes").all { it is Boolean } && r.i("aircraft") in c.owned && r.i("damage") in 0..catalog.plane(r.i("aircraft")).hull && r.i("credits")>=0 && r.i("scrap")>=0); r.s("name");r.s("rank")
            if(r.containsKey("aircraft_damage")) {
                val damages=r.o("aircraft_damage"); val ids=r.a("squadron").map { it.int() }
                require(ids.size in 1..4 && ids.distinct()==ids && ids.first()==r.i("aircraft") && ids.all { it in c.owned })
                require(damages.keys==ids.map { it.toString() }.toSet() && damages.all { (k,v)->v.int() in 0..catalog.plane(k.toInt()).hull })
                require(damages.i(r.i("aircraft").toString())==r.i("damage") && r.s("formation") in FORMATIONS)
            }
        }
    }
    private fun validateCrew(c:Career,p:Int,s:Int,m:List<Int>) {
        requireThat(p == -1 || (c.inventory["pilots:$p"] ?: 0)>0,"Pilot not owned")
        requireThat(s == -1 || (c.inventory["support:$s"] ?: 0)>0,"Support not owned")
        requireThat(m.size<=3 && m.distinct()==m && m.all { (c.inventory["maneuvers:$it"] ?: 0)>0 },"Invalid maneuver deck")
    }
    internal fun change(c: Career,raw:Obj,last:Obj?=c.lastResult): Career = Career(raw,Math.addExact(c.revision,1),last).also { validate(it) }
    companion object { val FORMATIONS=listOf("Balanced","Arrow","Shield","Reserve"); val PRESET_KEYS=listOf("A","B","C") }
    private fun validateRoster(c:Career,wingmen:List<Int>,formation:String,leader:Int?) {
        requireThat(formation in FORMATIONS,"Unknown formation")
        requireThat(wingmen.size<=3 && wingmen.distinct()==wingmen && wingmen.all { it in c.owned && it!=leader },"Choose up to three distinct owned wingmen, excluding the leader")
    }
    fun select(c:Career,id:Int):Career {
        require(id in c.owned); if(id==c.active)return c
        // Promoting a wingman swaps the old leader into its position.
        val wingmen=c.wingmen.map { if(it==id)c.active else it }
        return change(c,c.raw+mapOf("active" to id,"wingmen" to wingmen))
    }
    fun roster(c:Career,wingmen:List<Int>,formation:String=c.formation):Career {
        validateRoster(c,wingmen,formation,c.active)
        return change(c,c.raw+mapOf("wingmen" to wingmen.toList(),"formation" to formation))
    }
    fun savePreset(c:Career,key:String):Career {
        require(key in PRESET_KEYS)
        val preset=mapOf("wingmen" to c.wingmen,"formation" to c.formation,"pilot" to c.pilot,"support_card" to c.support,"maneuver_deck" to c.maneuvers)
        return change(c,c.raw+("squadron_presets" to (c.presets+(key to preset))))
    }
    fun loadPreset(c:Career,key:String):Career {
        require(key in PRESET_KEYS);val p=c.presets[key]?.obj() ?: error("Preset $key is empty")
        validateRoster(c,p.a("wingmen").map { it.int() },p.s("formation"),c.active)
        return change(c,c.raw+p.filterKeys { it in setOf("wingmen","formation","pilot","support_card","maneuver_deck") })
    }
    fun deletePreset(c:Career,key:String):Career { require(key in PRESET_KEYS);return change(c,c.raw+("squadron_presets" to (c.presets-key))) }
    fun usage(c:Career,ids:List<Int> = c.squadIds):Map<String,Int> = ids.flatMap { c.slots(catalog.plane(it)) }.groupingBy { it }.eachCount()
    fun shortages(c:Career):Map<String,Int> = usage(c).mapValues { (id,n)->n-(c.inventory[id]?:0) }.filterValues { it>0 }
    fun deploymentIssue(c:Career,duel:Boolean=false):String? = runCatching {
        validate(c)
        requireThat(!duel || c.wingmen.isEmpty(),"Remove wingmen for a one-aircraft duel")
        c.squadIds.forEach { id->val p=catalog.plane(id);requireThat(c.damage(id)<p.hull,"Repair grounded aircraft: ${p.name}") }
        val missing=shortages(c);requireThat(missing.isEmpty(),"Shared inventory shortage: "+missing.entries.joinToString { (id,n)->"${catalog.card(id).name} ($n missing)" })
    }.exceptionOrNull()?.message
    fun loadout(c:Career,slots:List<String>,id:Int=c.active):Career {
        require(id in c.owned);val p=catalog.plane(id);validateSlots(c,p,slots)
        val next=change(c,c.raw+("loadouts" to (c.raw.o("loadouts")+(id.toString() to slots.toList()))))
        // Existing draft shortages may be resolved incrementally, but never made worse by adding cards.
        if(id in c.squadIds) { val before=shortages(c);requireThat(shortages(next).all { (k,n)->n<=(before[k]?:0) },"Not enough shared inventory copies") }
        return next
    }
    fun crew(c:Career,p:Int,s:Int,m:List<Int>):Career { validateCrew(c,p,s,m);return change(c,c.raw+mapOf("pilot" to p,"support_card" to s,"maneuver_deck" to m.toList())) }
    fun repair(c:Career,id:Int=c.active):Career { require(id in c.owned);val cost=2*c.damage(id);requireThat(cost>0,"Already airworthy at full hull");requireThat(c.credits>=cost,"Insufficient credits");return change(c,c.raw+mapOf("credits" to c.credits-cost,"damage" to (c.raw.o("damage")+(id.toString() to 0)))) }
    fun deck(c:Career,id:Int=c.active):Deck { require(id in c.owned);val p=catalog.plane(id); val slots=c.slots(p); validateSlots(c,p,slots);validateCrew(c,c.pilot,c.support,c.maneuvers); val d=c.damage(p.index);val leader=id==c.active
        val a=Adjustments(c.raw.o("upgrades").o(p.index.toString()).mapValues { it.value.int() },c.mastery(p.index),(p.hull-d).toDouble()/p.hull,c.pilot.takeIf { leader && it>=0 }?.let { catalog.card("pilots:$it").definition+("level" to minOf(5,c.pilotWins(it)/3)) },c.support.takeIf { leader && it>=0 }?.let { catalog.card("support:$it").definition },if(leader)c.maneuvers.map { catalog.card("maneuvers:$it").definition } else emptyList(),p.ability)
        return Deck(p.index,engine.adjusted(p.stats,slots,a),p.hull,d)
    }
    fun decks(c:Career):List<Deck> = c.squadIds.map { deck(c,it) }
    fun setDifficulty(c:Career,difficulty:Int):Career {
        require(difficulty in 1..3);if(c.difficulty==difficulty)return c
        return change(c,c.raw+("war" to (c.raw.o("war")+("difficulty" to difficulty))))
    }
    fun prepareCampaign(c:Career,index:Int):Deployment {
        requireThat(index in catalog.missions.indices && index<=c.chapter,"Campaign mission locked")
        val issue=deploymentIssue(c);requireThat(issue==null,issue?:"Invalid deployment")
        val ds=decks(c);val m=engine.campaign(index,c.difficulty,c.raw.o("war").o("rivals"))
        return Deployment(UUID.randomUUID().toString(),c.revision,m,ds,engine.plan(engine.squad(ds,c.formation),m),c.pilot,c.formation)
    }
    fun prepare(c:Career,enemy:Int?=null):Deployment {
        val issue=deploymentIssue(c,enemy!=null);requireThat(issue==null,issue?:"Invalid deployment")
        val ds=decks(c); val m=if(enemy==null) engine.patrol(c.raw.o("war").i("difficulty",1)) else Mission("Duel vs ${catalog.plane(enemy).name}","Duel",0.0,duel=true)
        return Deployment(UUID.randomUUID().toString(),c.revision,m,ds,engine.plan(engine.squad(ds,c.formation),m,enemy?.let { catalog.plane(it).stats }),c.pilot,c.formation)
    }
    fun apply(c:Career,d:Deployment,r:Outcome):Career {
        requireThat(c.revision==d.revision && c.squadIds==d.decks.map { it.id } && c.formation==d.formation && c.lastResult?.s("id")!=d.id,"Deployment expired or already applied")
        require(r.passes.size==5 && r.damage.keys==c.squadIds.toSet() && d.decks.all { r.damage.getValue(it.id) in c.damage(it.id)..it.hull })
        if(d.mission.duel) return c
        val campaignIndex=d.mission.campaignIndex
        if(campaignIndex!=null) require(campaignIndex in catalog.missions.indices && campaignIndex<=c.chapter && d.mission==engine.campaign(campaignIndex,c.difficulty,c.raw.o("war").o("rivals")))
        val credits=if(r.win) 400+if(r.rank=="S") 200 else 0 else 0
        val firstClear=r.win && campaignIndex==c.chapter
        val reward=if(firstClear) catalog.missions[campaignIndex!!].o("metadata")["reward"]?.int() else null
        val duplicateReward=reward!=null && reward in c.owned
        val scrap=(if(r.win) 10 else 0)+(if(duplicateReward)10 else 0)
        val updatedStats=c.raw.o("stats").toMutableMap();val updatedDamage=c.raw.o("damage").toMutableMap()
        for(deck in d.decks) {
            val id=deck.id;val damage=r.damage.getValue(id);val rec=c.record(id)
            updatedDamage[id.toString()]=damage
            val survivingWin=r.win && damage<deck.hull
            updatedStats[id.toString()]=rec+mapOf("sorties" to Math.addExact(rec.i("sorties"),1),"wins" to Math.addExact(rec.i("wins"),if(survivingWin) 1 else 0),"ranked_wins" to Math.addExact(rec.i("ranked_wins"),if(survivingWin && campaignIndex!=null)1 else 0))
        }
        val pilotWins=if(r.win && d.pilot>=0) c.raw.o("pilot_wins")+(d.pilot.toString() to Math.addExact(c.pilotWins(d.pilot),1)) else c.raw.o("pilot_wins")
        val result=mapOf("id" to d.id,"name" to d.mission.name,"aircraft" to d.deck.id,"rank" to r.rank,"passes" to r.passes,"damage" to r.damage.getValue(d.deck.id),"credits" to credits,"scrap" to scrap,"probability" to d.preview.probability,"formation" to d.formation,"squadron" to c.squadIds,"aircraft_damage" to r.damage.mapKeys { it.key.toString() },"campaign_index" to campaignIndex,"difficulty" to d.mission.difficulty,"first_clear" to firstClear,"reward_aircraft" to reward,"duplicate_reward" to duplicateReward)
        var raw=c.raw+mapOf("credits" to Math.addExact(c.credits,credits),"scrap" to Math.addExact(c.scrap,scrap),"wins" to Math.addExact(c.wins,if(r.win) 1 else 0),"sorties" to Math.addExact(c.sorties,1),"damage" to updatedDamage,"stats" to updatedStats,"pilot_wins" to pilotWins,"sim_history" to (c.raw.a("sim_history")+listOf(result)).takeLast(100))
        if(campaignIndex!=null) {
            val old=c.campaignRecord(campaignIndex);val ranks=listOf("D","B","A","S")
            val best=ranks[maxOf(ranks.indexOf(old.s("best_rank","D")),ranks.indexOf(r.rank))]
            val record=mapOf("attempts" to Math.addExact(old.i("attempts"),1),"wins" to Math.addExact(old.i("wins"),if(r.win)1 else 0),"best_rank" to best,"last_rank" to r.rank,"last_difficulty" to d.mission.difficulty)
            raw=raw+mapOf("chapter" to if(firstClear)c.chapter+1 else c.chapter,"campaign_records" to (c.campaignRecords+("mission:$campaignIndex" to record)),"owned" to if(reward!=null && !duplicateReward)c.owned+reward else c.owned)
        }
        return change(c,raw,result)
    }
}
