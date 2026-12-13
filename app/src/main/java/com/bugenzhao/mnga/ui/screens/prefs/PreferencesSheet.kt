package com.bugenzhao.mnga.ui.screens.prefs

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Warning
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.RadioButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.extra.SuperArrow
import top.yukonga.miuix.kmp.extra.SuperSwitch
import top.yukonga.miuix.kmp.extra.WindowDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bugenzhao.mnga.ui.components.dialogGlassColor
import com.bugenzhao.mnga.ui.components.TopBarProgressiveBlur
import com.bugenzhao.mnga.ui.components.TopBarStartButton
import com.bugenzhao.mnga.ui.components.rememberTopBarBlurState
import com.bugenzhao.mnga.ui.components.topBarBlurSource
import com.bugenzhao.mnga.App
import com.bugenzhao.mnga.BuildConfig
import com.bugenzhao.mnga.protos.datamodel.Device
import com.bugenzhao.mnga.storage.ColorSchemeMode
import com.bugenzhao.mnga.storage.DateTimeStrategy
import com.bugenzhao.mnga.storage.DockGlassMaterial
import com.bugenzhao.mnga.storage.ThemeColor
import com.bugenzhao.mnga.storage.TopicListOrder
import com.bugenzhao.mnga.storage.TopicResumeFrom
import com.bugenzhao.mnga.storage.WebApiStrategy
import com.bugenzhao.mnga.ui.components.GroupedList
import com.bugenzhao.mnga.ui.nav.Navigator
import com.bugenzhao.mnga.ui.nav.Route
import com.bugenzhao.mnga.ui.root.GlassRanges
import com.bugenzhao.mnga.ui.root.GlassSpec
import com.bugenzhao.mnga.ui.root.resolveGlassSpec
import kotlin.math.roundToInt
import com.bugenzhao.mnga.ui.screens.misc.CheckForUpdatesRow
import com.bugenzhao.mnga.ui.screens.misc.UpdateFlowDialogs
import com.bugenzhao.mnga.ui.theme.FontScale
import com.bugenzhao.mnga.util.DownloadDestination
import com.bugenzhao.mnga.util.L
import kotlinx.coroutines.launch

/** Which picker dialog is currently presented. */
private enum class PickerKind {
    COLOR_SCHEME,
    THEME_COLOR,
    DOCK_GLASS,
    HOME_FORUM,
    ORDER,
    HIDE_BLOCKED,
    WEB_API,
    RESUME,
    DATE_TIME,
    DEVICE,
}

private data class PickerOption<T>(
    val value: T,
    val label: String,
    val icon: ImageVector? = null,
    val iconTint: Color? = null,
    val dot: Color? = null,
)

/**
 * The full-screen settings page, ported from `Views/PreferencesView.swift`.
 * Every preference of `PreferencesStorage` is wired to its `Pref` here. It
 * lives on the navigation stack (see [Route.Settings]), so pushing a settings
 * screen (block words, cache, about) slides it in like any other page, and
 * popping returns here with the list state restored.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PreferencesSheet(onDismiss: () -> Unit, navigator: Navigator? = null) {
    val context = LocalContext.current
    val prefs = App.prefs
    val scope = rememberCoroutineScope()

    val useRemote by App.favoriteForums.useRemote.flow.collectAsState()

    // v1.8.1 custom home forum: current value for the 主页版面 row, plus
    // the forum catalog the picker chooses from (loaded on demand —
    // the settings page otherwise never needs the directory data).
    val homeForum by App.homeForum.forum.collectAsState()
    val forumListVM: com.bugenzhao.mnga.ui.screens.forumlist.ForumListViewModel =
        androidx.lifecycle.viewmodel.compose.viewModel()
    val forumListState by forumListVM.dataSource.state.collectAsState()

    val colorSchemeRaw by prefs.colorSchemeRaw.flow.collectAsState()
    val themeColorRaw by prefs.themeColorRaw.flow.collectAsState()
    val dockGlassRaw by prefs.tabDockGlassMaterialRaw.flow.collectAsState()
    val glassCustomEnabled by prefs.glassCustomEnabled.flow.collectAsState()
    val glassCustomTint by prefs.glassCustomTintAlpha.flow.collectAsState()
    val glassCustomBlur by prefs.glassCustomBlur.flow.collectAsState()
    val glassCustomSaturation by prefs.glassCustomSaturation.flow.collectAsState()
    val glassCustomRefrHeight by prefs.glassCustomRefractionHeight.flow.collectAsState()
    val glassCustomRefrAmount by prefs.glassCustomRefractionAmount.flow.collectAsState()
    val glassCustomDispersion by prefs.glassCustomDispersion.flow.collectAsState()
    val glassHighlightScale by prefs.glassHighlightScale.flow.collectAsState()
    val glassDebugShowSample by prefs.glassDebugShowSample.flow.collectAsState()
    val topicListFontScalePercent by prefs.topicListFontScalePercent.flow.collectAsState()
    val postContentFontScalePercent by prefs.postContentFontScalePercent.flow.collectAsState()
    val alwaysPortrait by prefs.alwaysPortraitOnPhone.flow.collectAsState()
    val useInAppSafari by prefs.useInAppSafari.flow.collectAsState()
    val alwaysShareImageAsFile by prefs.alwaysShareImageAsFile.flow.collectAsState()
    val useClassicIcon by prefs.useClassicIcon.flow.collectAsState()
    val iconFollowDayNight by prefs.iconFollowSystemDayNight.flow.collectAsState()
    val downloadDirectoryUri by prefs.downloadDirectoryUri.flow.collectAsState()
    val compactTopicList by prefs.topicListRowStyle.flow.collectAsState()
    val clockInEnabled by prefs.clockInEnabled.flow.collectAsState()
    val glassEnabled by prefs.glassEnabled.flow.collectAsState()
    val floatingDock by prefs.floatingDockEnabled.flow.collectAsState()
    val autoClockInOnLaunch by prefs.autoClockInOnLaunch.flow.collectAsState()

    val defaultOrderRaw by prefs.defaultTopicListOrderRaw.flow.collectAsState()
    val hideBlocked by prefs.topicListHideBlocked.flow.collectAsState()
    val showForumShortcut by prefs.topicListShowForumShortcut.flow.collectAsState()
    val subjectMulticolor by prefs.topicListSubjectMulticolor.flow.collectAsState()
    val showRefreshButton by prefs.topicListShowRefreshButton.flow.collectAsState()
    val swipeToFavor by prefs.topicListSwipeToFavor.flow.collectAsState()

    val webApiStrategyRaw by prefs.topicDetailsWebApiStrategyRaw.flow.collectAsState()
    val resumeFromRaw by prefs.resumeTopicFromRaw.flow.collectAsState()
    val autoOpenInBrowserWhenBanned by prefs.autoOpenInBrowserWhenBanned.flow.collectAsState()

    val dateTimeStrategyRaw by prefs.postRowDateTimeStrategyRaw.flow.collectAsState()
    val showSignature by prefs.showSignature.flow.collectAsState()
    val showAuthorIndicator by prefs.postRowShowAuthorIndicator.flow.collectAsState()
    val showUserRegDate by prefs.postRowShowUserRegDate.flow.collectAsState()
    val dimImages by prefs.postRowDimImagesInDarkMode.flow.collectAsState()

    val requestOption by prefs.requestOption.collectAsState()
    val device = requestOption.device

    fun releaseDownloadDirectoryPermission(uriString: String) {
        if (uriString.isBlank()) return
        runCatching {
            context.contentResolver.releasePersistableUriPermission(
                Uri.parse(uriString),
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        }
    }

    val downloadFolderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) {
            val permissionPersisted = runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }.isSuccess
            if (permissionPersisted) {
                if (downloadDirectoryUri != uri.toString()) {
                    releaseDownloadDirectoryPermission(downloadDirectoryUri)
                }
                prefs.downloadDirectoryUri.value = uri.toString()
            }
        }
    }


    var picker by remember { mutableStateOf<PickerKind?>(null) }
    LaunchedEffect(picker) {
        if (picker == PickerKind.HOME_FORUM && forumListVM.dataSource.notLoaded) {
            forumListVM.dataSource.initialLoad()
        }
    }
    var baseURLText by remember(requestOption.baseUrlV2) {
        mutableStateOf(requestOption.baseUrlV2)
    }
    var customUAText by remember(requestOption.customUa) {
        mutableStateOf(requestOption.customUa)
    }

    fun dismiss() {
        onDismiss()
    }

    val listState = rememberLazyListState()

    /** Open a settings screen; coming back is a plain pop. */
    fun pushScreen(route: Route) {
        navigator?.push(route)
    }

    val themeColor = ThemeColor.fromRaw(themeColorRaw)
    val colorScheme = ColorSchemeMode.fromRaw(colorSchemeRaw)
    val dockGlass = DockGlassMaterial.fromRaw(dockGlassRaw)
    // The glass fine-tuning state: the effective spec the sliders show
    // and edit (preset values while no custom block is stored).
    val glassCustom = if (glassCustomEnabled) {
        com.bugenzhao.mnga.storage.GlassCustom(
            tintAlpha = glassCustomTint,
            blurDp = glassCustomBlur,
            saturation = glassCustomSaturation,
            refractionHeightDp = glassCustomRefrHeight,
            refractionAmountDp = glassCustomRefrAmount,
            dispersion = glassCustomDispersion,
        )
    } else {
        null
    }
    val glassSpec = resolveGlassSpec(dockGlass, glassCustom, glassHighlightScale)
    val glassIsCustom = glassCustom != null || glassHighlightScale != 1f

    /** Persist [spec] as the custom slider block (any slider drag). */
    fun writeGlassCustom(spec: GlassSpec) {
        val custom = spec.toCustom()
        prefs.glassCustomTintAlpha.value = custom.tintAlpha
        prefs.glassCustomBlur.value = custom.blurDp
        prefs.glassCustomSaturation.value = custom.saturation
        prefs.glassCustomRefractionHeight.value = custom.refractionHeightDp
        prefs.glassCustomRefractionAmount.value = custom.refractionAmountDp
        prefs.glassCustomDispersion.value = custom.dispersion
        prefs.glassCustomEnabled.value = true
    }

    /** Back to the selected preset, value for value. */
    fun resetGlassToPreset() {
        prefs.glassCustomEnabled.value = false
        prefs.glassHighlightScale.value = 1f
    }
    val defaultOrder = TopicListOrder.fromRaw(defaultOrderRaw)
    val webApiStrategy = WebApiStrategy.fromRaw(webApiStrategyRaw)
    val resumeFrom = TopicResumeFrom.fromRaw(resumeFromRaw)
    val dateTimeStrategy = DateTimeStrategy.fromRaw(dateTimeStrategyRaw)

    val topBarBlurState = rememberTopBarBlurState()
    Scaffold(
        contentWindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
            .exclude(WindowInsets.navigationBars),
        topBar = {
            // §9.8 (v1.8.15): progressive blur under the bar — this
            // page is a full-screen route with a real top bar despite
            // the historical "Sheet" name; v1.8.14 skipped it with the
            // actual bottom sheets and the user caught the omission.
            TopBarProgressiveBlur(topBarBlurState) {
            SmallTopAppBar(
                color = Color.Transparent, // v1.8.5: no solid top band
                title = L.str(context, "Settings"),
                navigationIcon = {
                    TopBarStartButton(onClick = { dismiss() }) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = L.str(context, "Done"),
                        )
                    }
                },
            )
            }
        },
    ) { padding ->
      Box(Modifier.fillMaxSize()) {
        LazyColumn(
            // §9.8: extends under the top bar; the Scaffold's top
            // inset moves into the list's own top content padding.
            Modifier
                .fillMaxSize()
                .topBarBlurSource(topBarBlurState)
                .padding(bottom = padding.calculateBottomPadding()),
            state = listState,
            verticalArrangement = Arrangement.spacedBy(20.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp + padding.calculateTopPadding(), bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 24.dp),
        ) {
            // region General
            item(key = "general") {
                Section(header = "界面") {
                    SwitchRow(
                        title = "玻璃质感",
                        checked = glassEnabled,
                        onChange = { prefs.glassEnabled.value = it },
                    )
                    PickerRow(
                        title = L.str(context, "Glass Material"),
                        valueLabel = dockGlassLabel(context, dockGlass) +
                            if (glassIsCustom) {
                                " · " + L.str(context, "Custom")
                            } else {
                                ""
                            },
                        onClick = { picker = PickerKind.DOCK_GLASS },
                    )
                    GlassSliderRow(
                        title = L.str(context, "Glass Opacity"),
                        valueLabel = "%.2f".format(glassSpec.tintAlphaDark),
                        value = glassSpec.tintAlphaDark,
                        valueRange = GlassRanges.TINT_ALPHA,
                        onValueChange = {
                            writeGlassCustom(glassSpec.copy(tintAlphaDark = it))
                        },
                    )
                    GlassSliderRow(
                        title = L.str(context, "Refraction Strength"),
                        valueLabel = glassSpec.refractionAmountDp.roundToInt().toString(),
                        value = glassSpec.refractionAmountDp,
                        valueRange = GlassRanges.REFRACTION_AMOUNT_DP,
                        onValueChange = {
                            writeGlassCustom(glassSpec.copy(refractionAmountDp = it))
                        },
                    )
                    GlassSliderRow(
                        title = L.str(context, "Refraction Range"),
                        valueLabel = glassSpec.refractionHeightDp.roundToInt().toString(),
                        value = glassSpec.refractionHeightDp,
                        valueRange = GlassRanges.REFRACTION_HEIGHT_DP,
                        onValueChange = {
                            writeGlassCustom(glassSpec.copy(refractionHeightDp = it))
                        },
                    )
                    GlassSliderRow(
                        title = L.str(context, "Glass Blur"),
                        valueLabel = glassSpec.blurDp.roundToInt().toString(),
                        value = glassSpec.blurDp,
                        valueRange = GlassRanges.BLUR_DP,
                        onValueChange = {
                            writeGlassCustom(glassSpec.copy(blurDp = it))
                        },
                    )
                    GlassSliderRow(
                        title = L.str(context, "Glass Saturation"),
                        valueLabel = "%.2f".format(glassSpec.saturation),
                        value = glassSpec.saturation,
                        valueRange = GlassRanges.SATURATION,
                        onValueChange = {
                            writeGlassCustom(glassSpec.copy(saturation = it))
                        },
                    )
                    GlassSliderRow(
                        title = L.str(context, "Glass Dispersion"),
                        valueLabel = "%.2f".format(glassSpec.dispersion),
                        value = glassSpec.dispersion,
                        valueRange = GlassRanges.DISPERSION,
                        onValueChange = {
                            writeGlassCustom(glassSpec.copy(dispersion = it))
                        },
                    )
                    GlassSliderRow(
                        title = L.str(context, "Highlight Strength"),
                        valueLabel = "${(glassHighlightScale * 100).roundToInt()}%",
                        value = glassHighlightScale,
                        valueRange = GlassRanges.HIGHLIGHT_SCALE,
                        onValueChange = { prefs.glassHighlightScale.value = it },
                    )
                    if (glassIsCustom) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                        ) {
                            TextButton(
                                text = L.str(context, "Reset to Preset"),
                                onClick = { resetGlassToPreset() },
                            )
                        }
                    }
                    // Diagnostic for "glass looks pasted on": while on,
                    // every glass surface shows its raw sampled backdrop
                    // (no effects, colored outline per surface), so a
                    // frozen or misaligned sample is directly visible.
                    SwitchRow(
                        title = L.str(context, "Glass Debug: Raw Sample"),
                        checked = glassDebugShowSample,
                        onChange = { prefs.glassDebugShowSample.value = it },
                    )
                    PickerRow(
                        title = L.str(context, "Font Size"),
                        valueLabel = fontSizeSummaryLabel(
                            context,
                            topicListPercent = FontScale.normalizePercent(topicListFontScalePercent),
                            postContentPercent = FontScale.normalizePercent(postContentFontScalePercent),
                        ),
                        onClick = { pushScreen(Route.FontSizeSettings) },
                    )
                    SwitchRow(
                        title = L.str(context, "Lock Screen Rotation"),
                        checked = alwaysPortrait,
                        onChange = { prefs.alwaysPortraitOnPhone.value = it },
                    )
                    SwitchRow(
                        title = L.str(context, "Always Use In-App Safari"),
                        checked = useInAppSafari,
                        onChange = { prefs.useInAppSafari.value = it },
                    )
                    NavigationRow(
                        title = L.str(context, "Block Contents"),
                        onClick = { pushScreen(Route.BlockWords) },
                    )
                    SwitchRow(
                        title = L.str(context, "Sync Favorites"),
                        checked = useRemote,
                        onChange = { next ->
                            App.favoriteForums.useRemote.value = next
                            scope.launch { App.favoriteForums.sync() }
                        },
                    )
                    SwitchRow(
                        title = L.str(context, "Use NGA Classic Icon"),
                        checked = useClassicIcon,
                        onChange = { next ->
                            prefs.useClassicIcon.value = next
                            applyLauncherIcon(context, next)
                        },
                    )
                    SwitchRow(
                        title = L.str(context, "Launcher Icon Follows System Day/Night"),
                        checked = iconFollowDayNight,
                        onChange = { next ->
                            prefs.iconFollowSystemDayNight.value = next
                            applyLauncherIcon(context, useClassicIcon)
                        },
                    )
                    // v1.8.1: the home tab can point at any forum; the
                    // picker lists every forum of the directory plus
                    // the default (the classic forum-list home).
                    PickerRow(
                        title = L.str(context, "Home Forum"),
                        valueLabel = homeForum?.name
                            ?: L.str(context, "Default Home"),
                        onClick = { picker = PickerKind.HOME_FORUM },
                    )
                }
            }
            // endregion
            item(key = "dock") {
                Section(header = "底栏") {
                    SwitchRow(
                        title = "悬浮底栏",
                        checked = floatingDock,
                        onChange = { prefs.floatingDockEnabled.value = it },
                    )
                }
            }
            // region Topic List
            item(key = "topic-list") {
                Section(header = L.str(context, "Topic List")) {
                    PickerRow(
                        title = L.str(context, "Default Order"),
                        valueLabel = orderLabel(context, defaultOrder),
                        onClick = { picker = PickerKind.ORDER },
                    )
                    PickerRow(
                        title = L.str(context, "Blocked Topics Style"),
                        valueLabel = if (hideBlocked) {
                            L.str(context, "Hide Topic")
                        } else {
                            L.str(context, "Redact Subject")
                        },
                        onClick = { picker = PickerKind.HIDE_BLOCKED },
                    )
                    SwitchRow(
                        title = L.str(context, "Show Forum Shortcuts"),
                        checked = showForumShortcut,
                        onChange = { prefs.topicListShowForumShortcut.value = it },
                    )
                    SwitchRow(
                        title = L.str(context, "Multicolor Subject"),
                        checked = subjectMulticolor,
                        onChange = { prefs.topicListSubjectMulticolor.value = it },
                    )
                    SwitchRow(
                        title = L.str(context, "Compact Topic List"),
                        checked = compactTopicList,
                        onChange = { prefs.topicListRowStyle.value = it },
                    )
                    SwitchRow(
                        title = L.str(context, "Refresh Button"),
                        checked = showRefreshButton,
                        onChange = { prefs.topicListShowRefreshButton.value = it },
                    )
                    SwitchRow(
                        title = L.str(context, "Swipe to Favorite"),
                        checked = swipeToFavor,
                        onChange = { prefs.topicListSwipeToFavor.value = it },
                    )
                }
            }
            // endregion

            // region Topic Details
            item(key = "topic-details") {
                Section(
                    header = L.str(context, "Topic Details"),
                    footer = L.str(context, "Web API Explained"),
                ) {
                    PickerRow(
                        title = L.str(context, "Web API"),
                        valueLabel = webApiStrategyLabel(context, webApiStrategy),
                        onClick = { picker = PickerKind.WEB_API },
                    )
                    PickerRow(
                        title = L.str(context, "Resume Reading Progress"),
                        valueLabel = resumeFromLabel(context, resumeFrom),
                        onClick = { picker = PickerKind.RESUME },
                    )
                    SwitchRow(
                        title = L.str(context, "Auto Open in Browser when Banned"),
                        checked = autoOpenInBrowserWhenBanned,
                        onChange = { prefs.autoOpenInBrowserWhenBanned.value = it },
                    )
                }
            }
            // endregion

            // region Post Row
            item(key = "post-row") {
                Section(header = L.str(context, "Post Row")) {
                    PickerRow(
                        title = L.str(context, "Date Display"),
                        valueLabel = dateTimeStrategyLabel(context, dateTimeStrategy),
                        onClick = { picker = PickerKind.DATE_TIME },
                    )
                    SwitchRow(
                        title = L.str(context, "Show Signature"),
                        checked = showSignature,
                        onChange = { prefs.showSignature.value = it },
                    )
                    SwitchRow(
                        title = L.str(context, "Show Author Indicator"),
                        checked = showAuthorIndicator,
                        onChange = { prefs.postRowShowAuthorIndicator.value = it },
                    )
                    SwitchRow(
                        title = L.str(context, "Show User Register Date"),
                        checked = showUserRegDate,
                        onChange = { prefs.postRowShowUserRegDate.value = it },
                    )
                    SwitchRow(
                        title = L.str(context, "Dim Images in Dark Mode"),
                        checked = dimImages,
                        onChange = { prefs.postRowDimImagesInDarkMode.value = it },
                    )
                }
            }
            // endregion

            // region Appearance
            item(key = "appearance") {
                Section(header = "文件") {
                    SwitchRow(
                        title = L.str(context, "Always Share Image as File"),
                        checked = alwaysShareImageAsFile,
                        onChange = { prefs.alwaysShareImageAsFile.value = it },
                    )
                    DownloadLocationRow(
                        title = L.str(context, "Download Location"),
                        valueLabel = DownloadDestination.label(downloadDirectoryUri),
                        isCustom = downloadDirectoryUri.isNotBlank(),
                        onChoose = {
                            downloadFolderPicker.launch(
                                downloadDirectoryUri.takeIf { it.isNotBlank() }?.let(Uri::parse)
                            )
                        },
                        onUseDefault = {
                            releaseDownloadDirectoryPermission(downloadDirectoryUri)
                            prefs.downloadDirectoryUri.value = ""
                        },
                    )
                }
            }
            // endregion

            // region Backend
            item(key = "backend") {
                Section(header = L.str(context, "Backend")) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        TextField(
                            value = baseURLText,
                            onValueChange = { baseURLText = it },
                            label = L.str(context, "LumaGA Backend"),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        TextButton(
                            text = L.str(context, "Apply"),
                            onClick = { prefs.setBaseURL(baseURLText.trim()) },
                            enabled = baseURLText.trim() != requestOption.baseUrlV2,
                        )
                    }
                    PickerRow(
                        title = L.str(context, "Device Identity"),
                        valueLabel = deviceLabel(context, device),
                        onClick = { picker = PickerKind.DEVICE },
                    )
                    if (device == Device.CUSTOM) {
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                            TextField(
                                value = customUAText,
                                onValueChange = { customUAText = it },
                                label = L.str(context, "Custom User-Agent"),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            TextButton(
                                text = L.str(context, "Apply"),
                                onClick = { prefs.setCustomUA(customUAText.trim()) },
                                enabled = customUAText.trim() != requestOption.customUa,
                            )
                        }
                    }
                }
            }
            // endregion

            // region Laboratory
            item(key = "laboratory") {
                Section(header = "签到") {
                    SwitchRow(
                        title = L.str(context, "Enable Clock In"),
                        checked = clockInEnabled,
                        onChange = { prefs.clockInEnabled.value = it },
                    )
                    SwitchRow(
                        title = L.str(context, "Auto Clock In on Launch"),
                        checked = autoClockInOnLaunch,
                        onChange = { prefs.autoClockInOnLaunch.value = it },
                    )
                }
            }
            // endregion

            // region About
            item(key = "about") {
                Section(
                    header = "关于",
                ) {
                    NavigationRow(
                        title = L.str(context, "About"),
                        onClick = { pushScreen(Route.About) },
                    )
                    CheckForUpdatesRow()
                }
            }
            // endregion
        }

        // Spec §6.10 floating filter capsules for this long grouped page.
        val capsuleScope = rememberCoroutineScope()
        val sections = listOf("界面","底栏","主题列表","主题详情","帖子行","文件","后端","签到","关于")
        Row(
            Modifier.align(Alignment.BottomCenter)
                .padding(bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 16.dp)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            sections.forEachIndexed { index, label ->
                val selected = listState.firstVisibleItemIndex == index
                Box(
                    Modifier.clip(RoundedCornerShape(18.dp))
                        .background(if (selected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.surfaceContainer)
                        .clickable { capsuleScope.launch { listState.animateScrollToItem(index) } }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Text(label, color = if (selected) Color.White else MiuixTheme.colorScheme.onSurface)
                }
            }
        }
      }
    }
    // region picker dialogs
    val currentPicker = picker
    when (currentPicker) {
        PickerKind.COLOR_SCHEME ->
            PickerDialog(
                title = L.str(context, "Color Scheme"),
                options = ColorSchemeMode.entries.map {
                    PickerOption(it, colorSchemeLabel(context, it))
                },
                selected = colorScheme,
                onSelect = { prefs.colorSchemeRaw.value = it.raw },
                onDismiss = { picker = null },
            )
        PickerKind.THEME_COLOR ->
            PickerDialog(
                title = L.str(context, "Theme Color"),
                options = ThemeColor.entries.map {
                    PickerOption(it, L.str(context, it.label), dot = themeColorDot(it))
                },
                selected = themeColor,
                onSelect = { prefs.themeColorRaw.value = it.raw },
                onDismiss = { picker = null },
            )
        PickerKind.DOCK_GLASS ->
            PickerDialog(
                title = L.str(context, "Glass Material"),
                options = DockGlassMaterial.entries.map {
                    PickerOption(it, dockGlassLabel(context, it))
                },
                selected = dockGlass,
                onSelect = {
                    prefs.tabDockGlassMaterialRaw.value = it.raw
                    // Picking a preset applies its full table: any custom
                    // slider block and highlight trim are reset.
                    resetGlassToPreset()
                },
                onDismiss = { picker = null },
            )
        PickerKind.HOME_FORUM -> {
            val allForums = forumListState.items
                .filterNot { it.id == "mnga" }
                .flatMap { it.forumsList }
                .distinctBy {
                    com.bugenzhao.mnga.ui.screens.forumlist.forumIdKey(it.id)
                }
            val byKey = allForums.associateBy {
                com.bugenzhao.mnga.ui.screens.forumlist.forumIdKey(it.id)
            }
            PickerDialog(
                title = L.str(context, "Home Forum"),
                options = listOf(
                    PickerOption("", L.str(context, "Default Home")),
                ) + allForums.map {
                    PickerOption(
                        com.bugenzhao.mnga.ui.screens.forumlist.forumIdKey(it.id),
                        it.name,
                    )
                },
                selected = homeForum?.let {
                    com.bugenzhao.mnga.ui.screens.forumlist.forumIdKey(it.id)
                } ?: "",
                onSelect = { key: String -> App.homeForum.set(byKey[key]) },
                onDismiss = { picker = null },
            )
        }
        PickerKind.ORDER ->
            PickerDialog(
                title = L.str(context, "Default Order"),
                options = TopicListOrder.entries.map { PickerOption(it, orderLabel(context, it)) },
                selected = defaultOrder,
                onSelect = { prefs.defaultTopicListOrderRaw.value = it.raw },
                onDismiss = { picker = null },
            )
        PickerKind.HIDE_BLOCKED ->
            PickerDialog(
                title = L.str(context, "Blocked Topics Style"),
                options = listOf(
                    PickerOption(false, L.str(context, "Redact Subject")),
                    PickerOption(true, L.str(context, "Hide Topic")),
                ),
                selected = hideBlocked,
                onSelect = { prefs.topicListHideBlocked.value = it },
                onDismiss = { picker = null },
            )
        PickerKind.WEB_API ->
            PickerDialog(
                title = L.str(context, "Web API"),
                options = WebApiStrategy.entries.map {
                    PickerOption(
                        it,
                        webApiStrategyLabel(context, it),
                        icon = webApiStrategyIcon(it),
                        iconTint = if (it == WebApiStrategy.ONLY) {
                            MiuixTheme.colorScheme.error
                        } else {
                            null
                        },
                    )
                },
                selected = webApiStrategy,
                onSelect = { prefs.topicDetailsWebApiStrategyRaw.value = it.raw },
                onDismiss = { picker = null },
            )
        PickerKind.RESUME ->
            PickerDialog(
                title = L.str(context, "Resume Reading Progress"),
                options = TopicResumeFrom.entries.map { PickerOption(it, resumeFromLabel(context, it)) },
                selected = resumeFrom,
                onSelect = { prefs.resumeTopicFromRaw.value = it.raw },
                onDismiss = { picker = null },
            )
        PickerKind.DATE_TIME ->
            PickerDialog(
                title = L.str(context, "Date Display"),
                options = DateTimeStrategy.entries.map {
                    PickerOption(it, dateTimeStrategyLabel(context, it))
                },
                selected = dateTimeStrategy,
                onSelect = { prefs.postRowDateTimeStrategyRaw.value = it.raw },
                onDismiss = { picker = null },
            )
        PickerKind.DEVICE ->
            PickerDialog(
                title = L.str(context, "Device Identity"),
                options = Device.entries.map { PickerOption(it, deviceLabel(context, it)) },
                selected = device,
                onSelect = { prefs.setDevice(it) },
                onDismiss = { picker = null },
            )
        null -> {}
    }
    // endregion

    // The update flow's dialogs, so a check started here stays visible while
    // the settings sheet is open.
    UpdateFlowDialogs()
}

// region row components

@Composable
private fun Section(
    header: String? = null,
    footer: String? = null,
    content: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        if (header != null) {
            // Miuix section title; left edge aligned with the grouped card
            // below (the list's 16dp content padding applies to both).
            com.bugenzhao.mnga.ui.components.SectionBarTitle(header)
        }
        GroupedList { Column { content() } }
        if (footer != null) {
            Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("说明", style = MaterialTheme.typography.bodySmall,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                com.bugenzhao.mnga.ui.components.HelpIcon(header ?: "说明", footer)
            }
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    SuperSwitch(
        checked = checked,
        onCheckedChange = onChange,
        title = title,
    )
}

/** A row whose current value sits in the summary; tapping opens a picker. */
@Composable
private fun PickerRow(
    title: String,
    valueLabel: String,
    onClick: () -> Unit,
) {
    SuperArrow(
        title = title,
        summary = valueLabel,
        onClick = onClick,
    )
}

/**
 * One glass fine-tuning slider: title + current value on one line, the
 * Miuix slider below. Dragging writes through to the preference store,
 * which re-resolves the glass spec app-wide immediately.
 */
@Composable
private fun GlassSliderRow(
    title: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                title,
                style = MiuixTheme.textStyles.body1,
                color = MiuixTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.weight(1f))
            Text(
                valueLabel,
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = 0,
        )
    }
}

@Composable
private fun DownloadLocationRow(
    title: String,
    valueLabel: String,
    isCustom: Boolean,
    onChoose: () -> Unit,
    onUseDefault: () -> Unit,
) {
    val context = LocalContext.current
    SuperArrow(
        title = title,
        summary = valueLabel,
        onClick = onChoose,
        endActions = {
            if (isCustom) {
                TextButton(
                    text = L.str(context, "Default"),
                    onClick = onUseDefault,
                )
            }
        },
    )
}

@Composable
private fun NavigationRow(
    title: String,
    onClick: () -> Unit,
) {
    SuperArrow(
        title = title,
        onClick = onClick,
    )
}

@Composable
private fun <T> PickerDialog(
    title: String,
    options: List<PickerOption<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    WindowDialog(
        show = true,
        title = title,
        backgroundColor = dialogGlassColor(),
        onDismissRequest = onDismiss,
    ) {
        Column(Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState())) {
            options.forEach { option ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            onSelect(option.value)
                            onDismiss()
                        }
                        .heightIn(min = 56.dp).padding(vertical = 10.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (option.value == selected) {
                        Text("✓", color = MiuixTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold)
                    } else {
                        Spacer(Modifier.size(18.dp))
                    }
                    if (option.dot != null) {
                        Box(Modifier.size(16.dp).background(option.dot, CircleShape))
                    }
                    option.icon?.let { icon ->
                        Icon(
                            icon,
                            contentDescription = null,
                            tint = option.iconTint ?: MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Text(option.label)
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(
                text = L.str(context, "Cancel"),
                onClick = onDismiss,
            )
        }
    }
}

// endregion

// region label helpers

private fun colorSchemeLabel(context: android.content.Context, mode: ColorSchemeMode): String =
    when (mode) {
        ColorSchemeMode.AUTO -> L.str(context, "Auto")
        ColorSchemeMode.LIGHT -> L.str(context, "Light")
        ColorSchemeMode.DARK -> L.str(context, "Dark")
        ColorSchemeMode.CLASSIC -> "经典屎黄色"
    }

private fun dockGlassLabel(context: android.content.Context, material: DockGlassMaterial): String =
    when (material) {
        DockGlassMaterial.CLEAR -> L.str(context, "Clear Glass")
        DockGlassMaterial.FROSTED -> L.str(context, "Frosted Glass")
        DockGlassMaterial.LIQUID -> L.str(context, "Liquid Glass")
    }
private fun fontSizeSummaryLabel(
    context: android.content.Context,
    topicListPercent: Int,
    postContentPercent: Int,
): String = when {
    topicListPercent == FontScale.DEFAULT_PERCENT &&
        postContentPercent == FontScale.DEFAULT_PERCENT ->
        L.str(context, "Standard")
    topicListPercent == postContentPercent ->
        "$topicListPercent%"
    else ->
        "${L.str(context, "Topic List Short")} $topicListPercent% · ${L.str(context, "Post Short")} $postContentPercent%"
}

private fun orderLabel(context: android.content.Context, order: TopicListOrder): String =
    when (order) {
        TopicListOrder.LAST_POST -> L.str(context, "Latest Replies")
        TopicListOrder.POST_DATE -> L.str(context, "Latest Topics")
    }

private fun resumeFromLabel(context: android.content.Context, from: TopicResumeFrom): String =
    when (from) {
        TopicResumeFrom.NONE -> L.str(context, "Disabled")
        TopicResumeFrom.LAST -> L.str(context, "Last Read Floor")
        TopicResumeFrom.HIGHEST -> L.str(context, "Highest Read Floor")
    }

private fun dateTimeStrategyLabel(
    context: android.content.Context,
    strategy: DateTimeStrategy,
): String =
    when (strategy) {
        DateTimeStrategy.AUTOMATIC -> L.str(context, "Auto")
        DateTimeStrategy.DETAILED -> L.str(context, "Detailed")
        DateTimeStrategy.TIME_AGO -> L.str(context, "Time Ago")
    }

private fun webApiStrategyLabel(context: android.content.Context, strategy: WebApiStrategy): String =
    when (strategy) {
        WebApiStrategy.DISABLED -> L.str(context, "Disabled")
        WebApiStrategy.SECONDARY -> L.str(context, "Secondary")
        WebApiStrategy.PRIMARY -> L.str(context, "Primary")
        WebApiStrategy.ONLY -> L.str(context, "Only Web API")
    }

private fun webApiStrategyIcon(strategy: WebApiStrategy): ImageVector = when (strategy) {
    WebApiStrategy.SECONDARY, WebApiStrategy.PRIMARY -> Icons.Filled.Science
    WebApiStrategy.ONLY -> Icons.Filled.Warning
    WebApiStrategy.DISABLED -> Icons.Filled.Lan
}

private fun deviceLabel(context: android.content.Context, device: Device): String =
    when (device) {
        Device.APPLE -> L.str(context, "iOS")
        Device.ANDROID -> L.str(context, "Android")
        Device.DESKTOP -> L.str(context, "Desktop")
        Device.WINDOWS_PHONE -> L.str(context, "Windows Phone")
        Device.CUSTOM -> L.str(context, "Custom")
        else -> L.str(context, "Unknown")
    }

@Composable
private fun themeColorDot(color: ThemeColor): Color {
    val dark = isSystemInDarkTheme()
    return Color(if (dark) color.darkColor else color.lightColor)
}

// endregion

/**
 * Switches the home-screen launcher icon (Settings -> Use NGA Classic
 * Icon). Delegates to [com.bugenzhao.mnga.util.LauncherIconUtil], which
 * owns the three launcher aliases: the classic icon wins when chosen;
 * otherwise the default icon follows the system day/night mode while
 * the follow switch (Settings -> Launcher Icon Follows System
 * Day/Night, default on) allows it.
 */
private fun applyLauncherIcon(context: android.content.Context, useNGA: Boolean) {
    com.bugenzhao.mnga.util.LauncherIconUtil.apply(
        context,
        useNGA,
        com.bugenzhao.mnga.App.prefs.iconFollowSystemDayNight.value,
    )
}
