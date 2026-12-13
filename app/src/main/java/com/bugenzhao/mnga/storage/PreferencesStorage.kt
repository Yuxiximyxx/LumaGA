package com.bugenzhao.mnga.storage

import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import com.bugenzhao.mnga.logicCall
import com.bugenzhao.mnga.protos.datamodel.Device
import com.bugenzhao.mnga.protos.datamodel.RequestOption
import com.bugenzhao.mnga.protos.service.SetRequestOptionRequest
import com.bugenzhao.mnga.protos.service.SyncRequest
import com.bugenzhao.mnga.ui.theme.FontScale
import com.bugenzhao.mnga.util.PbJson
import com.bugenzhao.mnga.util.URLs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class TopicListOrder(val raw: Int) {
    LAST_POST(0),
    POST_DATE(1);

    companion object {
        fun fromRaw(raw: Int): TopicListOrder = entries.firstOrNull { it.raw == raw } ?: LAST_POST
    }
}

enum class ThemeColor(val raw: Int, val label: String, val lightColor: Long, val darkColor: Long) {
    LUMAGA(0, "泥坛", 0xFFC09D73, 0xFFE4BD88),
    RED(1, "Red", 0xFFFF3B30, 0xFFFF453A),
    ORANGE(2, "Orange", 0xFFFF9500, 0xFFFF9F0A),
    YELLOW(3, "Yellow", 0xFFFFCC00, 0xFFFFD60A),
    GREEN(4, "Green", 0xFF34C759, 0xFF30D158),
    MINT(5, "Mint", 0xFF00C7BE, 0xFF63E6E2),
    TEAL(6, "Teal", 0xFF30B0C7, 0xFF40C8E0),
    CYAN(7, "Cyan", 0xFF32ADE6, 0xFF64D2FF),
    BLUE(8, "Blue", 0xFF007AFF, 0xFF0A84FF),
    INDIGO(9, "Indigo", 0xFF5856D6, 0xFF5E5CE6),
    PURPLE(10, "Purple", 0xFFAF52DE, 0xFFBF5AF2),
    PINK(11, "Pink", 0xFFFF2D55, 0xFFFF375F),
    BROWN(12, "Brown", 0xFFA2845E, 0xFFAC8E68),
    GRAY(13, "Gray", 0xFF8E8E93, 0xFF8E8E93);

    companion object {
        fun fromRaw(raw: Int): ThemeColor = entries.firstOrNull { it.raw == raw } ?: LUMAGA
    }
}

enum class ColorSchemeMode(val raw: Int) {
    AUTO(0), LIGHT(1), DARK(2), CLASSIC(3);

    companion object {
        fun fromRaw(raw: Int): ColorSchemeMode = entries.firstOrNull { it.raw == raw } ?: AUTO
    }
}

/**
 * Glass material of the floating tab dock and the app's floating buttons
 * (liquid-glass-recipes' three glasses). FROSTED is the default — the
 * look the dock shipped with in v1.7.0 (thick milky veil). The materials
 * are rendered by Kyant Backdrop sampling with per-material parameters
 * (see GlassSpec.kt for the calibrated table) and degrade by device tier
 * (AGSL lens on API 33+, RenderEffect blur/saturation on 31–32, plain
 * tint below).
 */
enum class DockGlassMaterial(val raw: Int) {
    CLEAR(0),
    FROSTED(1),
    LIQUID(2);

    companion object {
        fun fromRaw(raw: Int): DockGlassMaterial =
            entries.firstOrNull { it.raw == raw } ?: FROSTED
    }
}

/**
 * User-tuned absolute glass parameters (the settings sliders), stored
 * when the user drags any slider after picking a preset. One tint alpha
 * anchors the dark scheme; the light/classic veil alphas follow the
 * selected preset's per-scheme ratio (see resolveGlassSpec).
 */
data class GlassCustom(
    val tintAlpha: Float,
    val blurDp: Float,
    val saturation: Float,
    val refractionHeightDp: Float,
    val refractionAmountDp: Float,
    val dispersion: Float,
)

enum class DateTimeStrategy(val raw: Int, val label: String) {
    AUTOMATIC(0, "Automatic"),
    DETAILED(1, "Detailed"),
    TIME_AGO(2, "Time Ago");

    companion object {
        fun fromRaw(raw: Int): DateTimeStrategy = entries.firstOrNull { it.raw == raw } ?: AUTOMATIC
    }
}

enum class TopicResumeFrom(val raw: String, val label: String) {
    NONE("none", "None"),
    LAST("last", "Last Viewed"),
    HIGHEST("highest", "Highest Viewed");

    companion object {
        fun fromRaw(raw: String): TopicResumeFrom = entries.firstOrNull { it.raw == raw } ?: NONE
    }
}

enum class WebApiStrategy(val raw: Int, val label: String) {
    DISABLED(0, "Disabled"),
    SECONDARY(1, "Secondary"),
    PRIMARY(2, "Primary"),
    ONLY(3, "Only");

    companion object {
        fun fromRaw(raw: Int): WebApiStrategy = entries.firstOrNull { it.raw == raw } ?: SECONDARY
    }
}

/**
 * A reactive, `SharedPreferences`-backed preference value. Compose code should
 * read through [asState] (or the top-level [pref] helper) to subscribe.
 */
open class Pref<T : Any>(
    private val prefs: SharedPreferences,
    val key: String,
    private val default: T,
    private val getter: (SharedPreferences, String, T) -> T,
    private val setter: (SharedPreferences.Editor, String, T) -> SharedPreferences.Editor,
) {
    private val _flow = MutableStateFlow(default)

    init {
        _flow.value = getter(prefs, key, default)
    }

    val flow: StateFlow<T> get() = _flow

    var value: T
        get() = _flow.value
        set(value) {
            setter(prefs.edit(), key, value).apply()
            _flow.value = value
        }

    fun update(transform: (T) -> T) {
        value = transform(value)
    }
}

/** Collect a [Pref] in a composable. */
@Composable
fun <T : Any> pref(p: Pref<T>): State<T> = p.flow.collectAsState()

/**
 * The app-wide settings store, ported from `Storage/PreferencesStorage.swift`.
 * All keys and defaults are identical to the iOS implementation.
 */
class PreferencesStorage(private val prefs: SharedPreferences) {

    companion object {
        /** Set in [com.bugenzhao.mnga.LumaGAApplication]; null before that. */
        var shared: PreferencesStorage? = null
    }

    private fun boolPref(key: String, default: Boolean) =
        Pref(prefs, key, default,
            { p, k, d -> p.getBoolean(k, d) },
            { e, k, v -> e.putBoolean(k, v) })

    private fun intPref(key: String, default: Int) =
        Pref(prefs, key, default,
            { p, k, d -> p.getInt(k, d) },
            { e, k, v -> e.putInt(k, v) })

    private fun stringPref(key: String, default: String) =
        Pref(prefs, key, default,
            { p, k, d -> p.getString(k, d) ?: d },
            { e, k, v -> e.putString(k, v) })

    private fun floatPref(key: String, default: Float) =
        Pref(prefs, key, default,
            { p, k, d -> p.getFloat(k, d) },
            { e, k, v -> e.putFloat(k, v) })

    val showSignature = boolPref("showSignatureNew", false)
    val useInAppSafari = boolPref("useInAppSafari", true)
    val topicListHideBlocked = boolPref("topicListHideBlocked", false)
    val topicListShowRefreshButton = boolPref("topicListShowRefreshButton", true)
    val topicListSwipeToFavor = boolPref("topicListSwipeToFavor", true)
    val topicListShowForumShortcut = boolPref("topicListShowForumShortcut", true)
    val topicListSubjectMulticolor = boolPref("topicListSubjectMulticolor", true)
    val topicListRowStyle = boolPref("topicListRowStyle", false)
    val alwaysPortraitOnPhone = boolPref("alwaysPortraitOnPhone", false)
    val postRowShowUserRegDate = boolPref("postRowShowUserRegDate", false)
    val postRowShowAuthorIndicator = boolPref("postRowShowAuthorIndicator", true)
    val postRowDimImagesInDarkMode = boolPref("postRowDimImagesInDarkMode", false)
    val autoOpenInBrowserWhenBanned = boolPref("autoOpenInBrowserWhenBannedNew", false)
    // v1.8.4: topicDetailsShowQuickPageJump removed with the page
    // capsule it controlled (the stored key is simply orphaned).
    // v1.8.2: 版面页两节的显示开关（顶部「显示」菜单）。
    val directoryShowPinned = boolPref("directoryShowPinned", true)
    val directoryShowFavorites = boolPref("directoryShowFavorites", true)
    val alwaysShareImageAsFile = boolPref("alwaysShareImageAsFile", false)
    val useClassicIcon = boolPref("useClassicIcon", false)
    /** Spec §4.1 interface switches (v1.9.0): floating dock / glass. */
    val floatingDockEnabled = boolPref("floatingDockEnabled", true)
    val glassEnabled = boolPref("glassEnabled", true)

    /** Default launcher icon follows the system day/night mode (v1.8.9
     * behavior, switchable since v1.8.11; off pins the day alias). */
    val iconFollowSystemDayNight = boolPref("iconFollowSystemDayNight", true)
    val downloadDirectoryUri = stringPref("downloadDirectoryUri", "")

    // 实验室功能：签到
    val clockInEnabled = boolPref("clockInEnabled", false)
    val autoClockInOnLaunch = boolPref("autoClockInOnLaunch", false)

    val defaultTopicListOrderRaw = intPref("defaultTopicListOrder", 0)
    val themeColorRaw = intPref("themeColorNew", 0)
    val colorSchemeRaw = intPref("colorScheme", 0)
    val tabDockGlassMaterialRaw = intPref("tabDockGlassMaterial", DockGlassMaterial.FROSTED.raw)

    // Glass fine-tuning (settings sliders). The custom block only takes
    // effect while glassCustomEnabled is set (any slider drag sets it;
    // picking a preset or "reset to preset" clears it). Defaults mirror
    // the FROSTED preset so a stray read is harmless.
    val glassCustomEnabled = boolPref("glassCustomEnabled", false)
    val glassCustomTintAlpha = floatPref("glassCustomTintAlpha", 0.55f)
    val glassCustomBlur = floatPref("glassCustomBlur", 20f)
    val glassCustomSaturation = floatPref("glassCustomSaturation", 1.3f)
    val glassCustomRefractionHeight = floatPref("glassCustomRefractionHeight", 20f)
    val glassCustomRefractionAmount = floatPref("glassCustomRefractionAmount", 6f)
    val glassCustomDispersion = floatPref("glassCustomDispersion", 0f)
    // Highlight trim, 0–2 (1 = preset value). Applies on top of both the
    // preset and the custom block; reset together with the custom block.
    val glassHighlightScale = floatPref("glassHighlightScale", 1f)
    // Glass diagnostic (v1.7.2): while on, every glass surface renders
    // its raw sampled backdrop (no blur / lens / tint) with a colored
    // outline, so a frozen or misaligned sample is visible at a glance.
    val glassDebugShowSample = boolPref("glassDebugShowSample", false)
    val topicListFontScalePercent = intPref("topicListFontScalePercent", FontScale.DEFAULT_PERCENT)
    val postContentFontScalePercent = intPref("postContentFontScalePercent", FontScale.DEFAULT_PERCENT)
    val postRowDateTimeStrategyRaw = intPref("postRowDateTimeStrategy", 0)
    val topicDetailsWebApiStrategyRaw = intPref("topicDetailsWebApiStrategyNew", 1)

    val resumeTopicFromRaw = stringPref("resumeTopicFrom", "none")
    val defaultTopicListOrder: TopicListOrder
        get() = TopicListOrder.fromRaw(defaultTopicListOrderRaw.value)
    val themeColor: ThemeColor
        get() = ThemeColor.fromRaw(themeColorRaw.value)
    val colorScheme: ColorSchemeMode
        get() = ColorSchemeMode.fromRaw(colorSchemeRaw.value)
    val tabDockGlassMaterial: DockGlassMaterial
        get() = DockGlassMaterial.fromRaw(tabDockGlassMaterialRaw.value)
    /** The stored slider block, or null while a preset is in effect. */
    val glassCustom: GlassCustom?
        get() = if (glassCustomEnabled.value) {
            GlassCustom(
                tintAlpha = glassCustomTintAlpha.value,
                blurDp = glassCustomBlur.value,
                saturation = glassCustomSaturation.value,
                refractionHeightDp = glassCustomRefractionHeight.value,
                refractionAmountDp = glassCustomRefractionAmount.value,
                dispersion = glassCustomDispersion.value,
            )
        } else {
            null
        }
    val topicListFontScale: Float
        get() = FontScale.scaleFactor(topicListFontScalePercent.value)
    val postContentFontScale: Float
        get() = FontScale.scaleFactor(postContentFontScalePercent.value)
    val postRowDateTimeStrategy: DateTimeStrategy
        get() = DateTimeStrategy.fromRaw(postRowDateTimeStrategyRaw.value)
    val resumeTopicFrom: TopicResumeFrom
        get() = TopicResumeFrom.fromRaw(resumeTopicFromRaw.value)
    val topicDetailsWebApiStrategy: WebApiStrategy
        get() = WebApiStrategy.fromRaw(topicDetailsWebApiStrategyRaw.value)

    // region request option

    private val _requestOption = MutableStateFlow(RequestOption.getDefaultInstance())
    val requestOption: StateFlow<RequestOption> = _requestOption

    var requestOptionValue: RequestOption
        get() = _requestOption.value
        set(value) {
            prefs.edit().putString("requestOption", PbJson.toJson(value)).apply()
            _requestOption.value = value
            syncRequestOptionWithLogic()
        }

    private fun loadRequestOption(): RequestOption {
        val stored = prefs.getString("requestOption", null)
        var option =
            if (stored.isNullOrBlank()) RequestOption.getDefaultInstance()
            else PbJson.mergeFromJson(stored, RequestOption.newBuilder()).build()
        // Backend migration, mirroring the iOS behavior.
        if (option.baseUrlV2.isEmpty() ||
            option.baseUrlV2 in listOf("https://nga.178.com", "https://nga.178.com/")
        ) {
            option = option.toBuilder().setBaseUrlV2(URLs.defaultBase).build()
            prefs.edit().putString("requestOption", PbJson.toJson(option)).apply()
        }
        return option
    }

    fun setDevice(device: Device) {
        requestOptionValue = requestOptionValue.toBuilder().setDevice(device).build()
    }

    fun setBaseURL(url: String) {
        requestOptionValue = requestOptionValue.toBuilder().setBaseUrlV2(url).build()
    }

    fun setCustomUA(ua: String) {
        requestOptionValue =
            requestOptionValue.toBuilder()
                .setDevice(Device.CUSTOM)
                .setCustomUa(ua)
                .build()
    }

    private fun syncRequestOptionWithLogic() {
        try {
            logicCall(
                SyncRequest.newBuilder()
                    .setSetRequestOption(
                        SetRequestOptionRequest.newBuilder().setOption(_requestOption.value)
                    )
                    .build()
            )
        } catch (e: Exception) {
            android.util.Log.e("Preferences", "sync request option failed", e)
        }
    }

    // region Reading progress for favorited topics

    private val readingProgressPrefix = "reading_progress_"
    private val readingProgressIndexKey = "reading_progress_index"
    private val readingProgressMaxEntries = 300

    /** Returns the saved floor for [topicId], or null if none. */
    fun getReadingFloor(topicId: String): Int? {
        if (topicId.isEmpty()) return null
        return prefs.getInt(readingProgressPrefix + topicId, -1).takeIf { it >= 0 }
    }

    /** Saves the floor the user left off at for [topicId]. */
    fun setReadingFloor(topicId: String, floor: Int) {
        if (topicId.isEmpty() || floor < 0) return
        val editor = prefs.edit().putInt(readingProgressPrefix + topicId, floor)
        val index = prefs.getString(readingProgressIndexKey, "").orEmpty()
            .split(",")
            .filter { it.isNotEmpty() && it != topicId }
            .toMutableList()
        index.add(topicId)
        while (index.size > readingProgressMaxEntries) {
            editor.remove(readingProgressPrefix + index.removeAt(0))
        }
        editor.putString(readingProgressIndexKey, index.joinToString(","))
        editor.apply()
    }

    /** Drops the saved progress for [topicId]. */
    fun clearReadingFloor(topicId: String) {
        if (topicId.isEmpty()) return
        prefs.edit().remove(readingProgressPrefix + topicId).apply()
    }

    // endregion

    init {
        _requestOption.value = loadRequestOption()
        syncRequestOptionWithLogic()
    }
}
