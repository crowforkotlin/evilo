package crow.evilo.feature.settings

/** Large assets use decimal MB; smaller assets use binary KiB without losing their unit. */
internal fun fontSizeLabel(bytes: Long): String {
    require(bytes >= 0) { "Font size cannot be negative." }
    if (bytes < 1_000_000) return "${(bytes + 1023) / 1024} KiB"
    val tenths = (bytes + 50_000) / 100_000
    return "${tenths / 10}.${tenths % 10} MB"
}
