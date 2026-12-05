package dev.mateux.caparao.ui.components

class AppActions(
    val requestBluetoothPermissions: suspend () -> Boolean,
    val bluetoothPermissionGranted: () -> Boolean,
    val enableBluetooth: () -> Unit,
    val openAppSettings: () -> Unit,
    val requestLocalNetwork: suspend () -> Boolean,
    val requestNotificationsPermission: suspend () -> Boolean = { true },
    val notificationsPermissionGranted: () -> Boolean = { true },
)
