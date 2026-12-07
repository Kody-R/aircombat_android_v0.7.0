package aircombat

import kotlin.math.*
import kotlin.random.Random

data class Adjustments(val upgrades: Map<String,Int> = emptyMap(), val mastery: Int = 0, val condition: Double = 1.0, val pilot: Obj? = null, val support: Obj? = null, val maneuvers: List<Obj> = emptyList(), val ability: Obj? = null)
data class Deck(val id: Int, val stats: Ratings, val hull: Int, val damage: Int)
data class Mission(val name: String, val kind: String, val challenge: Double, val weather: String = "Clear", val duel: Boolean = false, val campaignIndex: Int? = null, val difficulty: Int = 1, val contacts: Int = 1, val ace: String = "", val reinforcement: Boolean = false)
data class Phase(val name: String, val rating: Double, val target: Double, val probability: Double)
data class Preview(val phases: List<Phase>, val probability: Double, val rating: Double, val challenge: Double)
data class Outcome(val passes: List<Boolean>, val damage: Map<Int,Int>) {
    val wins get() = passes.count { it }; val win get() = wins >= 3; val rank get() = listOf("D","D","D","B","A","S")[wins]
}
class Engine(val catalog: Catalog) {
    private fun score(s: Ratings, w: Ratings) = w.entries.sumOf { (k,v) -> (s[k] ?: 0.0)*v }
    private fun MutableMap<String,Double>.bump(k: String, v: Double) { this[k] = (this[k] ?: 0.0)+v }
    private fun effect(s: MutableMap<String,Double>, name: String, p: Double) { when(name) {
        "accuracy","focus","lock","scan" -> s.bump("avionics",p)
        "guard","heal" -> s.bump("survivability",p)
        "evade" -> s.bump("agility",p)
        "energy","fuel" -> s.bump("endurance",p)
        "range" -> s.bump("speed",p)
        "damage" -> { s.bump("air_combat",p); s.bump("strike",p*.65) }
        "assist" -> { s.bump("support",p); s.bump("air_combat",p*.5) }
        "equipment" -> s.bump("versatility",p)
    } }
    fun adjusted(base: Ratings, slots: List<String>, a: Adjustments = Adjustments()): Ratings {
        val s = base.toMutableMap()
        for(id in slots) { val c = catalog.card(id); if(c.category == "weapons") {
            val b = (c.raw.i("legacy_damage")*.16+c.raw.i("legacy_ammo")*.6).coerceIn(2.0,12.0)
            if(c.raw.s("domain") in listOf("air","both")) s.bump("air_combat",b)
            if(c.raw.s("domain") in listOf("ground","both")) s.bump("strike",b)
        } else { require(c.category == "equipment"); val n = c.name.lowercase(); val power = (5+2*(if("mk ii" in n) 1 else 0)+2*(if("mk iii" in n) 1 else 0)+4*(if("advanced" in n) 1 else 0)).toDouble()
            when { "radar" in n -> s.bump("avionics",power); "ecm" in n -> {s.bump("stealth",power);s.bump("survivability",power*.5)}; "chaff" in n || "flares" in n -> s.bump("survivability",power); "fuel tank" in n -> s.bump("endurance",power); "targeting pod" in n -> {s.bump("strike",power);s.bump("avionics",power*.5)}; "armor" in n -> {s.bump("survivability",power);s.bump("agility",-2.0)}; "flight computer" in n -> {s.bump("reliability",power);s.bump("versatility",power*.5)}; "recon pod" in n -> {s.bump("avionics",power);s.bump("support",power*.5)}; "engine upgrade" in n -> {s.bump("speed",power);s.bump("agility",power*.5)} }
        } }
        s.bump("speed",2.0*(a.upgrades["performance"] ?: 0)); s.bump("endurance",2.0*(a.upgrades["performance"] ?: 0)); s.bump("survivability",3.0*(a.upgrades["survivability"] ?: 0)); s.bump("avionics",2.0*(a.upgrades["systems"] ?: 0)); s.bump("reliability",a.mastery*.6)
        a.pilot?.let { effect(s,it.s("effect"),5.0+it.i("level")) }; a.support?.let { effect(s,it.s("effect"),8.0) }; a.maneuvers.forEach { effect(s,it.s("effect"),(it.i("power")*.25).coerceIn(2.0,8.0)) }; a.ability?.let { effect(s,it.s("effect"),(it.i("power")*.3).coerceIn(3.0,12.0)) }
        return catalog.attributes.associateWith { ((s[it] ?: 0.0)*(.65+.35*a.condition.coerceIn(0.0,1.0))).coerceIn(0.0,115.0) }
    }
    fun squad(decks: List<Deck>, formation: String = "Balanced"): Ratings { require(decks.size in 1..4); val s = catalog.attributes.associateWith { k -> .65*decks.maxOf { it.stats.getValue(k) }+.35*decks.map { it.stats.getValue(k) }.average()+3*(decks.size-1) }.toMutableMap(); mapOf("Arrow" to "air_combat","Shield" to "survivability","Reserve" to "endurance")[formation]?.let { s.bump(it,4.0) }; return s }
    fun plan(s: Ratings, m: Mission, enemy: Ratings? = null): Preview {
        val w = catalog.weights[m.kind] ?: catalog.weights.getValue("Air superiority")
        fun rating(r: Ratings,i: Int): Double { val p=score(r,w); return if(i==2) p else p*.68+score(r,catalog.auxiliary[i])*.32 }
        val penalty = if(m.weather in listOf("Night","Storm","Interference")) 3 else 0
        val phases = catalog.rules.a("phases").mapIndexed { i,n -> val own=rating(s,i)-penalty; val target=enemy?.let { rating(it,i) } ?: (m.challenge+catalog.rules.a("phase_target_offsets")[i].int()); Phase(n.str(),own,target,(1/(1+exp(-(own-target)/12))).coerceIn(.08,.92)) }
        val dp=DoubleArray(6);dp[0]=1.0; for(p in phases.map { it.probability }) { for(j in 5 downTo 1) dp[j]=dp[j]*(1-p)+dp[j-1]*p;dp[0]*=1-p }
        return Preview(phases,dp.slice(3..5).sum(),score(s,w),enemy?.let { score(it,w) } ?: m.challenge)
    }
    fun resolve(preview: Preview,decks: List<Deck>,draw: ()->Double = {Random.nextDouble()}): Outcome {
        fun next() = draw().also { require(it in 0.0..1.0) }
        val passes=preview.phases.map { next()<it.probability }; val wins=passes.count { it }
        return Outcome(passes,decks.associate { d -> val exposure=(5-wins)*.045+.01+next()*.045; val protection=(d.stats.getValue("survivability")/120).coerceIn(0.0,.9); d.id to min(d.hull,d.damage+floor(d.hull*exposure*(1-protection*.55)+.5).toInt()) })
    }
    fun patrol(difficulty: Int = 1): Mission {
        require(difficulty in 1..3)
        return Mission("Repeatable patrol","Air superiority",49.0+4*catalog.missions[0].i("contacts")+7*(difficulty-1),difficulty=difficulty,contacts=catalog.missions[0].i("contacts"))
    }
    fun campaign(index:Int,difficulty:Int=1,rivals:Obj=emptyMap()):Mission {
        require(index in catalog.missions.indices && difficulty in 1..3)
        val row=catalog.missions[index]; val meta=row.o("metadata");val ace=meta.s("ace");val contacts=row.i("contacts")
        val kind=if(row.s("domain")=="ground") "Deep strike" else if(ace.isNotEmpty()) "Ace hunt" else "Air superiority"
        val reinforcement=meta["reinforcement"]==true
        val challenge=49.0+4*contacts+7*(difficulty-1)+index/5.0+(if(ace.isNotEmpty()) 3+minOf(5,rivals.o(ace).i("wins")) else 0)+(if(reinforcement || kind=="Survival") 4 else 0)
        return Mission(row.s("name"),kind,challenge,meta.s("environment","Clear"),campaignIndex=index,difficulty=difficulty,contacts=contacts,ace=ace,reinforcement=reinforcement)
    }
}
