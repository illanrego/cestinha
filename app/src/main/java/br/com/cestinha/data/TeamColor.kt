package br.com.cestinha.data

private const val GroundRgb = 0x0A0D12
private const val SurfaceHighRgb = 0x1B2532

fun normalizedTeamColor(hex: String): Int {
    val clean = hex.removePrefix("#")
    val parsed = if (clean.length == 6 && clean.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) {
        clean.toIntOrNull(16)
    } else null
    if (parsed == null) return SurfaceHighRgb
    val base = parsed
    return if (contrastRatio(base, GroundRgb) < 1.6) mixWithWhite(base, 0.35) else base
}

fun readableForeground(rgb: Int): Int = if (relativeLuminance(rgb) > 0.42) 0x0A0D12 else 0xF4F7FA

fun contrastRatio(a: Int, b: Int): Double {
    val light = maxOf(relativeLuminance(a), relativeLuminance(b))
    val dark = minOf(relativeLuminance(a), relativeLuminance(b))
    return (light + 0.05) / (dark + 0.05)
}

private fun mixWithWhite(rgb: Int, amount: Double): Int {
    fun channel(shift: Int): Int {
        val value = rgb shr shift and 0xff
        return (value + (255 - value) * amount).toInt().coerceIn(0, 255)
    }
    return (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
}

private fun relativeLuminance(rgb: Int): Double {
    fun channel(shift: Int): Double {
        val value = (rgb shr shift and 0xff) / 255.0
        return if (value <= 0.04045) value / 12.92 else Math.pow((value + 0.055) / 1.055, 2.4)
    }
    return 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
}
