package com.theslarty.cadence.media.morse

/** How quickly and reliably each character is recognised, measured by the drill. */
class CharacterStats(encoded: String = "") {

    private class Entry(var tries: Int, var ms: Double?, var missRate: Double)

    private val _entries = mutableMapOf<Char, Entry>()

    // Worked out when first needed, and again after anything is recorded
    private val _weights = mutableMapOf<Char, Double>()

    init {
        // One "char:tries:ms:missRate" per character; ms is empty until there's a right answer
        encoded.split(' ').forEach { part ->
            val fields = part.split(':')
            val tries = fields.getOrNull(1)?.toIntOrNull()
            val missRate = fields.getOrNull(3)?.toDoubleOrNull()
            if (fields[0].length == 1 && tries != null && missRate != null) {
                _entries[fields[0][0]] = Entry(tries, fields[2].toDoubleOrNull(), missRate)
            }
        }
    }

    @Synchronized
    fun encode(): String = _entries.entries.joinToString(" ") { (c, e) ->
        "$c:${e.tries}:${e.ms ?: ""}:${e.missRate}"
    }

    @Synchronized
    fun recordRight(c: Char, ms: Long) {
        val entry = entryFor(c)
        val capped = ms.coerceIn(0, MAX_MS).toDouble()
        entry.ms = entry.ms?.let { it + SMOOTHING * (capped - it) } ?: capped
        entry.missRate -= SMOOTHING * entry.missRate
        _weights.clear()
    }

    @Synchronized
    fun recordMiss(c: Char) {
        val entry = entryFor(c)
        entry.missRate += SMOOTHING * (1.0 - entry.missRate)
        _weights.clear()
    }

    private fun entryFor(c: Char) = _entries.getOrPut(c) { Entry(0, null, 0.0) }.also { it.tries++ }

    /** How often to play this, relative to a typical character: about 1, and up to 7. */
    @Synchronized
    fun weight(c: Char): Double = _weights.getOrPut(c) { workOutWeight(c) }

    private fun workOutWeight(c: Char): Double {
        val entry = _entries[c] ?: return 1.0
        val typical = typicalMs()
        val ms = entry.ms
        val slowness = if (typical == null || ms == null) 1.0 else ms / typical
        return (slowness * slowness).coerceIn(0.5, 4.0) + 3.0 * entry.missRate
    }

    @Synchronized
    fun weight(text: String): Double {
        var total = 0.0
        var count = 0
        for (c in text) {
            if (c != ' ') {
                total += weight(c)
                count++
            }
        }
        return if (count == 0) 1.0 else total / count
    }

    /** The characters most in need of work, worst first, with their time if there is one. */
    @Synchronized
    fun weakest(count: Int): List<Pair<Char, Long?>> = _entries.entries
        .filter { it.value.tries >= MIN_TRIES }
        .sortedByDescending { weight(it.key) }
        .take(count)
        .map { it.key to it.value.ms?.toLong() }

    private fun typicalMs(): Double? {
        val times = _entries.values.mapNotNull { it.ms }.sorted()
        return if (times.isEmpty()) null else times[times.size / 2].coerceAtLeast(1.0)
    }

    companion object {
        private const val SMOOTHING = 0.3
        private const val MIN_TRIES = 2
        private const val MAX_MS = 5000L
    }
}
