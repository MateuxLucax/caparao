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

/** Manual dependency injection: builds the app's long-lived objects once (#95). */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    /** Lives as long as the process: the scale connection outlives screens and is stopped with the activity. */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val settings = SettingsStore(SettingsStore.open(appContext))

    /** Opt-in remote diagnostics (#333); a no-op unless the setting is on and the build carries a DSN. */
    private val sentry = SentryDiagnostics(
        context = appContext,
        prefs = settings.diagnostics,
        dsn = BuildConfig.SENTRY_DSN,
        environment = if (BuildConfig.DEBUG) "debug" else "release",
        release = "caparao@${BuildConfig.VERSION_NAME}+${BuildConfig.VERSION_CODE}",
        scope = scope,
    )

    /** Opt-in BLE and brew lifecycle capture, retained privately only until Sentry confirms delivery. */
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

    /** The seam every producer reports through: the replay capture and, while opted in, Sentry. */
    val diagnostics: Diagnostics = FanOutDiagnostics(captureWriter, sentry)

    /** Public for the screen tests, which empty it between runs. */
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
    val brewSuggestions = BrewSuggestions(recipes, bagRecipeAdjustments)

    private val exporter = ExporterClient()

    /**
     * Whether Android 17 local network protection would block connecting to a URL; used by [uploadRunner] and the
     * server form. Bound to the application context, so ViewModels can hold it.
     */
    private val localNetworkBlocked: suspend (String) -> Boolean = { url -> LocalNetwork.isBlocked(appContext, url) }

    /** Upload jobs, one per brew, only with a server (#100). */
    val uploads = UploadScheduler(settings.server, WorkManagerUploadQueue(appContext, UploadWorker::class.java), brews::unsyncedIds)
    private val ratingReminders = RatingReminderScheduler(appContext, RatingReminderReceiver::class.java)

    init {
        scope.launch(Dispatchers.IO) {
            // A force stop drops the app's alarms too: schedule the pending rating reminder again (#553).
            runCatching { ratingReminders.restore() }.onFailure { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, "could not restore the rating reminder", error)
            }
        }
    }

    /** Used by [UploadWorker]. */
    val uploadRunner = UploadRunner(brews, settings.server, settings.sync, exporter, localNetworkBlocked, diagnostics = diagnostics)

    /** Chosen once at startup; debug variants may provide replay or a scripted source. */
    private val scaleSetup = debugHooks.createScale(appContext, scope)
        ?: ScaleSetup(ScaleClient(AndroidBleTransport(appContext), scope, diagnostics = diagnostics), SystemClock::elapsedRealtime)
    val scale: ScaleSource = scaleSetup.source
    private val brewClock = scaleSetup.clock

    /** Scale mode's timer, driven from Home and the watch. */
    private val scaleTimer = ScaleTimer(scale)

    /** The paired watch, if any (#107); follows one that connects later (#324) and reads [scale] when it starts. */
    val watch = WatchLink(AndroidWatchTransport(appContext), scope, scaleTimer, scale)

    private val viewModelFactory: ViewModelProvider.Factory = viewModelFactory {
        initializer { HomeViewModel(scale, scaleTimer) }
        initializer { OnboardingViewModel(scale) { settings.onboarding.onboardingDone = true } }
        initializer { ScaleStatusViewModel(scale) }
        initializer { SettingsViewModel(settings.guide, settings.ratingReminder, settings.analytics, settings.brew) }
        initializer { CaptureViewModel(captureWriter, settings.diagnostics, BuildConfig.SENTRY_DSN.isNotBlank()) }
        initializer { RecipesViewModel(recipes) }
        initializer { AnalyticsViewModel(brews, coffeeBags.bags, settings.analytics) }
        initializer { CoffeeBagsViewModel(coffeeBags, adjustments = bagRecipeAdjustments) }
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
