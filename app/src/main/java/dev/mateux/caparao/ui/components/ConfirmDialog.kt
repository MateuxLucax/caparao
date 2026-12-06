package dev.mateux.caparao.ui.components

import androidx.annotation.StringRes
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import dev.mateux.caparao.R

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ConfirmDialog(
    @StringRes title: Int,
    @StringRes confirmLabel: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    @StringRes text: Int? = null,
    destructive: Boolean = false,
    @StringRes dismissLabel: Int = R.string.cancel,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = if (destructive) { { Icon(painterResource(R.drawable.ic_delete), contentDescription = null) } } else null,
        title = { Text(stringResource(title)) },
        text = text?.let { { Text(stringResource(it)) } },
        confirmButton = { TextButton(shapes = ButtonDefaults.shapes(), onClick = onConfirm) { Text(stringResource(confirmLabel)) } },
        dismissButton = { TextButton(shapes = ButtonDefaults.shapes(), onClick = onDismiss) { Text(stringResource(dismissLabel)) } },
    )
}

@Composable
fun ConfirmDialog(
    shown: MutableState<Boolean>,
    @StringRes title: Int,
    @StringRes confirmLabel: Int,
    @StringRes text: Int? = null,
    destructive: Boolean = false,
    @StringRes dismissLabel: Int = R.string.cancel,
    onConfirm: () -> Unit,
) {
    if (shown.value) ConfirmDialog(title, confirmLabel, { shown.value = false; onConfirm() }, { shown.value = false }, text, destructive, dismissLabel)
}
