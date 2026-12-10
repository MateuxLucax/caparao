package dev.mateux.caparao.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf

val LocalWallClock = staticCompositionLocalOf<() -> Long> { System::currentTimeMillis }
