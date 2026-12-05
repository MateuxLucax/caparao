package dev.mateux.caparao.brew

enum class RatioBand { BELOW, AT, ABOVE }

fun ratioBand(ratio: Double?, target: Double): RatioBand {
    if (ratio == null) return RatioBand.AT
    val deviation = (ratio - target) / target
    return when {
        deviation < -0.05 - 1e-9 -> RatioBand.BELOW
        deviation > 0.05 + 1e-9 -> RatioBand.ABOVE
        else -> RatioBand.AT
    }
}
