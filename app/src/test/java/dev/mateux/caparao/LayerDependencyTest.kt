package dev.mateux.caparao

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.File

class LayerDependencyTest {
    private val base = "dev.mateux.caparao"

    private val forbiddenLayers = mapOf(
        "model" to listOf("data", "brew", "sync", "ui"),
        "data" to listOf("brew", "sync", "ui"),
        "brew" to listOf("sync", "ui"),
        "sync" to listOf("ui"),
        "watch" to listOf("ui"),
        "ui" to emptyList(),
    )

    private val allowedRoot = mapOf(
        "ui" to setOf("R", "BuildConfig", "WatchMirror"),
    )

    private val allowedRootByFile = mapOf(
        "sync/UploadWorker.kt" to setOf("CaparaoApplication"),
        "ui/MainActivity.kt" to setOf("CaparaoApplication"),
        "ui/RatingReminderNotifications.kt" to setOf("CaparaoApplication"),
    )

    private val uiFeaturePackages = setOf(
        "home", "brew", "brews", "recipes", "coffees", "analytics", "settings", "onboarding", "widget", "server",
    )

    private val uiSharedPackages = setOf("components", "theme", "format")

    private val uiServerPackage = "server"

    private val uiAllowedForFeatures = uiSharedPackages + uiServerPackage

    private val reference = Regex("""\b${Regex.escape(base)}\.([A-Za-z_][\w.]*|\*)""")

    private val viewModelDeclaration = Regex(
        """\bclass\s+(\w+)\s*(?:<[^>]*>)?\s*\(((?:(?!\bclass\b)[\s\S])*?)\)\s*:\s*(?:[\w.]+\.)?[\w.]*ViewModel\s*\(""",
    )

    private val contextParameter = Regex("""\bContext\b""")

    @Test
    fun layersOnlyUseLayersBelowThem() {
        val violations = sources().flatMap { (layer, path, lines) ->
            references(lines).filter { violates(layer, path, it) }.map { "$path uses $base.$it" }
        }
        assertEquals(emptyList<String>(), violations)
    }

    @Test
    fun onlyTheSentryImplementationImportsTheSentrySdk() {
        val sentryImport = Regex("""^\s*import\s+io\.sentry""")
        val root = File("src/main/java")
        val importers = root.walk()
            .filter { it.extension == "kt" }
            .filter { file -> file.readLines().any(sentryImport::containsMatchIn) }
            .map { it.relativeTo(root).invariantSeparatorsPath }
            .toList()

        assertEquals(listOf("dev/mateux/caparao/data/diagnostics/SentryDiagnostics.kt"), importers)
    }

    @Test
    fun ruleCatchesUpwardImportsRootImportsAndFullyQualifiedNames() {
        val lines = listOf(
            "package $base.data.scale",
            "import $base.AppContainer",
            "import $base.model.BrewMode",
            "import $base.brew.EspressoDetector",
            "val x = $base.ui.App::class.java",
            "import $base.*",
        )
        val found = references(lines).filter { violates("data", "data/example/Example.kt", it) }
        assertEquals(listOf("AppContainer", "brew.EspressoDetector", "ui.App", "*"), found)
        assertEquals(listOf("R"), references(listOf("import $base.R")).filter { !violates("ui", "ui/App.kt", it) })
        assertEquals(listOf("R"), references(listOf("import $base.R")).filter { violates("brew", "brew/Example.kt", it) })
    }

    @Test
    fun noViewModelTakesAContext() {
        val violations = sources().flatMap { (_, path, lines) ->
            viewModelsTakingContext(lines.joinToString("\n")).map { name -> "$path: $name takes a Context" }
        }
        assertEquals(emptyList<String>(), violations)
    }

    @Test
    fun viewModelRuleCatchesAContextParameterInAnyConstructorShape() {
        val source = """
            class TakesContext(private val context: Context, private val repository: BrewRepository) : ViewModel() {
            class TakesNoContext(private val repository: BrewRepository) : ViewModel() {
            class TakesContextCallback(
                private val onShare: (Context) -> Unit,
                private val repository: BrewRepository,
            ) : ViewModel() {
        """.trimIndent()
        assertEquals(listOf("TakesContext", "TakesContextCallback"), viewModelsTakingContext(source))
    }

    @Test
    fun uiFeaturesOnlyUseSharedUiAndTheLayersBelow() {
        val violations = uiSources().flatMap { (feature, path, lines) ->
            uiViolations(feature, lines).map { "$path uses $it" }
        }
        assertEquals(emptyList<String>(), violations)
    }

    @Test
    fun uiBoundaryRuleCatchesFeatureToFeatureAndSharedToFeatureImports() {
        val feature = listOf(
            "import $base.ui.brews.NotesForm",
            "import $base.ui.components.ScaleReadout",
            "import $base.ui.server.ServerForm",
            "import $base.data.local.BrewRepository",
            "import $base.ui.App",
        )
        assertEquals(listOf("ui.brews.NotesForm", "ui.App"), uiViolations("brew", feature))
        val shared = listOf(
            "import $base.ui.brew.BrewStep",
            "import $base.data.local.BrewRepository",
            "import $base.sync.UploadScheduler",
            "import $base.ui.theme.Motion",
        )
        assertEquals(listOf("ui.brew.BrewStep", "data.local.BrewRepository", "sync.UploadScheduler"), uiViolations("components", shared))
        assertThrows(IllegalStateException::class.java) { uiViolations("stats", emptyList()) }
    }

    private fun uiViolations(pkg: String, lines: List<String>): List<String> {
        check(pkg in uiFeaturePackages || pkg in uiSharedPackages) { "unknown ui package: $pkg" }
        return references(lines).mapNotNull { referenced ->
            val first = referenced.substringBefore('.')
            when {
                first == "data" || first == "sync" -> referenced.takeIf { pkg in uiSharedPackages }
                first != "ui" -> null
                else -> {
                    val inner = referenced.removePrefix("ui.")
                    val sub = inner.substringBefore('.')
                    val packageReference = sub.firstOrNull()?.isLowerCase() == true
                    val allowed = when {
                        !packageReference -> false
                        pkg in uiFeaturePackages -> sub == pkg || sub in uiAllowedForFeatures
                        pkg in uiSharedPackages -> sub in uiSharedPackages
                        else -> false
                    }
                    referenced.takeUnless { allowed }
                }
            }
        }.toList()
    }

    private fun uiSources(): List<Triple<String, String, List<String>>> {
        val root = File("src/main/java/" + base.replace('.', '/') + "/ui")
        return root.walk().filter { it.extension == "kt" }.mapNotNull { file ->
            val relative = file.relativeTo(root).path
            val pkg = relative.substringBefore(File.separatorChar)
            if (pkg.isEmpty() || !relative.contains(File.separatorChar)) return@mapNotNull null
            Triple(pkg, relative, file.readLines())
        }.toList().also { check(it.isNotEmpty()) { "no ui sources found under $root" } }
    }

    private fun viewModelsTakingContext(source: String): List<String> =
        viewModelDeclaration.findAll(source).mapNotNull { match ->
            val (name, parameters) = match.destructured
            name.takeIf { contextParameter.containsMatchIn(parameters) }
        }.toList()

    private fun sources(): List<Triple<String, String, List<String>>> {
        val root = File("src/main/java/" + base.replace('.', '/'))
        return root.walk().filter { it.extension == "kt" }.mapNotNull { file ->
            val relative = file.relativeTo(root).path
            val layer = relative.substringBefore(File.separatorChar, missingDelimiterValue = "")
            if (layer.isEmpty()) return@mapNotNull null
            Triple(layer, relative, file.readLines())
        }.toList().also { check(it.isNotEmpty()) { "no sources found under $root" } }
    }

    private fun references(lines: List<String>): List<String> = lines
        .filterNot { it.startsWith("package ") }
        .flatMap { line -> reference.findAll(line).map { it.groupValues[1] }.toList() }

    private fun violates(layer: String, path: String, referenced: String): Boolean {
        val first = referenced.substringBefore('.')
        val inRoot = first == "*" || first.first().isUpperCase()
        if (inRoot) return first !in allowedRoot[layer].orEmpty() && first !in allowedRootByFile[path].orEmpty()
        val forbidden = forbiddenLayers[layer] ?: error("unknown layer package '$layer'; add it to the rules")
        return first in forbidden
    }
}
