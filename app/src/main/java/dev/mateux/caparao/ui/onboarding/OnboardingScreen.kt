package dev.mateux.caparao.ui.onboarding

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.mateux.caparao.R
import dev.mateux.caparao.model.ScaleState
import dev.mateux.caparao.ui.components.AppActions
import dev.mateux.caparao.ui.components.CookieShape
import dev.mateux.caparao.ui.components.CopyLogButton
import dev.mateux.caparao.ui.components.EnergyBrewSurface
import dev.mateux.caparao.ui.components.ScaleErrorCard
import dev.mateux.caparao.ui.components.ScalePanel
import dev.mateux.caparao.ui.components.scaleHaze
import dev.mateux.caparao.ui.components.HazeState
import dev.mateux.caparao.ui.components.SegmentedProgress
import dev.mateux.caparao.ui.components.SurfaceState
import dev.mateux.caparao.ui.format.label
import dev.mateux.caparao.ui.server.ServerCheck
import dev.mateux.caparao.ui.server.ServerForm
import dev.mateux.caparao.ui.server.ServerViewModel
import dev.mateux.caparao.ui.server.rememberLocalNetworkAccess
import dev.mateux.caparao.ui.theme.Motion
import dev.mateux.caparao.ui.theme.Spacing
import kotlinx.coroutines.launch

enum class OnboardingStep { WELCOME, PERMISSIONS, SCALE, SERVER }

@Composable
fun OnboardingScreen(viewModel: OnboardingViewModel, server: ServerViewModel, actions: AppActions, onFinished: () -> Unit) {
    Surface(Modifier.fillMaxSize()) { Steps(viewModel, server, actions, onFinished) }
}

@Composable
private fun Steps(viewModel: OnboardingViewModel, server: ServerViewModel, actions: AppActions, onFinished: () -> Unit) {
    var step by rememberSaveable { mutableStateOf(OnboardingStep.WELCOME) }
    var url by rememberSaveable { mutableStateOf(server.savedUrl) }
    var token by rememberSaveable { mutableStateOf(server.savedToken) }
    val serverState by server.uiState.collectAsStateWithLifecycle()
    val scaleState by viewModel.uiState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val localNetworkAccess = rememberLocalNetworkAccess(server::isLocalNetworkBlocked, actions)
    val finish = {
        viewModel.finish()
        onFinished()
    }
    if (step == OnboardingStep.WELCOME) {
        Welcome { step = OnboardingStep.PERMISSIONS }
        return
    }
    val setup = OnboardingStep.entries.drop(1)
    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.small), verticalAlignment = Alignment.CenterVertically) {
            IconButton(shapes = IconButtonDefaults.shapes(), onClick = { step = OnboardingStep.entries[step.ordinal - 1] }) {
                Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back))
            }
            SegmentedProgress(setup.size, setup.indexOf(step), Modifier.weight(1f).padding(end = Spacing.large))
        }
        val density = LocalDensity.current
        AnimatedContent(
            step,
            Modifier.weight(1f).fillMaxWidth(),
            transitionSpec = { Motion.springAxisX(targetState.ordinal > initialState.ordinal, density) },
            label = "step",
        ) { shown ->
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.extraLarge, vertical = Spacing.medium),
                verticalArrangement = Arrangement.spacedBy(Spacing.medium),
            ) {
                Text(
                    stringResource(R.string.prep_step_count, setup.indexOf(shown) + 1, setup.size),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                when (shown) {
                    OnboardingStep.WELCOME -> Unit
                    OnboardingStep.PERMISSIONS -> Permissions(actions) { step = OnboardingStep.SCALE }
                    OnboardingStep.SCALE -> ConnectScale(viewModel, actions)
                    OnboardingStep.SERVER -> ServerStep(server, url, { url = it }, token, { token = it }, actions)
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = Spacing.larger, vertical = Spacing.medium),
            horizontalArrangement = Arrangement.spacedBy(Spacing.small),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val skip: (() -> Unit)? = when (step) {
                OnboardingStep.PERMISSIONS -> ({ step = OnboardingStep.SCALE })
                OnboardingStep.SCALE -> if (scaleState.scale is ScaleState.Connected) null else ({ step = OnboardingStep.SERVER })
                else -> if (url.isBlank() && token.isBlank()) finish else null
            }
            if (skip != null) {
                TextButton(shapes = ButtonDefaults.shapes(), onClick = skip, modifier = Modifier.weight(1f).height(56.dp)) { Text(stringResource(R.string.skip)) }
            }
            when {
                step == OnboardingStep.SCALE && skip == null -> Button(
                    shapes = ButtonDefaults.shapes(),
                    onClick = { step = OnboardingStep.SERVER },
                    modifier = Modifier.weight(1f).height(56.dp),
                ) { Text(stringResource(R.string.next)) }
                step == OnboardingStep.SERVER && skip == null -> Button(
                    shapes = ButtonDefaults.shapes(),
                    onClick = {
                        scope.launch {
                            if (!server.checkHost(url, ServerCheck.Save)) return@launch
                            localNetworkAccess(url.trim())
                            if (server.save(url, token)) finish()
                        }
                    },
                    enabled = server.canSave(url, token) && serverState.checking == null && !serverState.urlRefused,
                    modifier = Modifier.weight(1f).height(56.dp),
                ) { Text(stringResource(if (serverState.checking == ServerCheck.Save) R.string.server_checking else R.string.finish)) }
            }
        }
    }
}

@Composable
private fun StepTitle(@StringRes title: Int, @StringRes text: Int) {
    Text(
        stringResource(title),
        Modifier.semantics { heading() },
        style = MaterialTheme.typography.headlineMedium.copy(fontSize = 30.sp, lineHeight = 36.sp),
    )
    Text(stringResource(text), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Welcome(onStart: () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        EnergyBrewSurface(SurfaceState.WAITING, 120.0, 400.0, emptyList(), emptyList(), Modifier.fillMaxSize(), showMark = false)
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(Spacing.extraLarge),
            verticalArrangement = Arrangement.spacedBy(Spacing.medium),
        ) {
            Spacer(Modifier.weight(0.6f))
            Box(Modifier.size(96.dp), contentAlignment = Alignment.Center) {
                CookieShape(Modifier.matchParentSize(), MaterialTheme.colorScheme.primary)
                Icon(painterResource(R.drawable.ic_coffee), null, Modifier.size(44.dp), tint = MaterialTheme.colorScheme.onPrimary)
            }
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            Text(
                stringResource(R.string.welcome_title),
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineMedium.copy(fontSize = 28.sp, lineHeight = 34.sp),
            )
            Text(stringResource(R.string.welcome_text), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
            Button(shapes = ButtonDefaults.shapes(), onClick = onStart, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                Text(stringResource(R.string.get_started), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
private fun Permissions(actions: AppActions, onGranted: () -> Unit) {
    val scope = rememberCoroutineScope()
    var denied by rememberSaveable { mutableStateOf(false) }
    StepTitle(R.string.permissions_title, R.string.permissions_text)
    Button(shapes = ButtonDefaults.shapes(), onClick = {
        scope.launch {
            if (actions.requestBluetoothPermissions()) onGranted() else denied = true
        }
    }, modifier = Modifier.height(56.dp)) { Text(stringResource(R.string.allow_bluetooth)) }
    if (denied) {
        Text(stringResource(R.string.hint_permission_missing), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        TextButton(shapes = ButtonDefaults.shapes(), onClick = actions.openAppSettings) { Text(stringResource(R.string.open_app_settings)) }
    }
}

@Composable
private fun ServerStep(
    server: ServerViewModel,
    url: String,
    onUrlChange: (String) -> Unit,
    token: String,
    onTokenChange: (String) -> Unit,
    actions: AppActions,
) {
    StepTitle(R.string.server_title, R.string.server_text)
    ServerForm(server, url, onUrlChange, token, onTokenChange, actions)
}

@Composable
private fun ConnectScale(viewModel: OnboardingViewModel, actions: AppActions) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { if (state.scale is ScaleState.Failed || state.scale == ScaleState.Idle) viewModel.retry() }
    val scale = state.scale
    StepTitle(R.string.connect_scale_title, if (scale is ScaleState.Connected) R.string.connect_scale_live else R.string.connect_scale_text)
    ScalePanel(state.reading?.weightGrams?.takeIf { scale is ScaleState.Connected }, height = 220.dp, haze = scaleHaze(scale) ?: HazeState.IDLE)
    when (scale) {
        is ScaleState.Connected -> Text(
            stringResource(R.string.scale_connected),
            Modifier.background(MaterialTheme.colorScheme.primary, CircleShape).padding(horizontal = Spacing.large, vertical = Spacing.small),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onPrimary,
        )
        is ScaleState.Failed -> {
            ScaleErrorCard(scale.error, scale.retrying, actions, viewModel::retry)
            CopyLogButton(state.log)
        }
        else -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
            LoadingIndicator(Modifier.size(24.dp))
            Text(stringResource(scale.label), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
