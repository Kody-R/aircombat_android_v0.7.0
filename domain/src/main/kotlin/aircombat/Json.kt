package aircombat

/** Small strict JSON codec; keeps original fields and requires no runtime dependency. */
typealias Obj = Map<String, Any?>
@Suppress("UNCHECKED_CAST") fun Any?.obj(): Obj = this as? Obj ?: error("Expected JSON object")
fun Any?.arr(): List<Any?> = this as? List<Any?> ?: error("Expected JSON array")
fun Any?.str(): String = this as? String ?: error("Expected string")
fun Any?.num(): Double = (this as? Number)?.toDouble()?.also { require(it.isFinite()) } ?: error("Expected number")
fun Any?.int(): Int = num().let { require(it >= Int.MIN_VALUE && it <= Int.MAX_VALUE && it % 1.0 == 0.0); it.toInt() }
fun Obj.i(k: String, d: Int = 0) = this[k]?.int() ?: d
fun Obj.s(k: String, d: String = "") = this[k]?.str() ?: d
fun Obj.o(k: String) = this[k]?.obj() ?: emptyMap()
fun Obj.a(k: String) = this[k]?.arr() ?: emptyList()
object Json {
    fun parse(s: String): Any? = Parser(s).run { val result = value(); ws(); require(p == s.length) { "Trailing JSON" }; result }
    fun stringify(v: Any?): String = when(v) {
        null -> "null"
        is String -> buildString { append('"'); v.forEach { c -> when(c) { '"' -> append("\\\""); '\\' -> append("\\\\"); '\n' -> append("\\n"); '\r' -> append("\\r"); '\t' -> append("\\t"); else -> if(c.code < 32) append("\\u%04x".format(c.code)) else append(c) } }; append('"') }
        is Boolean -> v.toString()
        is Number -> { require(v.toDouble().isFinite()); v.toString() }
        is Map<*,*> -> v.entries.joinToString(",", "{", "}") { stringify(it.key.toString()) + ":" + stringify(it.value) }
        is Iterable<*> -> v.joinToString(",", "[", "]") { stringify(it) }
        else -> error("Not JSON: $v")
    }
    private class Parser(val s: String) {
        var p = 0; var depth = 0
        fun ws() { while(p < s.length && s[p] in " \n\r\t") p++ }
        fun take(c: Char): Boolean { ws(); if(p < s.length && s[p] == c) { p++; return true }; return false }
        fun expect(c: Char) { require(take(c)) { "Expected $c at $p" } }
        fun value(): Any? { ws(); require(p < s.length); require(++depth <= 64); val v = when(s[p]) {
            '{' -> { p++; val m = linkedMapOf<String,Any?>(); if(!take('}')) { do { ws(); val k = string(); expect(':'); require(!m.containsKey(k)); m[k] = value() } while(take(',')); expect('}') }; m }
            '[' -> { p++; val a = mutableListOf<Any?>(); if(!take(']')) { do { a.add(value()) } while(take(',')); expect(']') }; a }
            '"' -> string()
            't' -> literal("true", true); 'f' -> literal("false", false); 'n' -> literal("null", null)
            else -> { val start = p; while(p < s.length && s[p] in "-+0123456789.eE") p++; val n = s.substring(start,p); require(n.matches(Regex("-?(0|[1-9][0-9]*)(\\.[0-9]+)?([eE][+-]?[0-9]+)?"))); n.toLongOrNull() ?: n.toDouble().also { require(it.isFinite()) } }
        }; depth--; return v }
        fun literal(t: String, v: Any?): Any? { require(s.startsWith(t,p)); p+=t.length; return v }
        fun string(): String { require(p < s.length && s[p++] == '"'); return buildString { while(true) { require(p < s.length); val c=s[p++]; if(c=='"') break; require(c.code>=32); if(c!='\\') append(c) else { require(p<s.length); append(when(val e=s[p++]) { '"','\\','/' -> e; 'b' -> '\b'; 'f' -> '\u000c'; 'n' -> '\n'; 'r' -> '\r'; 't' -> '\t'; 'u' -> { require(p+4<=s.length); s.substring(p,p+4).toInt(16).toChar().also { p+=4 } }; else -> error("Invalid escape") }) } } } }
    }
}
