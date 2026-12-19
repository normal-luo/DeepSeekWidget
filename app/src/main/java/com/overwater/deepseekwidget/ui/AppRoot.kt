package com.overwater.deepseekwidget.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

private enum class AppScreen {
    ONBOARDING, HOME, SETTINGS, APPEARANCE, CONNECT, ADD_WIDGET, HOME_CUSTOMIZE
}

@Composable
fun AppRoot(viewModel: MainViewModel = viewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var screenName by rememberSaveable {
        mutableStateOf(
            if (!state.onboardingDismissed && !state.hasAnyCredential) {
                AppScreen.ONBOARDING.name
            } else {
                AppScreen.HOME.name
            }
        )
    }
    var connectBackName by rememberSaveable { mutableStateOf(AppScreen.HOME.name) }
    var subReturnName by rememberSaveable { mutableStateOf(AppScreen.HOME.name) }
    var connectManual by rememberSaveable { mutableStateOf(false) }

    val screen = remember(screenName) {
        runCatching { AppScreen.valueOf(screenName) }.getOrDefault(AppScreen.HOME)
    }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message = message, duration = SnackbarDuration.Short)
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onAppResumed()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val goHome: () -> Unit = { screenName = AppScreen.HOME.name }
    val openConnect: (manual: Boolean, back: AppScreen) -> Unit = { manual, back ->
        connectManual = manual
        connectBackName = back.name
        screenName = AppScreen.CONNECT.name
    }

    BackHandler(enabled = screen != AppScreen.HOME) {
        when (screen) {
            AppScreen.ONBOARDING -> {
                viewModel.dismissOnboarding()
                goHome()
            }
            AppScreen.SETTINGS, AppScreen.HOME_CUSTOMIZE -> goHome()
            AppScreen.APPEARANCE, AppScreen.ADD_WIDGET -> {
                val target = runCatching { AppScreen.valueOf(subReturnName) }.getOrDefault(AppScreen.HOME)
                screenName = when (target) {
                    AppScreen.SETTINGS -> AppScreen.SETTINGS.name
                    else -> AppScreen.HOME.name
                }
            }
            AppScreen.CONNECT -> {
                screenName = runCatching { AppScreen.valueOf(connectBackName) }
                    .getOrDefault(AppScreen.HOME).name
            }
            AppScreen.HOME -> Unit
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = AppColors.Paper,
        contentColor = AppColors.Ink,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .background(AppColors.Paper),
        ) {
            when (screen) {
                AppScreen.ONBOARDING -> OnboardingScreen(
                    onConnect = { openConnect(false, AppScreen.ONBOARDING) },
                    onSkip = {
                        viewModel.dismissOnboarding()
                        goHome()
                    },
                )

                AppScreen.HOME -> HomeScreen(
                    state = state,
                    onRefresh = viewModel::refresh,
                    onConnect = { openConnect(false, AppScreen.HOME) },
                    onSettings = { screenName = AppScreen.SETTINGS.name },
                    onAppearance = {
                        subReturnName = AppScreen.HOME.name
                        screenName = AppScreen.APPEARANCE.name
                    },
                    onCustomizeHome = { screenName = AppScreen.HOME_CUSTOMIZE.name },
                    onCustomizeWidget = {
                        subReturnName = AppScreen.HOME.name
                        screenName = AppScreen.APPEARANCE.name
                    },
                )

                AppScreen.HOME_CUSTOMIZE -> HomeCustomizeScreen(
                    state = state,
                    onBack = goHome,
                    onUpdate = viewModel::updateHomeCardStyle,
                    onImportImageBytes = { bytes -> viewModel.importHomeImageBytes(bytes) },
                    onClearImage = viewModel::clearHomeImage,
                    onMessage = viewModel::showMessage,
                )

                AppScreen.SETTINGS -> SettingsScreen(
                    state = state,
                    onBack = goHome,
                    onConnect = { manual -> openConnect(manual, AppScreen.SETTINGS) },
                    onAppearance = {
                        subReturnName = AppScreen.SETTINGS.name
                        screenName = AppScreen.APPEARANCE.name
                    },
                    onAddWidget = {
                        subReturnName = AppScreen.SETTINGS.name
                        screenName = AppScreen.ADD_WIDGET.name
                    },
                    onLoggedOut = { screenName = AppScreen.ONBOARDING.name },
                    viewModel = viewModel,
                )

                AppScreen.APPEARANCE -> AppearanceScreen(
                    state = state,
                    onBack = {
                        screenName = runCatching { AppScreen.valueOf(subReturnName) }
                            .getOrDefault(AppScreen.HOME).name
                    },
                    onUpdateAppearance = viewModel::updateAppearance,
                    onImportImageBytes = { bytes -> viewModel.importCustomImageBytes(bytes) },
                    onClearCustomImage = viewModel::clearCustomImage,
                    onMessage = viewModel::showMessage,
                )

                AppScreen.CONNECT -> ConnectScreen(
                    hasUserToken = state.hasUserToken,
                    email = state.snapshot.email,
                    initialManual = connectManual,
                    onBack = {
                        screenName = runCatching { AppScreen.valueOf(connectBackName) }
                            .getOrDefault(AppScreen.HOME).name
                    },
                    onConnected = goHome,
                    validateToken = { token, callback ->
                        viewModel.validateAndSavePlatformToken(token, callback)
                    },
                )

                AppScreen.ADD_WIDGET -> AddWidgetScreen(
                    onBack = {
                        screenName = runCatching { AppScreen.valueOf(subReturnName) }
                            .getOrDefault(AppScreen.HOME).name
                    },
                )
            }
        }
    }
}
