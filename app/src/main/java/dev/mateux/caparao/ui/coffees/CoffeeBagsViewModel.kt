package dev.mateux.caparao.ui.coffees

import androidx.lifecycle.ViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewModelScope
import dev.mateux.caparao.data.local.CoffeeBagRepository
import dev.mateux.caparao.data.local.BagRecipeAdjustmentRepository
import dev.mateux.caparao.model.CoffeeBag
import dev.mateux.caparao.model.BagLabelReader
import dev.mateux.caparao.model.LabelLine
import dev.mateux.caparao.ui.components.RecipeForm
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.Normalizer
import java.util.Locale
import java.util.UUID
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

/** A bag as typed in the form; [id] is null for a new one. */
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

    /**
     * Adds [value] as a tasting note when there is room: trimmed, case-insensitive duplicates ignored,
     * six notes at most. Returns this form unchanged when the note is not added.
     */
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

/**
 * The full-screen editor draft is saved with its navigation entry across process death. [filled] is how many fields
 * the last reading filled in, shown once and not saved.
 */
data class LabelDraft(
    val candidates: List<String> = emptyList(),
    val message: LabelMessage? = null,
    val hasRead: Boolean = false,
    val assigned: List<String> = emptyList(),
    val filled: Int = 0,
)

/**
 * The coffee form's steps (#528): Start (adding only: read the label or fill in by hand), then one topic per screen
 * and a review. Only Coffee is required; Origin, Bag and Tasting can be skipped.
 */
enum class CoffeeStep {
    START, COFFEE, ORIGIN, BAG, TASTING, REVIEW;

    val optional: Boolean get() = this == ORIGIN || this == BAG || this == TASTING

    companion object {
        /** The steps on the progress bar: all but Start. */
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

    /** A new coffee, not an edit or another bag of one: it starts on Start and needs a roaster to save. */
    val adding: Boolean = target.id == null && target.sourceBagId == null

    /** Editing opens on Coffee; another bag of a coffee opens on Bag, the rest copied (#495, #528). */
    private val firstStep = when {
        adding -> CoffeeStep.START
        target.sourceBagId != null -> CoffeeStep.BAG
        else -> CoffeeStep.COFFEE
    }
    private val _step = MutableStateFlow(savedState.get<String>("step")?.let(CoffeeStep::valueOf) ?: firstStep)
    val step: StateFlow<CoffeeStep> = _step.asStateFlow()

    /** The step was opened from Review: Next says Done and returns there. */
    private val _fromReview = MutableStateFlow(savedState.get<Boolean>("fromReview") ?: false)
    val fromReview: StateFlow<Boolean> = _fromReview.asStateFlow()

    /** The step moved forward: the screens slide in from the right. */
    var forward: Boolean = true
        private set

    /** Coffee and roaster for a new coffee; an edit keeps a bag saved without a roaster savable. */
    fun coffeeDone(form: BagForm = _form.value): Boolean = form.name.isNotBlank() && (!adding || form.roaster.isNotBlank())

    /** What Save writes: a blank weight takes the usual bag's (#528), so a quick add needs no Bag step. */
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

    /** One step back; false on the first step, where Back leaves the form. A step opened from Review returns there. */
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

    /** A segment of the progress bar: any step once Coffee is filled. */
    fun goTo(target: CoffeeStep) {
        if (target == CoffeeStep.START || target == _step.value || (target != CoffeeStep.COFFEE && !coffeeDone())) return
        show(target, fromReview = false, forward = target.ordinal > _step.value.ordinal)
    }

    /** A card on Review opens its step; Done there comes back. */
    fun editFromReview(target: CoffeeStep) = show(target, fromReview = true, forward = false)

    /** Start's "Fill in by hand", and where the label reading lands. */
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

    /** The "filled from the label" note was shown. */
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

    fun clearLabelMessage() = updateLabelDraft(_labelDraft.value.copy(message = null))
    private fun updateLabelDraft(value: LabelDraft) {
        _labelDraft.value = value
        savedState["labelCandidates"] = Json.encodeToString(value.candidates)
        savedState["labelHasRead"] = value.hasRead
        savedState["labelAssigned"] = Json.encodeToString(value.assigned)
    }
    companion object { val TARGET = object : CreationExtras.Key<BagForm> {} }
}

enum class LabelDestination { COFFEE, ROASTER, COUNTRY, REGION, FARM, VARIETY, PROCESS, TASTING_NOTE }

/** Where a label line can go on each step, in order (#528). */
internal fun labelDestinations(step: CoffeeStep): List<LabelDestination> = when (step) {
    CoffeeStep.COFFEE -> listOf(LabelDestination.COFFEE, LabelDestination.ROASTER)
    CoffeeStep.ORIGIN -> listOf(LabelDestination.COUNTRY, LabelDestination.REGION, LabelDestination.FARM, LabelDestination.VARIETY, LabelDestination.PROCESS)
    CoffeeStep.TASTING -> listOf(LabelDestination.TASTING_NOTE)
    else -> emptyList()
}

/** Whether [destination] still has room for [candidate] in [form]: a blank field, or a tasting note not taken yet. */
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

/** The bag weight people usually buy when nothing else says: 250 g. */
internal const val USUAL_BAG_GRAMS = 250.0

/**
 * The weight a new bag starts from (#528): the newest bag of the same roaster's, else the newest bag's, else
 * [USUAL_BAG_GRAMS]. The roaster's name comes back when the weight is that roaster's, for the line that says so.
 */
internal fun usualBagWeight(bags: List<CoffeeBag>, roaster: String): Pair<Double, String?> {
    val newest = bags.sortedByDescending(CoffeeBag::createdAt)
    val key = roaster.coffeeKey()
    newest.firstOrNull { key.isNotEmpty() && it.roaster?.coffeeKey() == key }?.let { return it.weightGrams to it.roaster }
    return (newest.firstOrNull()?.weightGrams ?: USUAL_BAG_GRAMS) to null
}

/** This form with a blank weight filled from [usualBagWeight]. */
internal fun BagForm.withUsualWeight(bags: List<CoffeeBag>): BagForm =
    if (weight.isNotBlank()) this else copy(weight = RecipeForm.plain(usualBagWeight(bags, roaster).first, Locale.ROOT))

private fun String.labelKey() = Normalizer.normalize(trim(), Normalizer.Form.NFD)
    .replace(Regex("\\p{Mn}+"), "").lowercase(Locale.ROOT)

/** The coffee bags list and persistence operations. */
class CoffeeBagsViewModel(
    private val repository: CoffeeBagRepository,
    private val clock: () -> Long = System::currentTimeMillis,
    private val newId: () -> String = { UUID.randomUUID().toString() },
    private val adjustments: BagRecipeAdjustmentRepository? = null,
) : ViewModel() {
    val bags: StateFlow<List<CoffeeBag>?> = repository.bags.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun save(form: BagForm) {
        if (!form.valid) return
        viewModelScope.launch {
            val bag = form.toModel(clock(), newId)
            if (form.sourceBagId == null) repository.save(bag)
            else repository.openAnotherBag(bag, form.sourceBagId, form.finishSource, clock())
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
