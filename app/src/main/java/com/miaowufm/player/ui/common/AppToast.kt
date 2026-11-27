package com.miaowufm.player.ui.common

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Project-wide short-lived feedback rendered by the app's existing toast overlay. */
object AppToast {
    fun show(host: SnackbarHostState?, scope: CoroutineScope, message: CharSequence) {
        host ?: return
        scope.launch {
            host.currentSnackbarData?.dismiss()
            host.showSnackbar(
                message = message.toString(),
                duration = SnackbarDuration.Short
            )
        }
    }
}
