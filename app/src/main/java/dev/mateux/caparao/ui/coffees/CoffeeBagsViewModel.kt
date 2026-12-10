package dev.mateux.caparao.ui.coffees

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.mateux.caparao.brew.BagLabelReader
import dev.mateux.caparao.data.label.LabelModelUnavailableException
import dev.mateux.caparao.data.label.LabelRecognizer
import dev.mateux.caparao.data.local.BagRecipeAdjustmentRepository
import dev.mateux.caparao.data.local.CoffeeBagRepository
import dev.mateux.caparao.model.CoffeeBag
import dev.mateux.caparao.ui.components.RecipeForm
import java.text.Normalizer
import java.util.Locale
import java.util.UUID
import dev.mateux.caparao.model.Brew
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class BagForm(
    val id: String? = null,
    val name: String = "",
    val roaster: String = "",
    val country: String = "",
    val region: String = "",
    val farm: String = "",
    val variety: String = "",
    val process: String = "",
    val altitudeMeters: String = "",
    val roastedAt: Long? = null,
    val weight: String = "",
    val notes: String = "",
    val finished: Boolean = false,
    val createdAt: Long? = null,
    val tastingNotes: List<String> = emptyList(),
    val sourceBagId: String? = null,
    val finishSource: Boolean = true,
    val copiedAdjustmentCount: Int = 0,
    val caffeineMgPerGram: String = "10",
) {
    val valid: Boolean get() = name.isNotBlank() && RecipeForm.number(weight) != null && caffeineMgPerGram.toIntOrNull() in 1..40

    fun withNote(value: String): BagForm {
        val note = value.trim()
        if (note.isEmpty() || tastingNotes.size >= 6 || tastingNotes.any { it.equals(note, true) }) return this
        return copy(tastingNotes = tastingNotes + note)
    }

    fun toModel(now: Long, newId: () -> String) = CoffeeBag(
        id = id ?: newId(),
        name = name.trim(),
        roaster = roaster.trim().ifEmpty { null },
        country = country.trim().ifEmpty { null }, region = region.trim().ifEmpty { null },
        farm = farm.trim().ifEmpty { null }, variety = variety.trim().ifEmpty { null }, process = process.trim().ifEmpty { null },
        altitudeMeters = altitudeMeters.toIntOrNull()?.takeIf { it in 0..3000 },
        roastedAt = roastedAt,
        weightGrams = requireNotNull(RecipeForm.number(weight)),
        notes = notes.trim().ifEmpty { null },
        finished = finished,
        createdAt = createdAt ?: now,
        tastingNotes = tastingNotes.take(6).map(String::trim).filter(String::isNotEmpty),
        caffeineMgPerGram = caffeineMgPerGram.toIntOrNull()?.takeUnless { it == 10 },
    )

    companion object {
        fun of(bag: CoffeeBag) = BagForm(
            id = bag.id, name = bag.name, roaster = bag.roaster.orEmpty(), country = bag.country.orEmpty(),
            region = bag.region.orEmpty(), farm = bag.farm.orEmpty(), variety = bag.variety.orEmpty(), process = bag.process.orEmpty(),
            altitudeMeters = bag.altitudeMeters?.toString().orEmpty(), roastedAt = bag.roastedAt,
            RecipeForm.plain(bag.weightGrams, java.util.Locale.ROOT), bag.notes.orEmpty(), bag.finished, bag.createdAt, bag.tastingNotes,
            caffeineMgPerGram = bag.caffeineMgPerGram?.toString() ?: "10",
        )
    }
}

data class LabelDraft(
    val candidates: List<String> = emptyList(),
    val message: LabelMessage? = null,
    val hasRead: Boolean = false,
    val assigned: List<String> = emptyList(),
    val filled: Int = 0,
)

enum class CoffeeStep {
    START, COFFEE, ORIGIN, BAG, TASTING, REVIEW;

    val optional: Boolean get() = this == ORIGIN || this == BAG || this == TASTING

    companion object {
        val shown = entries.drop(1)
    }
}
enum class LabelMessage { NOTHING_NEW, COULD_NOT_READ, MODEL_UNAVAILABLE }

class CoffeeEditorViewModel(
    private val savedState: SavedStateHandle,
    target: BagForm = BagForm(),
    private val labelRecognizer: LabelRecognizer = LabelRecognizer { emptyList() },
) : ViewModel() {
    private val _form = MutableStateFlow(savedState.get<String>("form")?.let { Json.decodeFromString<BagForm>(it) } ?: target)
    val form: StateFlow<BagForm> = _form.asStateFlow()
    private val _labelDraft = MutableStateFlow(savedState.get<String>("labelCandidates")?.let { Json.decodeFromString<List<String>>(it) }.orEmpty().let {
        LabelDraft(it, hasRead = savedState.get<Boolean>("labelHasRead") ?: false,
            assigned = savedState.get<String>("labelAssigned")?.let { value -> Json.decodeFromString<List<String>>(value) }.orEmpty())
    })
    val labelDraft: StateFlow<LabelDraft> = _labelDraft.asStateFlow()
    private var opened = _form.value
    val dirty: Boolean get() = _form.value != opened
    fun change(form: BagForm) { _form.value = form; savedState["form"] = Json.encodeToString(form) }
    fun reset(form: BagForm) { opened = form; change(form) }

    val adding: Boolean = target.id == null && target.sourceBagId == null

    private val firstStep = when {
        adding -> CoffeeStep.START
        target.sourceBagId != null -> CoffeeStep.BAG
        else -> CoffeeStep.COFFEE
    }
    private val _step = MutableStateFlow(savedState.get<String>("step")?.let(CoffeeStep::valueOf) ?: firstStep)
    val step: StateFlow<CoffeeStep> = _step.asStateFlow()

    private val _fromReview = MutableStateFlow(savedState.get<Boolean>("fromReview") ?: false)
    val fromReview: StateFlow<Boolean> = _fromReview.asStateFlow()

    var forward: Boolean = true
        private set

    fun coffeeDone(form: BagForm = _form.value): Boolean = form.name.isNotBlank() && (!adding || form.roaster.isNotBlank())

    fun toSave(bags: List<CoffeeBag>, form: BagForm = _form.value): BagForm? =
        form.withUsualWeight(bags).takeIf { it.valid && coffeeDone(form) }

    fun next() {
        val current = _step.value
        when {
            _fromReview.value -> show(CoffeeStep.REVIEW, fromReview = false, forward = true)
            current == CoffeeStep.COFFEE && !coffeeDone() -> Unit
            current != CoffeeStep.REVIEW -> show(CoffeeStep.entries[current.ordinal + 1], fromReview = false, forward = true)
        }
    }

    fun back(): Boolean {
        val current = _step.value
        if (_fromReview.value) {
            show(CoffeeStep.REVIEW, fromReview = false, forward = false)
            return true
        }
        val first = if (adding) CoffeeStep.START else CoffeeStep.COFFEE
        if (current.ordinal <= first.ordinal) return false
        show(CoffeeStep.entries[current.ordinal - 1], fromReview = false, forward = false)
        return true
    }

    fun goTo(target: CoffeeStep) {
        if (target == CoffeeStep.START || target == _step.value || (target != CoffeeStep.COFFEE && !coffeeDone())) return
        show(target, fromReview = false, forward = target.ordinal > _step.value.ordinal)
    }

    fun editFromReview(target: CoffeeStep) = show(target, fromReview = true, forward = false)

    fun startCoffee() { if (_step.value == CoffeeStep.START) show(CoffeeStep.COFFEE, fromReview = false, forward = true) }

    private fun show(target: CoffeeStep, fromReview: Boolean, forward: Boolean) {
        this.forward = forward
        _step.value = target
        _fromReview.value = fromReview
        savedState["step"] = target.name
        savedState["fromReview"] = fromReview
    }

    suspend fun readLabel(photo: java.io.File, knownRoasters: List<String>, knownNotes: List<String>, now: java.time.LocalDate = java.time.LocalDate.now(java.time.ZoneOffset.UTC)) {
        val lines = runCatching { labelRecognizer.recognize(photo) }.getOrElse {
            updateLabelDraft(_labelDraft.value.copy(
                message = if (it is LabelModelUnavailableException) LabelMessage.MODEL_UNAVAILABLE else LabelMessage.COULD_NOT_READ,
                hasRead = true,
            ))
            return
        }
        if (lines.isEmpty()) {
            updateLabelDraft(_labelDraft.value.copy(message = LabelMessage.COULD_NOT_READ, hasRead = true))
            return
        }
        val reading = BagLabelReader.read(lines, knownRoasters, knownNotes, now)
        val current = _form.value
        val next = current.copy(
            weight = current.weight.ifBlank { reading.weightGrams?.let { RecipeForm.plain(it, Locale.ROOT) }.orEmpty() },
            roastedAt = current.roastedAt ?: reading.roastedAt,
            roaster = current.roaster.ifBlank { reading.roaster.orEmpty() },
            tastingNotes = reading.tastingNotes.fold(current) { form, note -> form.withNote(note) }.tastingNotes,
        )
        val oldCandidates = _labelDraft.value.candidates
        val candidates = (oldCandidates + reading.candidates).distinctBy(String::labelKey)
            .filterNot { candidate -> _labelDraft.value.assigned.any { it.labelKey() == candidate.labelKey() } }
        if (next != current) change(next)
        val newCandidates = candidates - oldCandidates.toSet()
        val message = if (next == current && newCandidates.isEmpty()) LabelMessage.NOTHING_NEW else null
        val filled = listOf(next.weight != current.weight, next.roastedAt != current.roastedAt, next.roaster != current.roaster)
            .count { it } + (next.tastingNotes.size - current.tastingNotes.size)
        updateLabelDraft(LabelDraft(candidates, message, hasRead = true, assigned = _labelDraft.value.assigned, filled = filled))
        startCoffee()
    }

    fun clearFilled() { _labelDraft.value = _labelDraft.value.copy(filled = 0) }

    fun assignLabelCandidate(candidate: String, destination: LabelDestination) {
        if (candidate !in _labelDraft.value.candidates) return
        val current = _form.value
        val updated = when (destination) {
            LabelDestination.COFFEE -> current.copy(name = current.name.ifBlank { candidate })
            LabelDestination.ROASTER -> current.copy(roaster = current.roaster.ifBlank { candidate })
            LabelDestination.COUNTRY -> current.copy(country = current.country.ifBlank { candidate })
            LabelDestination.REGION -> current.copy(region = current.region.ifBlank { candidate })
            LabelDestination.FARM -> current.copy(farm = current.farm.ifBlank { candidate })
            LabelDestination.VARIETY -> current.copy(variety = current.variety.ifBlank { candidate })
            LabelDestination.PROCESS -> current.copy(process = current.process.ifBlank { candidate })
            LabelDestination.TASTING_NOTE -> current.withNote(candidate)
        }
        if (updated == current) return
        change(updated)
        updateLabelDraft(_labelDraft.value.copy(
            candidates = _labelDraft.value.candidates - candidate,
            assigned = (_labelDraft.value.assigned + candidate).distinctBy(String::labelKey),
            message = null,
        ))
    }

    private fun updateLabelDraft(value: LabelDraft) {
        _labelDraft.value = value
        savedState["labelCandidates"] = Json.encodeToString(value.candidates)
        savedState["labelHasRead"] = value.hasRead
        savedState["labelAssigned"] = Json.encodeToString(value.assigned)
    }
}

enum class LabelDestination { COFFEE, ROASTER, COUNTRY, REGION, FARM, VARIETY, PROCESS, TASTING_NOTE }

internal fun labelDestinations(step: CoffeeStep): List<LabelDestination> = when (step) {
    CoffeeStep.COFFEE -> listOf(LabelDestination.COFFEE, LabelDestination.ROASTER)
    CoffeeStep.ORIGIN -> listOf(LabelDestination.COUNTRY, LabelDestination.REGION, LabelDestination.FARM, LabelDestination.VARIETY, LabelDestination.PROCESS)
    CoffeeStep.TASTING -> listOf(LabelDestination.TASTING_NOTE)
    else -> emptyList()
}

internal fun BagForm.accepts(destination: LabelDestination, candidate: String): Boolean = when (destination) {
    LabelDestination.COFFEE -> name.isBlank()
    LabelDestination.ROASTER -> roaster.isBlank()
    LabelDestination.COUNTRY -> country.isBlank()
    LabelDestination.REGION -> region.isBlank()
    LabelDestination.FARM -> farm.isBlank()
    LabelDestination.VARIETY -> variety.isBlank()
    LabelDestination.PROCESS -> process.isBlank()
    LabelDestination.TASTING_NOTE -> tastingNotes.size < 6 && tastingNotes.none { it.equals(candidate, ignoreCase = true) }
}

internal const val USUAL_BAG_GRAMS = 250.0

internal fun usualBagWeight(bags: List<CoffeeBag>, roaster: String): Pair<Double, String?> {
    val newest = bags.sortedByDescending(CoffeeBag::createdAt)
    val key = roaster.coffeeKey()
    newest.firstOrNull { key.isNotEmpty() && it.roaster?.coffeeKey() == key }?.let { return it.weightGrams to it.roaster }
    return (newest.firstOrNull()?.weightGrams ?: USUAL_BAG_GRAMS) to null
}

internal fun BagForm.withUsualWeight(bags: List<CoffeeBag>): BagForm =
    if (weight.isNotBlank()) this else copy(weight = RecipeForm.plain(usualBagWeight(bags, roaster).first, Locale.ROOT))

private fun String.labelKey() = Normalizer.normalize(trim(), Normalizer.Form.NFD)
    .replace(Regex("\\p{Mn}+"), "").lowercase(Locale.ROOT)

class CoffeeBagsViewModel(
    private val repository: CoffeeBagRepository,
    private val clock: () -> Long = System::currentTimeMillis,
    private val newId: () -> String = { UUID.randomUUID().toString() },
    private val adjustments: BagRecipeAdjustmentRepository? = null,
    brews: Flow<List<Brew>> = flowOf(emptyList()),
) : ViewModel() {
    val bags: StateFlow<List<CoffeeBag>?> = repository.bags.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val daysLeft: StateFlow<Map<String, Int>> = repository.bags
        .flatMapLatest { all ->
            val open = all.filterNot(CoffeeBag::finished)
            if (open.isEmpty()) flowOf(emptyList())
            else combine(open.map { bag -> repository.useEntries(bag.id).map { entries -> bag to entries.map { it.grams to it.createdAt } } }) { it.toList() }
        }
        .combine(brews) { bags, brews ->
            val now = clock()
            bags.mapNotNull { (bag, used) ->
                estimatedDaysLeft(bag.leftGrams, brews.filter { it.bagId == bag.id }, now, used)?.let { bag.id to it }
            }.toMap()
        }
        .onStart { emit(emptyMap()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    fun save(form: BagForm) {
        if (!form.valid) return
        viewModelScope.launch {
            withContext(NonCancellable) {
                val bag = form.toModel(clock(), newId)
                if (form.sourceBagId == null) repository.save(bag)
                else repository.openAnotherBag(bag, form.sourceBagId, form.finishSource, clock())
            }
        }
    }

    fun now(): Long = clock()
}

internal fun coffeeFieldSuggestions(
    bags: List<CoffeeBag>, query: String, excludingId: String?, field: (CoffeeBag) -> String?,
): List<String> {
    val match = query.coffeeKey()
    if (match.isEmpty()) return emptyList()
    return bags.asSequence().filter { it.id != excludingId }.sortedByDescending(CoffeeBag::createdAt)
        .mapNotNull(field).map(String::trim).filter { it.isNotEmpty() && it.coffeeKey() != match && it.coffeeKey().contains(match) }
        .distinctBy(String::coffeeKey).take(3).toList()
}

internal fun coffeeNoteSuggestions(
    bags: List<CoffeeBag>, defaults: List<String>, selected: List<String>, excludingId: String?,
): List<String> {
    val excluded = selected.mapTo(mutableSetOf(), String::coffeeKey)
    return (bags.asSequence().filter { it.id != excludingId }.sortedByDescending(CoffeeBag::createdAt)
        .flatMap { it.tastingNotes.asSequence() } + defaults.asSequence())
        .map(String::trim).filter(String::isNotEmpty).distinctBy(String::coffeeKey)
        .filterNot { it.coffeeKey() in excluded }.toList()
}

private fun String.coffeeKey() = Normalizer.normalize(this.trim(), Normalizer.Form.NFD)
    .replace(Regex("\\p{Mn}+"), "").lowercase(Locale.ROOT)
