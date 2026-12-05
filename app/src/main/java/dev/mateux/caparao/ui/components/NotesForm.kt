package dev.mateux.caparao.ui.components

import dev.mateux.caparao.model.Brew
import dev.mateux.caparao.model.CoffeeBag

data class NotesForm(
    val coffee: String = "",
    val bagId: String? = null,
    val grind: String = "",
    val temp: String = "",
) {
    val valid: Boolean get() = temp.isBlank() || temp.trim().toIntOrNull() in 1..100

    fun withCoffee(text: String, bags: List<CoffeeBag>) = copy(coffee = text, bagId = bags.find { it.name == text }?.id)

    fun withBag(bag: CoffeeBag) = copy(coffee = bag.name, bagId = bag.id)

    fun applyTo(brew: Brew) = brew.copy(
        coffee = coffee.trim().ifEmpty { null },
        bagId = bagId.takeIf { coffee.isNotBlank() },
        grind = grind.trim().ifEmpty { null },
        waterTempCelsius = temp.trim().toIntOrNull(),
    )

    companion object {
        fun of(brew: Brew) = NotesForm(
            coffee = brew.coffee.orEmpty(),
            bagId = brew.bagId,
            grind = brew.grind.orEmpty(),
            temp = brew.waterTempCelsius?.toString().orEmpty(),
        )
    }
}
