package pl.qbart.trackdog

/**
 * Main screen rules (desktop/tdd/panel.py), checked against shared/vectors.json ("panel").
 *
 * Battery, temperature and satellites come from the last report that has them: firmware trk9 sends them in
 * every 10th report only. The data is live when the radio is connected and the last report is fresh; SNR
 * belongs to live reception, so it is not shown for old data.
 */
object Panel {
    const val FRESH_MS = 10 * 60_000L

    /** [battAge] etc.: ms, null = the value is from the last report itself */
    data class Model(
        val live: Boolean, val snr: Double?,
        val batt: Report?, val battAge: Long?,
        val temp: Report?, val tempAge: Long?,
        val sats: Report?, val satsAge: Long?,
    )

    /** a report stamped this much before the connection started still counts (tracker and phone clocks differ) */
    const val SKEW_MS = 2 * 60_000L

    /**
     * The main screen shows only reports of the current connection: none without a connection, none from an
     * earlier one, none the radio kept in its queue from before. Returns the oldest report time to show,
     * null = show nothing. [sessionStart]: when the connection to the radio chosen now began (ms, 0 = none).
     */
    fun visibleFrom(linkUp: Boolean, demo: Boolean, sessionStart: Long): Long? = when {
        demo -> 0L
        !linkUp || sessionStart <= 0L -> null
        else -> sessionStart - SKEW_MS
    }

    private val LI_ION = listOf(4200 to 100, 4100 to 90, 4000 to 79, 3900 to 66, 3800 to 51,
        3700 to 36, 3600 to 21, 3500 to 10, 3400 to 4, 3300 to 0)

    /** rough charge of a single Li-ion cell (the companion radio's battery) from its voltage, the bridge's curve */
    fun liIonPct(mv: Int): Int {
        if (mv >= LI_ION[0].first) return 100
        for (i in 1 until LI_ION.size) {
            val (v1, p1) = LI_ION[i - 1]
            val (v2, p2) = LI_ION[i]
            if (mv >= v2) return Math.round(p2 + (p1 - p2) * (mv - v2) / (v1 - v2).toFloat())
        }
        return 0
    }

    private fun age(r: Report?, last: Report, now: Long): Long? = if (r == null || r.time == last.time) null else now - r.time

    fun build(last: Report?, batt: Report?, temp: Report?, sats: Report?, linkUp: Boolean, now: Long): Model {
        if (last == null) return Model(false, null, null, null, null, null, null, null)
        val live = linkUp && now - last.time < FRESH_MS
        return Model(live, if (live) last.snr else null, batt, age(batt, last, now), temp, age(temp, last, now),
            sats, age(sats, last, now))
    }
}
