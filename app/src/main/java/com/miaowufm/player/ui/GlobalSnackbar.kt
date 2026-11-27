package com.miaowufm.player.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.staticCompositionLocalOf

val LocalGlobalSnackbarHost = staticCompositionLocalOf<SnackbarHostState?> { null }
