package dev.mateux.caparao.model

data class ScaleReading(
    val weightGrams: Double,
    val flowGramsPerSecond: Double,
    val timerSeconds: Int,
    val overload: Boolean,
)

data class ScaleBattery(val percent: Int, val bars: Int)
