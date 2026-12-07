package aircombat
import java.io.File
import kotlin.math.abs
object Verification {
    private fun close(a:Double,b:Double){check(abs(a-b)<1e-9){"Expected $b, got $a"}}
    private fun rejected(block:()->Unit){check(runCatching(block).isFailure){"Expected rejection"}}
    fun run(root:File) {
        val data=File(root,"app/src/main/assets/data")
        fun read(name:String)=File(data,"$name.json").readText()
        val catalog=Catalog(read("cards"),read("missions"),read("simulation_rules"));val engine=Engine(catalog);val svc=CareerService(catalog)
        val kit=File(root,"reference/transfer-kit");val source=Json.parse(File(kit,"data/original/card_stats.json").readText()).arr()
        check(source.size==220);source.forEachIndexed { i,row->check(row.obj().o("stats").ratings()==catalog.plane(i).stats) }
        val variants=Json.parse(File(kit,"data/original/secret_variants.json").readText()).arr();variants.forEachIndexed{i,v->check(catalog.plane(i+110).variant==v.obj())}
        listOf("cards","missions","simulation_rules","starter_career").forEach{check(File(data,"$it.json").readBytes().contentEquals(File(kit,"data/portable/$it.json").readBytes()))}
        println("PASS catalog integrity: 400 cards, 220 aircraft, 2640 ratings, 110 complete variants, 50 missions, 13 profiles")
        val fixtures=Json.parse(File(root,"domain/src/test/resources/simulation_vectors.json").readText()).arr()
        for(f in fixtures.map{it.obj()}) {
            val decks=f.a("decks").map { d0->val d=d0.obj();val p=catalog.plane(d.i("id"));val a=d.o("adjustments");val adjustments=Adjustments(a.o("upgrades").mapValues{it.value.int()},a.i("mastery"),a["condition"]?.num()?:1.0,a["pilot"]?.obj(),a["support"]?.obj(),a.a("maneuvers").map{it.obj()},a["ability"]?.obj());Deck(p.index,engine.adjusted(p.stats,d.a("slots").map{it.str()},adjustments),p.hull,d.i("damage")) }
            f.a("expected_decks").forEachIndexed{i,d->d.obj().o("stats").ratings().forEach{(k,v)->close(decks[i].stats.getValue(k),v)}}
            val m=f.o("mission");val mission=Mission(f.s("name"),m.s("kind"),m["challenge"].num(),m.s("weather"));val p=engine.plan(engine.squad(decks,f.s("formation")),mission,f["enemy"]?.obj()?.ratings());val e=f.o("expected_preview")
            close(p.probability,e["probability"].num());close(p.rating,e["rating"].num());close(p.challenge,e["challenge"].num());e.a("phases").forEachIndexed{i,v->val expected=v.obj();val actual=p.phases[i];check(expected.s("name")==actual.name);close(actual.rating,expected["rating"].num());close(actual.target,expected["target"].num());close(actual.probability,expected["probability"].num())}
            println("PASS vector ${f.s("name")}: ${p.probability}")
        }
        val start=Career.starter(read("starter_career"));svc.validate(start);check(start.credits==1500&&start.owned==listOf(0));check(start.slots(catalog.plane(0))==listOf("weapons:7","weapons:0"))
        val d=svc.prepare(start);close(d.preview.probability,.8444120335265575)
        val outcome=engine.resolve(d.preview,listOf(d.deck)){0.0};check(outcome.rank=="S"&&outcome.win)
        val win=svc.apply(start,d,outcome);check(win.credits==2100&&win.scrap==10&&win.wins==1&&win.sorties==1&&win.record(0).i("wins")==1)
        val saved=Career.decode(win.encode());svc.validate(saved);check(saved.encode()==win.encode());rejected{svc.apply(saved,d,outcome)}
        val damaged=svc.apply(start,d,engine.resolve(d.preview,listOf(d.deck)){.99});val repaired=svc.repair(damaged);check(repaired.damage(0)==0&&repaired.credits==damaged.credits-2*damaged.damage(0));rejected{svc.repair(repaired)}
        val duel=svc.prepare(win,219);check(svc.apply(win,duel,engine.resolve(duel.preview,listOf(duel.deck)){.99})==win)
        check(damaged.credits==start.credits&&damaged.scrap==0&&damaged.sorties==1&&damaged.wins==0&&damaged.damage(0)>0)
        val crew=svc.crew(start,0,0,listOf(0));val full=svc.loadout(crew,start.slots(catalog.plane(0))+"equipment:0");check(svc.prepare(full).preview.probability>d.preview.probability)
        rejected{svc.loadout(start,listOf("weapons:0","weapons:0","weapons:0"))};rejected{svc.loadout(start,listOf("planes:0"))};rejected{svc.loadout(start,listOf("weapons:1"))};rejected{svc.loadout(start,List(5){"weapons:0"})};rejected{svc.crew(start,1,-1,emptyList())};rejected{svc.crew(start,-1,-1,listOf(0,0))}
        val grounded=Career(start.raw+("damage" to mapOf("0" to 100)));rejected{svc.prepare(grounded)};rejected{svc.validate(Career(start.raw+("active" to 219)))};rejected{svc.validate(Career(start.raw+("credits" to -1)))};rejected{Career.decode("{\"native_schema\":2}")};rejected{Json.parse("{\"x\":1,\"x\":2}")};rejected{svc.apply(full,d,outcome)}
        var career=start;repeat(5){val deployment=svc.prepare(career);career=svc.apply(career,deployment,engine.resolve(deployment.preview,listOf(deployment.deck)){0.0})};check(career.mastery(0)==2)
        println("PASS career transactions: save round trip, stale/duplicate rejection, win/loss, repairs, duel isolation, crew, invalid loads and mastery")
        val economy=Economy(svc)
        val rng=kotlin.random.Random(2026)
        val categories=mutableMapOf<String,Int>()
        repeat(12000){ val card=economy.draw(rng);check(!card.classified);categories[card.category]=(categories[card.category]?:0)+1 }
        check(categories.size==6&&categories.values.all { it in 1750..2250 })
        val forced=object:kotlin.random.Random(){var indices=0;var acceptance=0;override fun nextBits(bitCount:Int)=0;override fun nextInt(until:Int):Int {indices++;return if(until==6)0 else 109};override fun nextDouble():Double {acceptance++;return .999999}}
        check(economy.draw(forced).id=="planes:109"&&forced.indices==32&&forced.acceptance==30)
        val duplicate=object:kotlin.random.Random(){override fun nextBits(bitCount:Int)=0;override fun nextInt(until:Int)=0;override fun nextDouble()=0.0}
        val pack=economy.openPack(start,duplicate);check(pack.career.credits==1000&&pack.career.scrap==30&&pack.grants.size==3&&pack.grants.all{it.duplicateAircraft&&it.cardId=="planes:0"})
        check(economy.lastPack(Career.decode(pack.career.encode()))==pack.grants)
        check(start.credits==1500&&start.scrap==0)
        val pack2=economy.openPack(start,kotlin.random.Random(123));check(pack2.career.credits==1000&&pack2.grants.size==3&&pack2.career.revision==1)
        val cheap=Career(start.raw+("credits" to 499));rejected{economy.openPack(cheap)}
        val dealer=economy.dealership(start);check(dealer.size==12&&dealer.distinctBy{it.id}.size==12&&dealer.none{it.classified}&&dealer==economy.dealership(start)&&dealer!=economy.dealership(win))
        val rich=Career(start.raw+("credits" to 10000));val offered=dealer.first{it.index!=0};val bought=economy.buy(rich,offered.id);check(offered.index in bought.owned&&bought.credits==rich.credits-economy.price(offered));rejected{economy.buy(bought,offered.id)};rejected{economy.buy(rich,"planes:110")};rejected{economy.buy(rich,catalog.planes.first{it.index!=0&&it.index<110&&it !in dealer}.id)}
        val gear=economy.buy(start,"equipment:0");check(gear.inventory["equipment:0"]==2&&gear.credits==1350);val recycled=economy.recycle(gear,"equipment:0");check(recycled.inventory["equipment:0"]==1&&recycled.scrap==5);rejected{economy.recycle(recycled,"equipment:0")};rejected{economy.recycle(start,"planes:0")}
        val reserved=svc.loadout(start,listOf("weapons:0","weapons:0"));rejected{economy.recycle(reserved,"weapons:0")};check(economy.recycle(start,"weapons:0").inventory["weapons:0"]==1)
        val chosen=svc.select(bought,offered.index);svc.validate(chosen);svc.prepare(chosen)
        val noMoney=Career(grounded.raw+("credits" to 0));check(economy.canRecover(noMoney));val recovered=economy.emergencyRecovery(noMoney);check(recovered.damage(0)==99&&recovered.credits==0);rejected{economy.emergencyRecovery(recovered)};rejected{economy.emergencyRecovery(grounded)};svc.prepare(recovered)
        val expired=svc.prepare(start);rejected{svc.apply(pack.career,expired,engine.resolve(expired.preview,listOf(expired.deck)){0.0})}
        println("PASS economy: category distribution, 30-attempt fallback, duplicate aircraft, persistent pack grants, dealership, purchase restrictions, recycle protection, acquired aircraft deployment, emergency recovery, stale mission rejection")
        // Use a test-only career with four owned aircraft. Real careers acquire them through the Market.
        val compatible=catalog.planes.take(110).filter {it.index!=0 && "weapons:0" in it.compatible}.take(3).map {it.index}
        check(compatible.size==3)
        val four=Career(start.raw+mapOf("owned" to (listOf(0)+compatible),"credits" to 10000))
        svc.validate(four)
        var squad=svc.roster(four,compatible,"Arrow")
        check(squad.squadIds.size==4 && svc.shortages(squad).isNotEmpty())
        rejected{svc.prepare(squad)};rejected{svc.roster(four,listOf(0))};rejected{svc.roster(four,listOf(compatible[0],compatible[0]))};rejected{svc.roster(four,listOf(219))};rejected{svc.roster(four,compatible,"Invalid")}
        rejected{svc.validate(Career(four.raw+("wingmen" to (compatible+0))))}
        // Empty individual wingman loadouts, then allocate exactly two copies across two aircraft.
        compatible.forEach { squad=svc.loadout(squad,emptyList(),it) }
        squad=svc.loadout(squad,listOf("weapons:0"),compatible.first())
        check(svc.shortages(squad).isEmpty() && svc.usage(squad)["weapons:0"]==2)
        rejected{svc.loadout(squad,listOf("weapons:0"),compatible[1])};rejected{economy.recycle(squad,"weapons:0")}
        check(svc.deploymentIssue(squad)==null && svc.deploymentIssue(squad,true)!=null);rejected{svc.prepare(squad,219)}
        val noCrew=svc.decks(squad);squad=svc.crew(squad,0,0,listOf(0));val withCrew=svc.decks(squad)
        check(noCrew.first().stats!=withCrew.first().stats && noCrew.drop(1)==withCrew.drop(1))
        val base=engine.squad(withCrew,"Balanced")
        for(k in catalog.attributes)close(base.getValue(k),.65*withCrew.maxOf{it.stats.getValue(k)}+.35*withCrew.map{it.stats.getValue(k)}.average()+9)
        for((formation,attribute) in mapOf("Arrow" to "air_combat","Shield" to "survivability","Reserve" to "endurance")) {
            val f=svc.roster(squad,compatible,formation);val ds=svc.decks(f);val score=engine.squad(ds,formation)
            catalog.attributes.forEach {k->close(score.getValue(k),base.getValue(k)+if(k==attribute)4.0 else 0.0)}
            close(svc.prepare(f).preview.probability,engine.plan(score,engine.patrol()).probability)
        }
        val preset=svc.savePreset(squad,"A");val altered=svc.crew(svc.roster(preset,emptyList(),"Shield"),-1,-1,emptyList());val restored=svc.loadPreset(Career.decode(altered.encode()),"A")
        check(restored.squadIds==squad.squadIds && restored.formation==squad.formation && restored.pilot==squad.pilot && restored.support==squad.support && restored.maneuvers==squad.maneuvers && Json.stringify(restored.raw.o("loadouts"))==Json.stringify(squad.raw.o("loadouts")))
        check(svc.deletePreset(restored,"A").presets.isEmpty());rejected{svc.loadPreset(restored,"B")};rejected{svc.savePreset(restored,"D")}
        val promoted=svc.select(restored,compatible.first());check(promoted.active==compatible.first() && promoted.wingmen.first()==0 && promoted.squadIds.toSet()==restored.squadIds.toSet());rejected{svc.loadPreset(promoted,"A")}
        val deploy=svc.prepare(restored);check(deploy.decks.size==4)
        val missionWin=engine.resolve(deploy.preview,deploy.decks){0.0};val after=svc.apply(restored,deploy,missionWin)
        check(after.sorties==1&&after.wins==1&&after.credits==restored.credits+600&&after.scrap==restored.scrap+10&&after.pilotWins(0)==1)
        after.squadIds.forEach{id->check(after.record(id).i("sorties")==1&&after.record(id).i("wins")==1&&after.damage(id)==missionWin.damage[id])}
        val roundTrip=Career.decode(after.encode());svc.validate(roundTrip);check(roundTrip.encode()==after.encode()&&roundTrip.lastResult!!.o("aircraft_damage").size==4)
        rejected{svc.apply(after,deploy,missionWin)};rejected{svc.apply(svc.roster(restored,compatible,"Reserve"),deploy,missionWin)};rejected{svc.apply(restored,deploy,missionWin.copy(damage=mapOf(0 to 0)))}
        val victim=compatible.first();val forcedGround=svc.apply(restored,deploy,missionWin.copy(damage=missionWin.damage+(victim to catalog.plane(victim).hull)))
        check(forcedGround.record(victim).i("sorties")==1&&forcedGround.record(victim).i("wins")==0&&forcedGround.wins==1)
        rejected{svc.prepare(forcedGround)};val fixed=svc.repair(forcedGround,victim);check(fixed.damage(victim)==0&&fixed.damage(0)==forcedGround.damage(0)&&fixed.credits==forcedGround.credits-2*catalog.plane(victim).hull);svc.prepare(fixed)
        val loss=svc.apply(restored,deploy,engine.resolve(deploy.preview,deploy.decks){.99});check(loss.credits==restored.credits&&loss.scrap==restored.scrap&&loss.wins==0&&loss.squadIds.all {loss.record(it).i("sorties")==1})
        val solo=svc.roster(restored,emptyList());val practice=svc.prepare(solo,219);check(svc.apply(solo,practice,engine.resolve(practice.preview,practice.decks){0.0})==solo)
        // A v0.2 result has only the legacy leader fields: no migration or destructive rewrite required.
        val legacy=Career(win.raw,win.revision,win.lastResult!!.filterKeys{it !in setOf("formation","squadron","aircraft_damage")});svc.validate(Career.decode(legacy.encode()))
        val secret=Career(start.raw+mapOf("owned" to listOf(0,110),"loadouts" to mapOf("110" to emptyList<String>())))
        val secretSquad=svc.roster(secret,listOf(110));val secretPlane=catalog.plane(110)
        check(svc.deck(secretSquad,110).stats==engine.adjusted(secretPlane.stats,emptyList(),Adjustments(ability=secretPlane.ability)))
        println("PASS squadron: four-aircraft roster, shared shortages, leader-only crew, classified wingman ability, all formations, presets, promotions, per-aircraft results, one mission reward, repairs, stale and duplicate prevention, solo duel and legacy save compatibility")
        val rewards=catalog.missions.mapNotNull { it.o("metadata")["reward"]?.int() };check(rewards.size==8)
        for(i in 0..49) for(diff in 1..3) {
            val row=catalog.missions[i];val meta=row.o("metadata");val ace=meta.s("ace")
            val m=engine.campaign(i,diff);check(m.campaignIndex==i && m.weather==meta.s("environment") && m.ace==ace && m.contacts==row.i("contacts"))
            close(m.challenge,49+4.0*row.i("contacts")+7*(diff-1)+i/5.0+(if(ace.isNotEmpty())3 else 0)+(if(meta["reinforcement"]==true)4 else 0))
            check(m.kind==if(row.s("domain")=="ground")"Deep strike" else if(ace.isNotEmpty())"Ace hunt" else "Air superiority")
        }
        close(engine.campaign(3,1,mapOf("Viper" to mapOf("wins" to 12))).challenge,engine.campaign(3).challenge+5)
        close(svc.prepareCampaign(start,0).preview.probability,.8444120335265575)
        rejected{svc.prepareCampaign(start,1)};rejected{svc.prepareCampaign(start,-1)};rejected{svc.prepareCampaign(start,50)};rejected{svc.setDifficulty(start,4)}
        val cd=svc.prepareCampaign(start,0);val failed=svc.apply(start,cd,Outcome(List(5){false},mapOf(0 to 0)))
        check(failed.chapter==0 && failed.campaignRecord(0).i("attempts")==1 && failed.campaignRecord(0).s("best_rank")=="D")
        val hard=svc.setDifficulty(failed,2);check(hard.difficulty==2);close(svc.prepareCampaign(hard,0).mission.challenge,60.0);rejected{svc.apply(hard,cd,Outcome(List(5){true},mapOf(0 to 0)))}
        var campaign=hard
        fun clear(c:Career,i:Int,passCount:Int=5):Career {val d=svc.prepareCampaign(c,i);return svc.apply(c,d,Outcome(List(5){it<passCount},d.decks.associate{it.id to it.damage}))}
        for(i in 0..49){
            val before=campaign;campaign=clear(campaign,i);check(campaign.chapter==i+1 && campaign.campaignRecord(i).s("best_rank")=="S")
            val reward=catalog.missions[i].o("metadata")["reward"]?.int();if(reward!=null)check(reward in campaign.owned && campaign.lastResult?.i("reward_aircraft")==reward)
            check(campaign.credits==before.credits+600 && campaign.scrap==before.scrap+10)
            campaign=Career.decode(campaign.encode());svc.validate(campaign)
        }
        check(campaign.chapter==50 && campaign.owned.toSet()==(listOf(0)+rewards).toSet() && campaign.record(0).i("ranked_wins")==50)
        val replay=clear(campaign,3,3);check(replay.chapter==50 && replay.owned==campaign.owned && replay.scrap==campaign.scrap+10 && replay.lastResult?.get("first_clear")==false && replay.campaignRecord(3).i("wins")==2 && replay.campaignRecord(3).s("best_rank")=="S" && replay.campaignRecord(3).s("last_rank")=="B")
        val already=Career(start.raw+mapOf("chapter" to 3,"owned" to listOf(0,4)));val dup=clear(already,3);check(dup.owned==already.owned && dup.scrap==20 && dup.lastResult?.get("duplicate_reward")==true)
        val two=svc.roster(Career(start.raw+mapOf("owned" to listOf(0,4),"loadouts" to mapOf("4" to emptyList<String>()))),listOf(4));val twoWin=clear(two,0);check(twoWin.record(0).i("ranked_wins")==1 && twoWin.record(4).i("ranked_wins")==1 && twoWin.credits==2100)
        val groundedWin=svc.apply(start,cd,Outcome(List(5){true},mapOf(0 to catalog.plane(0).hull)));check(groundedWin.chapter==1 && groundedWin.record(0).i("ranked_wins")==0)
        rejected{svc.validate(Career(start.raw+("campaign_records" to mapOf("mission:49" to mapOf("attempts" to 1)))))}
        println("PASS campaign: 150 mission/difficulty constructions, all 50 sequential clears, eight grants, duplicate conversion, replay and best rank, ranked wins, difficulty persistence, stale rejection, save round trips, locked missions and grounded winner")
        println("ALL KOTLIN CHECKS PASSED")
    }
}
fun main(args:Array<String>)=Verification.run(File(args.firstOrNull()?:"."))
