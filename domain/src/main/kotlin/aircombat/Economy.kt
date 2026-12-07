package aircombat

import kotlin.math.pow
import kotlin.random.Random

/** Original Card Command v0.7 economy. Currency is entirely in-game. */
data class PackGrant(val cardId: String, val duplicateAircraft: Boolean)
data class PackPurchase(val career: Career, val grants: List<PackGrant>)
class Economy(private val service: CareerService) {
    private val catalog = service.catalog
    private val categories = listOf("planes", "weapons", "equipment", "pilots", "support", "maneuvers")
    private val pools = categories.map { type -> catalog.cards.filter { it.category == type && !it.classified }.sortedBy { it.index } }
    companion object { const val PACK_COST = 500; const val PACK_SIZE = 3 }
    fun price(card: Card): Int = if (card.category == "planes") 600 + 600 * card.rarity else 150 + 100 * card.rarity
    fun recycleValue(card: Card) = 5 + 5 * card.rarity
    fun dealership(c: Career): List<Card> = pools.first().shuffled(Random(c.sorties.toLong() + 2026L)).take(12)
    fun canBuy(c: Career, card: Card): Boolean = !card.classified && c.credits >= price(card) &&
        if (card.category == "planes") card.index !in c.owned && dealership(c).any { it.id == card.id }
        else (c.inventory[card.id] ?: 0) < 100000
    // A draw chooses its category once, then rerolls only within that category.
    // On the thirtieth rejection, the final rerolled candidate is granted (legacy behavior).
    fun draw(random: Random): Card {
        val pool = pools[random.nextInt(pools.size)]
        var card = pool[random.nextInt(pool.size)]
        repeat(30) {
            if (random.nextDouble() < .55.pow(card.rarity)) return card
            card = pool[random.nextInt(pool.size)]
        }
        return card
    }
    private fun grant(raw: Obj, card: Card): Pair<Obj, PackGrant> {
        require(!card.classified) { "Classified cards require research" }
        if (card.category == "planes") {
            val owned = raw.a("owned").map { it.int() }
            val duplicate = card.index in owned
            return (if (duplicate) raw + ("scrap" to Math.addExact(raw.i("scrap"), 10)) else raw + ("owned" to (owned + card.index))) to PackGrant(card.id, duplicate)
        }
        val inventory = raw.o("inventory")
        return (raw + ("inventory" to (inventory + (card.id to Math.addExact(inventory.i(card.id), 1))))) to PackGrant(card.id, false)
    }
    fun openPack(c: Career, random: Random = Random.Default): PackPurchase {
        service.validate(c)
        require(c.credits >= PACK_COST) { "Insufficient credits for supply pack" }
        var raw = c.raw + ("credits" to c.credits - PACK_COST)
        val grants = List(PACK_SIZE) { val (updated, result) = grant(raw, draw(random)); raw = updated; result }
        raw = raw + ("last_pack" to grants.map { mapOf("card_id" to it.cardId, "duplicate_aircraft" to it.duplicateAircraft) })
        return PackPurchase(service.change(c, raw), grants)
    }
    fun buy(c: Career, id: String): Career {
        val card = catalog.card(id)
        require(canBuy(c, card)) { "Card unavailable, already owned, inventory full or insufficient credits" }
        val (raw, _) = grant(c.raw + ("credits" to c.credits - price(card)), card)
        return service.change(c, raw)
    }
    fun canRecycle(c: Career, card: Card): Boolean {
        if (card.category == "planes") return false
        val copies = c.inventory[card.id] ?: 0
        if (copies <= 1) return false
        // Independent saved loadouts share inventory between solo deployments.
        // Protect implicit default loadouts too, even before they are edited.
        return c.owned.all { id -> c.slots(catalog.plane(id)).count { it == card.id } < copies } &&
            (service.usage(c)[card.id]?:0)<copies
    }
    fun recycle(c: Career, id: String): Career {
        val card = catalog.card(id)
        require(canRecycle(c, card)) { "Keep at least one copy and all copies required by saved loadouts" }
        val inv = c.raw.o("inventory") + (id to (c.inventory.getValue(id) - 1))
        return service.change(c, c.raw + mapOf("inventory" to inv, "scrap" to Math.addExact(c.scrap, recycleValue(card))))
    }
    fun lastPack(c: Career): List<PackGrant> = c.raw.a("last_pack").map { it.obj().let { r -> PackGrant(r.s("card_id"), r["duplicate_aircraft"] == true) } }
    fun canRecover(c: Career): Boolean = c.owned.all { id -> c.damage(id) >= catalog.plane(id).hull && c.credits < 2 * c.damage(id) }
    /** Native anti-softlock provision: only when all owned aircraft are grounded and none can be repaired. */
    fun emergencyRecovery(c: Career): Career {
        require(canRecover(c)) { "Emergency recovery is only available when every aircraft is grounded and no repair is affordable" }
        val id = c.active
        return service.change(c, c.raw + ("damage" to (c.raw.o("damage") + (id.toString() to catalog.plane(id).hull - 1))))
    }
}
