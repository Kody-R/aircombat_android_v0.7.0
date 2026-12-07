package aircombat

typealias Ratings = Map<String, Double>
fun Obj.ratings() = mapValues { it.value.num() }
data class Card(val raw: Obj) {
    val id get() = raw.s("id"); val category get() = raw.s("category"); val index get() = raw.i("index")
    val name get() = raw.s("name"); val rarity get() = raw.i("rarity"); val role get() = raw.s("role")
    val collection get() = raw.s("collection"); val classified get() = raw["classified"] == true
    val hull get() = raw.i("hull"); val capacity get() = raw.i("payload_capacity"); val slots get() = raw.i("slot_capacity")
    val weight get() = raw.i("weight"); val stats get() = raw.o("stats").ratings()
    val compatible get() = raw.a("compatible_weapon_ids").map { it.str() }
    val definition get() = raw.o("definition"); val variant get() = raw.o("variant_definition")
    val ability get() = variant.o("ability").takeIf { it.isNotEmpty() }
    val rarityName get() = listOf("Common","Uncommon","Rare","Epic","Legendary","Prototype")[rarity]
}
class Catalog(cardsJson: String, missionsJson: String, rulesJson: String) {
    val cards = Json.parse(cardsJson).arr().map { Card(it.obj()) }
    val byId = cards.associateBy { it.id }
    val planes = cards.filter { it.category == "planes" }.sortedBy { it.index }
    val missions = Json.parse(missionsJson).arr().map { it.obj() }
    val rules = Json.parse(rulesJson).obj()
    val attributes = rules.a("attributes").map { it.str() }
    val weights = rules.o("weights").mapValues { it.value.obj().ratings() }
    val auxiliary = rules.a("auxiliary_weights").map { it.obj().ratings() }
    init {
        require(cards.size == 400 && byId.size == 400 && planes.size == 220)
        require(cards.groupingBy { it.category }.eachCount() == mapOf("planes" to 220,"weapons" to 75,"equipment" to 40,"pilots" to 30,"support" to 15,"maneuvers" to 20))
        require(cards.all { it.id == "${it.category}:${it.index}" && it.rarity in 0..5 })
        require(planes.withIndex().all { (i,p) -> p.index == i && p.stats.keys == attributes.toSet() && p.hull > 0 && p.classified == (i >= 110) && p.compatible.all { byId[it]?.category == "weapons" } })
        require(planes.drop(110).withIndex().all { (i,p) -> p.variant.i("id") == 10000+i && p.variant.i("parent_id") in 0..109 })
        require(missions.size == 50 && missions.withIndex().all { (i,m) -> m.s("id") == "mission:$i" })
        require(weights.size == 13 && attributes.size == 12)
    }
    fun card(id: String) = byId[id] ?: error("Unknown card $id")
    fun plane(id: Int) = planes.getOrNull(id) ?: error("Unknown aircraft $id")
}
