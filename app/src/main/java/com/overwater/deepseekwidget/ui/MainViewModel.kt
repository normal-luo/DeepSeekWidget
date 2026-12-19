package com.overwater.deepseekwidget.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.overwater.deepseekwidget.core.Appearance
import com.overwater.deepseekwidget.core.BackgroundMode
import com.overwater.deepseekwidget.core.HomeCardStyle
import com.overwater.deepseekwidget.core.WidgetSnapshot
import com.overwater.deepseekwidget.data.CredentialStore
import com.overwater.deepseekwidget.data.CustomImageStore
import com.overwater.deepseekwidget.data.HomeImageStore
import com.overwater.deepseekwidget.data.RefreshRepository
import com.overwater.deepseekwidget.data.RefreshScheduler
import com.overwater.deepseekwidget.data.SettingsStore
import com.overwater.deepseekwidget.data.SnapshotStore
import com.overwater.deepseekwidget.widget.WidgetUpdate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import java.math.BigDecimal

data class UiState(
    val snapshot: WidgetSnapshot = WidgetSnapshot(),
    val hasUserToken: Boolean = false,
    val hasApiKey: Boolean = false,
    val refreshMinutes: Int = SettingsStore.DEFAULT_REFRESH_MINUTES,
    val lowBalanceThreshold: BigDecimal = BigDecimal(SettingsStore.DEFAULT_LOW_BALANCE),
    val appearance: Appearance = Appearance(),
    val customImageExists: Boolean = false,
    val customImageVersion: Int = 0,
    val homeCardStyle: HomeCardStyle = HomeCardStyle(),
    val homeImageExists: Boolean = false,
    val homeImageVersion: Int = 0,
    val onboardingDismissed: Boolean = false,
    val refreshing: Boolean = false,
) {
    val hasAnyCredential: Boolean get() = hasUserToken || hasApiKey
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application.applicationContext
    private val repository = RefreshRepository.get(app)
    private val credentials = CredentialStore(app)
    private val snapshots = SnapshotStore(app)
    private val settings = SettingsStore(app)

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    private val refreshMutex = Mutex()
    private var lastRefreshStartedAt = 0L
    private var appearanceUpdateJob: Job? = null

    init {
        _state.value = readState(refreshing = false)
        if (credentials.hasAny()) {
            lastRefreshStartedAt = System.currentTimeMillis()
            triggerRefresh(announceNoCredentials = false)
        }
    }

    private fun readState(refreshing: Boolean): UiState {
        return UiState(
            snapshot = snapshots.load(),
            hasUserToken = credentials.hasPlatformCredential(),
            hasApiKey = credentials.hasApiKey(),
            refreshMinutes = settings.refreshMinutes,
            lowBalanceThreshold = settings.lowBalanceThreshold,
            appearance = settings.appearance,
            customImageExists = CustomImageStore.exists(app),
            customImageVersion = settings.customImageVersion,
            homeCardStyle = settings.homeCardStyle,
            homeImageExists = HomeImageStore.exists(app),
            homeImageVersion = settings.homeImageVersion,
            onboardingDismissed = settings.onboardingDismissed,
            refreshing = refreshing,
        )
    }

    private fun refreshState() {
        _state.value = readState(refreshing = _state.value.refreshing)
    }

    private fun postMessage(message: String) {
        if (message.isNotBlank()) _messages.tryEmit(message)
    }

    fun showMessage(message: String) = postMessage(message)

    // ---------- Refreshing ----------

    /** Manual refresh from the UI. */
    fun refresh() {
        lastRefreshStartedAt = System.currentTimeMillis()
        triggerRefresh(announceNoCredentials = true)
    }

    /** Called when the Activity resumes; refreshes only if data may be old. */
    fun onAppResumed() {
        if (!credentials.hasAny()) return
        val now = System.currentTimeMillis()
        if (now - lastRefreshStartedAt > RESUME_REFRESH_INTERVAL_MS) {
            lastRefreshStartedAt = now
            triggerRefresh(announceNoCredentials = false)
        }
    }

    private fun triggerRefresh(announceNoCredentials: Boolean) {
        if (!refreshMutex.tryLock()) return
        viewModelScope.launch {
            var failure: String? = null
            try {
                if (!withContext(Dispatchers.IO) { credentials.hasAny() }) {
                    if (announceNoCredentials) postMessage("请先连接 DeepSeek")
                    return@launch
                }
                _state.value = _state.value.copy(refreshing = true)
                withContext(Dispatchers.IO) { repository.refreshBlocking() }
            } catch (e: Exception) {
                failure = e.message
            } finally {
                // A fresh read on IO keeps Keystore/SharedPreferences work off the main thread.
                val fresh = withContext(Dispatchers.IO) { readState(refreshing = false) }
                _state.value = fresh
                refreshMutex.unlock()
            }
            if (failure != null) postMessage("刷新失败：$failure")
        }
    }

    // ---------- Credentials ----------

    /**
     * Validates [token] against the platform, saves it encrypted and starts a
     * refresh. [onResult] always runs on the main thread.
     */
    fun validateAndSavePlatformToken(token: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val user = repository.validatePlatformToken(token)
                    repository.saveValidatedPlatformToken(token, user)
                }
            }
            result.onSuccess {
                refreshState()
                postMessage("平台登录成功")
                lastRefreshStartedAt = System.currentTimeMillis()
                triggerRefresh(announceNoCredentials = false)
            }
            val ok = result.isSuccess
            val message = if (ok) {
                "平台登录成功"
            } else {
                result.exceptionOrNull()?.message ?: "Token 无效或已过期"
            }
            withContext(Dispatchers.Main) { onResult(ok, message) }
        }
    }

    fun validateAndSaveApiKey(apiKey: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val official = repository.validateApiKey(apiKey)
                    repository.saveValidatedApiKey(apiKey, official)
                }
            }
            result.onSuccess {
                refreshState()
                postMessage("API Key 已保存")
                lastRefreshStartedAt = System.currentTimeMillis()
                triggerRefresh(announceNoCredentials = false)
            }
            val ok = result.isSuccess
            val message = if (ok) {
                "API Key 已保存"
            } else {
                result.exceptionOrNull()?.message ?: "API Key 无效或已过期"
            }
            withContext(Dispatchers.Main) { onResult(ok, message) }
        }
    }

    fun removePlatformToken() {
        viewModelScope.launch {
            val hasMore = withContext(Dispatchers.IO) {
                repository.removePlatformToken()
                credentials.hasAny()
            }
            refreshState()
            postMessage("已移除平台登录")
            if (hasMore) {
                lastRefreshStartedAt = System.currentTimeMillis()
                triggerRefresh(announceNoCredentials = false)
            }
        }
    }

    fun removeApiKey() {
        viewModelScope.launch {
            val hasMore = withContext(Dispatchers.IO) {
                repository.removeApiKey()
                credentials.hasAny()
            }
            refreshState()
            postMessage("已移除 API Key")
            if (hasMore) {
                lastRefreshStartedAt = System.currentTimeMillis()
                triggerRefresh(announceNoCredentials = false)
            }
        }
    }

    fun logout(onDone: () -> Unit = {}) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { repository.logout() }
            refreshState()
            postMessage("已退出登录")
            withContext(Dispatchers.Main) { onDone() }
        }
    }

    // ---------- Onboarding / settings ----------

    fun dismissOnboarding() {
        settings.onboardingDismissed = true
        _state.value = _state.value.copy(onboardingDismissed = true)
    }

    fun setRefreshMinutes(minutes: Int) {
        if (minutes !in SettingsStore.ALLOWED_REFRESH_MINUTES) return
        settings.refreshMinutes = minutes
        _state.value = _state.value.copy(refreshMinutes = settings.refreshMinutes)
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                RefreshScheduler.sync(app)
                runCatching { WidgetUpdate.updateAll(app) }
            }
        }
    }

    fun setLowBalanceThreshold(value: BigDecimal) {
        val safe = value.max(BigDecimal.ZERO)
        settings.lowBalanceThreshold = safe
        _state.value = _state.value.copy(lowBalanceThreshold = settings.lowBalanceThreshold)
        viewModelScope.launch {
            withContext(Dispatchers.IO) { runCatching { WidgetUpdate.updateAll(app) } }
        }
    }

    // ---------- Appearance ----------

    /** Saves immediately (state + prefs) and debounces widget re-rendering while a slider moves. */
    fun updateAppearance(appearance: Appearance) {
        val safe = appearance.safe()
        settings.appearance = safe
        _state.value = _state.value.copy(appearance = safe)
        appearanceUpdateJob?.cancel()
        appearanceUpdateJob = viewModelScope.launch {
            delay(140)
            withContext(Dispatchers.IO) { runCatching { WidgetUpdate.updateAll(app) } }
        }
    }

    fun importCustomImage(uri: Uri, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                val bytes = CustomImageStore.compressFromUri(app, uri) ?: return@withContext false
                if (!CustomImageStore.importBytes(app, bytes)) return@withContext false
                settings.appearance = settings.appearance.copy(backgroundMode = BackgroundMode.CUSTOM)
                true
            }
            refreshState()
            if (ok) {
                withContext(Dispatchers.IO) { runCatching { WidgetUpdate.updateAll(app) } }
                postMessage("小组件图片已更新")
            } else {
                postMessage("无法读取这张图片，请换一张试试")
            }
            withContext(Dispatchers.Main) { onResult(ok) }
        }
    }

    /** Saves a bitmap that was already cropped to the 2x2 (square) widget ratio. */
    fun importCustomImageBytes(bytes: ByteArray, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                if (bytes.isEmpty() || !CustomImageStore.importBytes(app, bytes)) {
                    false
                } else {
                    settings.appearance = settings.appearance.copy(backgroundMode = BackgroundMode.CUSTOM)
                    true
                }
            }
            refreshState()
            if (ok) {
                withContext(Dispatchers.IO) { runCatching { WidgetUpdate.updateAll(app) } }
                postMessage("小组件图片已更新")
            } else {
                postMessage("保存图片失败，请重试")
            }
            withContext(Dispatchers.Main) { onResult(ok) }
        }
    }

    fun clearCustomImage() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { CustomImageStore.delete(app) }
            if (settings.appearance.backgroundMode == BackgroundMode.CUSTOM) {
                settings.appearance = settings.appearance.copy(backgroundMode = BackgroundMode.MASCOT)
            }
            refreshState()
            withContext(Dispatchers.IO) { runCatching { WidgetUpdate.updateAll(app) } }
            postMessage("已移除自定义图片")
        }
    }

    // ---------- Home card ----------

    fun updateHomeCardStyle(style: HomeCardStyle) {
        val safe = style.safe()
        settings.homeCardStyle = safe
        _state.value = _state.value.copy(homeCardStyle = safe)
    }

    /** Saves an already-cropped picture for the home card and turns it on. */
    fun importHomeImageBytes(bytes: ByteArray, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                if (bytes.isEmpty() || !HomeImageStore.importBytes(app, bytes)) {
                    false
                } else {
                    settings.homeCardStyle = settings.homeCardStyle.copy(imageEnabled = true)
                    true
                }
            }
            refreshState()
            if (ok) {
                postMessage("主页卡片图片已更新")
            } else {
                postMessage("保存图片失败，请重试")
            }
            withContext(Dispatchers.Main) { onResult(ok) }
        }
    }

    fun clearHomeImage() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                HomeImageStore.delete(app)
                settings.homeCardStyle = settings.homeCardStyle.copy(imageEnabled = false)
            }
            refreshState()
            postMessage("已移除主页卡片图片")
        }
    }

    companion object {
        private const val RESUME_REFRESH_INTERVAL_MS = 60_000L
    }
}
