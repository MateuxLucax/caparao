package dev.mateux.caparao.ui.settings

import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import dev.mateux.caparao.R
import dev.mateux.caparao.ui.components.AppActions
import kotlinx.coroutines.launch

/** Nearby devices (Bluetooth): granted or not, re-checked when the app comes back from the system settings. */
@Composable
internal fun PermissionsSection(actions: AppActions) {
    var granted by remember { mutableStateOf(actions.bluetoothPermissionGranted()) }
    LifecycleResumeEffect(Unit) {
        granted = actions.bluetoothPermissionGranted()
        onPauseOrDispose {}
    }
    val scope = rememberCoroutineScope()
    if (!granted) {
        Button(shapes = ButtonDefaults.shapes(), onClick = {
            scope.launch {
                // After a "don't ask again", the request returns at once without a dialog: the settings are the way.
                granted = actions.requestBluetoothPermissions()
                if (!granted) actions.openAppSettings()
            }
        }) { Text(stringResource(R.string.allow_bluetooth)) }
    }
}
