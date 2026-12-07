package com.example.sample.security

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.sample.security.ui.LockScreen
import com.example.sample.security.ui.WelcomeScreen
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

// NOTE: this file is in package com.example.sample.security, so LockScreenState
// below refers to the sealed interface defined in that same package (Task 7) —
// no import needed.

/**
 * Wraps [content] and shows [LockScreen] until the user authenticates, on
 * cold start and whenever the app returns to the foreground after exceeding
 * [AppLockConfig.backgroundLockTimeout].
 */
@Composable
fun AppLockGate(lockReady: Boolean = true,content: @Composable () -> Unit) {
    val viewModel: AppLockViewModel = koinViewModel()
    val installState: InstallState = koinInject()
    val state by viewModel.lockState.collectAsStateWithLifecycle()
    val sessionOpen by VaultSession.open.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    var welcomeSeen by remember { mutableStateOf(installState.welcomeSeen()) }

    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) {
                viewModel.onAppForegrounded()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(sessionOpen) {
        if (!sessionOpen) viewModel.onVaultKeyMissing()
    }

    if (!lockReady) {
        return
    }

    if (!welcomeSeen && state is LockScreenState.ChooseUnlock) {
        WelcomeScreen {
            installState.markWelcomeSeen()
            welcomeSeen = true
        }
    } else if (state is LockScreenState.Unlocked && sessionOpen) {
        content()
    } else {
        LockScreen(viewModel)
    }
}
