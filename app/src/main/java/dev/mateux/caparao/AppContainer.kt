package dev.mateux.caparao

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.mateux.caparao.data.exporter.ExporterClient
import dev.mateux.caparao.data.diagnostics.CaptureWriter
import dev.mateux.caparao.data.diagnostics.Diagnostics
import dev.mateux.caparao.data.diagnostics.FanOutDiagnostics
import dev.mateux.caparao.data.diagnostics.SentryDiagnostics
import dev.mateux.caparao.data.local.BagRecipeAdjustmentRepository
import dev.mateux.caparao.data.local.BrewDatabase
import dev.mateux.caparao.data.local.BrewRepository
import dev.mateux.caparao.data.local.CoffeeBagRepository
import dev.mateux.caparao.data.local.RecipeRepository
import dev.mateux.caparao.data.local.SettingsStore
import dev.mateux.caparao.data.network.LocalNetwork
import dev.mateux.caparao.data.reminder.RatingReminderScheduler
import dev.mateux.caparao.data.scale.AndroidBleTransport
import dev.mateux.caparao.data.scale.ScaleClient
import dev.mateux.caparao.data.scale.ScaleSource
import dev.mateux.caparao.data.watch.AndroidWatchTransport
import dev.mateux.caparao.model.BagRecipeAdjustmentReason
import dev.mateux.caparao.sync.UploadRunner
import dev.mateux.caparao.sync.UploadScheduler
import dev.mateux.caparao.sync.UploadWorker
import dev.mateux.caparao.sync.WorkManagerUploadQueue
import dev.mateux.caparao.ui.AppViewModels
import dev.mateux.caparao.ui.RatingReminderReceiver
import dev.mateux.caparao.ui.brew.BrewViewModel
import dev.mateux.caparao.ui.brews.BrewDetailViewModel
import dev.mateux.caparao.ui.brews.BrewRatingViewModel
import dev.mateux.caparao.ui.brews.BrewSuggestionViewModel
import dev.mateux.caparao.brew.BrewSuggestions
import dev.mateux.caparao.ui.brews.BrewsViewModel
import dev.mateux.caparao.ui.home.HomeViewModel
import dev.mateux.caparao.ui.analytics.AnalyticsViewModel
import dev.mateux.caparao.ui.onboarding.OnboardingViewModel
import dev.mateux.caparao.ui.recipes.RecipeEditorViewModel
import dev.mateux.caparao.ui.coffees.CoffeeAdjustmentViewModel
import dev.mateux.caparao.ui.coffees.CoffeeBagDetailViewModel
import dev.mateux.caparao.ui.coffees.CoffeeBagsViewModel
import dev.mateux.caparao.ui.coffees.CoffeeEditorViewModel
import dev.mateux.caparao.data.label.MlKitLabelRecognizer
import dev.mateux.caparao.ui.recipes.RecipesViewModel
import dev.mateux.caparao.ui.settings.ScaleStatusViewModel
import dev.mateux.caparao.ui.server.ServerViewModel
import dev.mateux.caparao.ui.settings.SettingsViewModel
import dev.mateux.caparao.ui.settings.CaptureViewModel
import dev.mateux.caparao.watch.ScaleTimer
import dev.mateux.caparao.watch.WatchLink
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.SupervisorJob

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val settings = SettingsStore(SettingsStore.open(appContext))

    private val sentry = SentryDiagnostics(
        context = appContext,
        prefs = settings.diagnostics,
        dsn = BuildConfig.SENTRY_DSN,
        environment = if (BuildConfig.DEBUG) "debug" else "release",
        release = "caparao@${BuildConfig.VERSION_NAME}+${BuildConfig.VERSION_CODE}",
        scope = scope,
    )

    private val captureWriter = CaptureWriter(
        directory = appContext.filesDir.resolve("captures"),
        scope = scope,
        monotonicNanos = SystemClock::elapsedRealtimeNanos,
        optedIn = { settings.diagnostics.remoteDiagnostics },
        send = { file, complete, mode -> sentry.sendCapture(file, complete, BuildConfig.VERSION_NAME, mode) },
        appVersion = BuildConfig.VERSION_NAME,
        phoneModel = Build.MODEL,
        androidVersion = Build.VERSION.RELEASE,
        captureEveryBrew = { settings.diagnostics.captureEveryBrew },
        lastSentAt = { settings.diagnostics.lastCaptureSentMs },
        recordSentAt = { settings.diagnostics.lastCaptureSentMs = it },
    )

    init {
        scope.launch(Dispatchers.IO) { captureWriter.refresh() }
        scope.launch { settings.diagnostics.remoteDiagnosticsChanges.collect { enabled -> if (!enabled) captureWriter.clear() } }
    }

    val diagnostics: Diagnostics = FanOutDiagnostics(captureWriter, sentry)

    val database = BrewDatabase.open(appContext)

    val brews = BrewRepository(database.brews()) {
        BrewWidgetProvider.requestRefresh(appContext)
        WeekWidgetProvider.requestRefresh(appContext)
        AnalyticsWidgetProvider.requestRefresh(appContext)
    }

    val recipes = RecipeRepository(database.recipes())

    val coffeeBags = CoffeeBagRepository(database.coffeeBags())
    private val debugHooks = (appContext as CaparaoApplication).debugHooks
    private val labelRecognizer = debugHooks.createLabelRecognizer(appContext)
        ?: MlKitLabelRecognizer(appContext)

    val bagRecipeAdjustments = BagRecipeAdjustmentRepository(database.bagRecipeAdjustments())
    val brewSuggestions = brewSuggestions(recipes, bagRecipeAdjustments)

    private val exporter = ExporterClient()

    private val localNetworkBlocked: suspend (String) -> Boolean = { url -> LocalNetwork.isBlocked(appContext, url) }

    val uploads = UploadScheduler(settings.server, WorkManagerUploadQueue(appContext, UploadWorker::class.java), brews::unsyncedIds)
    private val ratingReminders = RatingReminderScheduler(appContext, RatingReminderReceiver::class.java)

    init {
        scope.launch(Dispatchers.IO) {
            runCatching { ratingReminders.restore() }.onFailure { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, "could not restore the rating reminder", error)
            }
        }
    }

    val uploadRunner = UploadRunner(brews, settings.server, settings.sync, exporter, localNetworkBlocked, diagnostics = diagnostics)

    private val scaleSetup = debugHooks.createScale(appContext, scope)
        ?: ScaleSetup(ScaleClient(AndroidBleTransport(appContext), scope, diagnostics = diagnostics), SystemClock::elapsedRealtime)
    val scale: ScaleSource = scaleSetup.source
    private val brewClock = scaleSetup.clock

    private val scaleTimer = ScaleTimer(scale)

    val watch = WatchLink(AndroidWatchTransport(appContext), scope, scaleTimer, scale)

    private val viewModelFactory: ViewModelProvider.Factory = viewModelFactory {
        initializer {
            HomeViewModel(
                scale, scaleTimer, brews, coffeeBags.bags,
                onSaved = { id ->
                    uploads.brewSaved(id)
                    ratingReminders.update(id, settings.ratingReminder.remindToRate, settings.ratingReminder.ratingReminderDelayMinutes)
                },
                clock = brewClock,
            )
        }
        initializer { OnboardingViewModel(scale) { settings.onboarding.onboardingDone = true } }
        initializer { ScaleStatusViewModel(scale) }
        initializer { SettingsViewModel(settings.guide, settings.ratingReminder, settings.analytics, settings.brew) }
        initializer { CaptureViewModel(captureWriter, settings.diagnostics, BuildConfig.SENTRY_DSN.isNotBlank()) }
        initializer { RecipesViewModel(recipes, brews.brews, settings.brew::setLastRecipeId) }
        initializer { AnalyticsViewModel(brews, coffeeBags.bags, settings.analytics) }
        initializer { CoffeeBagsViewModel(coffeeBags, adjustments = bagRecipeAdjustments, brews = brews.brews) }
        initializer { BrewsViewModel(brews, coffeeBags.bags, settings.sync.syncStatus, uploads::resendUnsynced) }
        initializer { ServerViewModel(settings.server, settings.sync, exporter::check, uploads::resendUnsynced, uploads::serverRemoved, localNetworkBlocked) }
    }

    val viewModels = AppViewModels(
        factory = viewModelFactory,
        brew = { mode ->
            BrewViewModel(
                mode, scale, brews, settings.brew, settings.guide, settings.ratingReminder, recipes, coffeeBags, bagRecipeAdjustments,
                clock = brewClock,
                onSaved = { id ->
                    uploads.brewSaved(id)
                    ratingReminders.update(id, settings.ratingReminder.remindToRate, settings.ratingReminder.ratingReminderDelayMinutes)
                },
                onReminderChanged = { id, enabled ->
                    ratingReminders.update(id, enabled, settings.ratingReminder.ratingReminderDelayMinutes)
                },
                onDiscarded = { id ->
                    uploads.brewDeleted(id)
                    ratingReminders.cancelForBrew(id)
                },
                diagnostics = diagnostics,
            )
        },
        brewDetail = { brewId ->
            BrewDetailViewModel(
                brewId, brews, uploads::brewSaved, coffeeBags,
                onBrewDeleted = { id ->
                    uploads.brewDeleted(id)
                    ratingReminders.cancelForBrew(id)
                },
                recipes = recipes,
            )
        },
        brewRating = { brewId ->
            BrewRatingViewModel(
                brewId, brews, coffeeBags,
                onSaved = { id ->
                    uploads.brewSaved(id)
                    ratingReminders.cancelForBrew(id)
                },
                next = brewSuggestions::afterRating,
            )
        },
        brewSuggestion = { id -> BrewSuggestionViewModel(id, brews, coffeeBags, brewSuggestions, bagRecipeAdjustments) },
        coffeeBag = { id -> CoffeeBagDetailViewModel(id, coffeeBags, brews, recipes, bagRecipeAdjustments) },
        coffeeEditor = { state, form -> CoffeeEditorViewModel(state, form, labelRecognizer) },
        coffeeAdjustment = { target -> CoffeeAdjustmentViewModel(target, coffeeBags, recipes, bagRecipeAdjustments) },
        recipeEditor = { target -> RecipeEditorViewModel(target, recipes) },
        watchBrew = { brew -> watch.attach(brew.watchBrew, brew.watchAlerts) },
    )
}

private const val TAG = "Caparao"

fun brewSuggestions(recipes: RecipeRepository, adjustments: BagRecipeAdjustmentRepository) = BrewSuggestions(
    recipe = recipes::get,
    adjustment = adjustments::get,
    markTuned = { adjustment, changedAt, brewId ->
        adjustments.save(adjustment, changedAt, BagRecipeAdjustmentReason.SUGGESTION, brewId)
    },
)
