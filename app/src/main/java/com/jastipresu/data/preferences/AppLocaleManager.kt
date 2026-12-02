package com.jastipresu.data.preferences

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.annotation.StringRes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

/**
 * Supported application languages for JastipKu.
 * Indonesian ("id") is the default fallback language.
 */
enum class AppLanguage(
    val bcp47Tag: String,
    val nativeLabel: String,
    val shortCode: String,
    val formattingLocaleTag: String,
) {
    INDONESIAN(
        bcp47Tag = "id",
        nativeLabel = "Bahasa Indonesia",
        shortCode = "ID",
        formattingLocaleTag = "id-ID"
    ),
    ENGLISH(
        bcp47Tag = "en",
        nativeLabel = "English",
        shortCode = "EN",
        formattingLocaleTag = "en-US"
    ),
    CHINESE_SIMPLIFIED(
        bcp47Tag = "zh-CN",
        nativeLabel = "简体中文",
        shortCode = "中文",
        formattingLocaleTag = "zh-CN"
    ),
    JAPANESE(
        bcp47Tag = "ja",
        nativeLabel = "日本語",
        shortCode = "日本語",
        formattingLocaleTag = "ja-JP"
    );

    fun toResourceLocale(): Locale = Locale.forLanguageTag(bcp47Tag)

    fun toFormattingLocale(): Locale = Locale.forLanguageTag(formattingLocaleTag)

    fun matchesLocale(locale: Locale?): Boolean {
        if (locale == null) return false
        val lang = locale.language.lowercase(Locale.ROOT)
        return when (this) {
            INDONESIAN -> lang == "id" || lang == "in"
            ENGLISH -> lang == "en"
            CHINESE_SIMPLIFIED -> lang == "zh" && (
                locale.country.equals("CN", ignoreCase = true) ||
                    locale.script.equals("Hans", ignoreCase = true) ||
                    locale.country.isNullOrBlank()
                )
            JAPANESE -> lang == "ja"
        }
    }

    companion object {
        val DEFAULT = INDONESIAN

        fun fromTag(tag: String?): AppLanguage {
            if (tag.isNullOrBlank()) return DEFAULT
            val normalized = tag.trim().replace('_', '-').lowercase(Locale.ROOT)
            return when {
                normalized.startsWith("en") -> ENGLISH
                normalized.startsWith("zh") -> CHINESE_SIMPLIFIED
                normalized.startsWith("ja") -> JAPANESE
                normalized == "id" || normalized == "in" || normalized.startsWith("id-") || normalized.startsWith("in-") -> INDONESIAN
                else -> DEFAULT
            }
        }
    }
}

/**
 * Single-source-of-truth per-app locale controller compatible with Jetpack Compose ComponentActivity:
 * - On Android 13+ (API 33+): delegates persistence & retrieval directly to framework LocaleManager.
 * - On Android 7-12 (API 24-32): delegates persistence to a single SharedPreferences file applied in attachBaseContext.
 *
 * No dual conflicting stores are read or written on the same OS version.
 */
object AppLocaleManager {

    private const val PREFS_NAME = "jastipku_locale_prefs"
    private const val KEY_LANGUAGE_TAG = "selected_language_tag"

    private val _currentLanguage = MutableStateFlow(AppLanguage.DEFAULT)
    val currentLanguage: StateFlow<AppLanguage> = _currentLanguage.asStateFlow()

    @Volatile
    private var syncedOnce = false

    @Volatile
    private var appContext: Context? = null

    fun initContext(context: Context) {
        appContext = context.applicationContext ?: context
    }

    fun currentFormattingLocale(): Locale = _currentLanguage.value.toFormattingLocale()

    fun getString(@StringRes resId: Int, fallback: String, vararg formatArgs: Any): String {
        val ctx = appContext
        if (ctx != null) {
            val localizedCtx = createLocalizedConfigurationContext(ctx, _currentLanguage.value)
            val resolved = runCatching {
                if (formatArgs.isEmpty()) localizedCtx.getString(resId)
                else localizedCtx.getString(resId, *formatArgs)
            }.getOrNull()
            if (resolved != null) return resolved
        }
        return if (formatArgs.isEmpty()) {
            fallback
        } else {
            runCatching { String.format(currentFormattingLocale(), fallback, *formatArgs) }
                .getOrDefault(fallback)
        }
    }

    /**
     * Reads the persisted app language from the authoritative store for the current API level.
     */
    fun getPersistedLanguage(context: Context): AppLanguage {
        initContext(context)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val localeManager = context.getSystemService(LocaleManager::class.java)
            val appLocales = localeManager?.applicationLocales
            if (appLocales != null && !appLocales.isEmpty) {
                AppLanguage.fromTag(appLocales.get(0)?.toLanguageTag())
            } else {
                AppLanguage.DEFAULT
            }
        } else {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            AppLanguage.fromTag(prefs.getString(KEY_LANGUAGE_TAG, null))
        }
    }

    /**
     * Synchronizes in-memory reactive state from the OS/authoritative store.
     */
    fun syncFromSystem(context: Context): AppLanguage {
        initContext(context)
        val persisted = getPersistedLanguage(context)
        _currentLanguage.value = persisted
        Locale.setDefault(persisted.toFormattingLocale())
        syncedOnce = true
        return persisted
    }

    fun ensureSynced(context: Context): AppLanguage {
        initContext(context)
        return if (!syncedOnce) {
            syncFromSystem(context)
        } else {
            // On API 33+, user might change app language via Android System Settings while running.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val systemValue = getPersistedLanguage(context)
                if (_currentLanguage.value != systemValue) {
                    _currentLanguage.value = systemValue
                    Locale.setDefault(systemValue.toFormattingLocale())
                }
            }
            _currentLanguage.value
        }
    }

    /**
     * Applies and persists the chosen language immediately.
     * - API 33+: writes via framework LocaleManager (OS handles persistence & config propagation).
     * - API < 33: writes to single SharedPreferences store and recreates Activity cleanly if present.
     */
    fun setAppLanguage(
        context: Context,
        language: AppLanguage,
        recreateIfLegacy: Boolean = true,
    ) {
        initContext(context)
        val resourceLocale = language.toResourceLocale()
        val formattingLocale = language.toFormattingLocale()
        Locale.setDefault(formattingLocale)
        _currentLanguage.value = language
        syncedOnce = true

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val localeManager = context.getSystemService(LocaleManager::class.java)
            localeManager?.applicationLocales = LocaleList(resourceLocale)
        } else {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_LANGUAGE_TAG, language.bcp47Tag)
                .apply()

            if (recreateIfLegacy) {
                context.findActivity()?.recreate()
            }
        }
    }

    /**
     * Wraps base Context in Activity.attachBaseContext on Android 12 (API 32) and below
     * so saved per-app locale takes effect immediately on app relaunch before first composition.
     */
    fun wrapAttachBaseContext(base: Context): Context {
        initContext(base)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val persisted = getPersistedLanguage(base)
            _currentLanguage.value = persisted
            syncedOnce = true
            Locale.setDefault(persisted.toFormattingLocale())
            val baseLocales = base.resources.configuration.locales
            val basePrimary = if (baseLocales.isEmpty) null else baseLocales.get(0)
            return if (persisted.matchesLocale(basePrimary)) {
                base
            } else {
                createLocalizedConfigurationContext(base, persisted)
            }
        }
        val persisted = runCatching {
            val prefs = base.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            AppLanguage.fromTag(prefs.getString(KEY_LANGUAGE_TAG, null))
        }.getOrDefault(AppLanguage.DEFAULT)

        _currentLanguage.value = persisted
        syncedOnce = true
        Locale.setDefault(persisted.toFormattingLocale())
        return createLocalizedConfigurationContext(base, persisted)
    }

    fun createLocalizedConfigurationContext(base: Context, language: AppLanguage): Context {
        val resourceLocale = language.toResourceLocale()
        val config = Configuration(base.resources.configuration)
        config.setLocale(resourceLocale)
        config.setLocales(LocaleList(resourceLocale))
        return base.createConfigurationContext(config)
    }

    /**
     * Resets in-memory state for unit/Robolectric tests without leaving cross-test leakage.
     */
    internal fun resetForTesting(language: AppLanguage = AppLanguage.DEFAULT) {
        _currentLanguage.value = language
        syncedOnce = false
        Locale.setDefault(language.toFormattingLocale())
    }
}

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
