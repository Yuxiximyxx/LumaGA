package com.bugenzhao.mnga.ui.screens.misc

import androidx.compose.ui.graphics.Color

import android.net.Uri
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bugenzhao.mnga.ui.components.TopBarBackButton
import com.bugenzhao.mnga.App
import com.bugenzhao.mnga.BuildConfig
import com.bugenzhao.mnga.R
import com.bugenzhao.mnga.model.UpdateState
import com.bugenzhao.mnga.ui.components.GroupedList
import com.bugenzhao.mnga.ui.components.GroupedRow
import com.bugenzhao.mnga.ui.components.TopBarProgressiveBlur
import com.bugenzhao.mnga.ui.components.liquidGlass
import com.bugenzhao.mnga.ui.components.rememberTopBarBlurState
import com.bugenzhao.mnga.ui.components.topBarBlurSource
import com.bugenzhao.mnga.ui.nav.Navigator
import com.bugenzhao.mnga.ui.root.rememberGlassSettings
import com.bugenzhao.mnga.util.Constants
import com.bugenzhao.mnga.util.L
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * About page, rebuilt (v1.8.14) on the Marea about-page paradigm:
 *
 * - Header: the app icon rides a liquid-glass panel over a recorded
 *   page background (the surface plus Marea's primary-tinted
 *   gradient — the recorded layer holds no glass, so the sampling
 *   red line holds), then the app name, the version line and a
 *   primary "Check for Updates" button driving the existing
 *   app-scoped update flow ([UpdateFlowDialogs] renders its dialogs).
 * - "Version" card: version name + the system version line.
 * - "Project" card: the project address — this fork's own repository
 *   ([Constants.GitHub]); the upstream's leftover entries are gone.
 * - Footer: a one-line intro and the copyright line.
 */
@Composable
fun AboutScreen(navigator: Navigator? = null) {
    val context = LocalContext.current
    val glass = rememberGlassSettings()
    val backdrop = rememberLayerBackdrop()
    val topBarBlurState = rememberTopBarBlurState()
    val colors = MiuixTheme.colorScheme

    fun open(url: String) {
        App.openURL.open(Uri.parse(url), inApp = false, prefs = App.prefs)
    }

    Scaffold(
        contentWindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
            .exclude(WindowInsets.navigationBars),
        topBar = {
            // §9.8: progressive blur under the bar; the frosted back
            // button stays an independent glass button above it.
            TopBarProgressiveBlur(topBarBlurState) {
                SmallTopAppBar(
                    color = Color.Transparent, // v1.8.5: no solid top band
                    title = L.str(context, "About"),
                    navigationIcon = {
                        TopBarBackButton(onClick = { navigator?.pop() })
                    },
                )
            }
        },
    ) { padding ->
        // §9.8 (v1.8.15): the Haze source is the WHOLE content root —
        // background layer included. In v1.8.14 only the LazyColumn
        // was marked, so the bar's blur captured nothing of this
        // page's gradient background (it lives in the sibling layer
        // below) and the band rendered as flat tint over black: a
        // hard horizontal seam where the bar ended and the directly
        // drawn gradient began. With the background inside the
        // source, the band blurs the same gradient the page shows
        // and the top reads as one continuous surface.
        Box(Modifier.fillMaxSize().topBarBlurSource(topBarBlurState)) {
            // The recorded page background: flat surface plus the
            // gradient the header's glass panel refracts. It fills the
            // whole screen (under the transparent top bar, Marea-style
            // immersion); the list above it is never recorded.
            Box(
                Modifier
                    .fillMaxSize()
                    .layerBackdrop(backdrop)
                    .background(colors.surface),
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to colors.primary.copy(alpha = 0.38f),
                                0.45f to Color.Transparent,
                                1f to colors.secondaryContainer.copy(alpha = 0.34f),
                            ),
                        ),
                )
            }

            LazyColumn(
                // §9.8: the list extends under the top bar (the
                // Scaffold's top inset moves into the list's own top
                // content padding, so the first screenful is unchanged
                // and scrolled content enters the blur band). The blur
                // source sits on the root Box above, not here — see
                // the v1.8.15 note there.
                Modifier
                    .fillMaxSize()
                    .padding(bottom = padding.calculateBottomPadding()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp + padding.calculateTopPadding(), bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 24.dp),
            ) {
                item(key = "header") {
                    Column(
                        Modifier.fillMaxWidth().padding(top = 28.dp, bottom = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        // Glass panel holding the app icon (Marea: 92dp
                        // panel, 26dp corners).
                        Box(
                            Modifier
                                .size(92.dp)
                                .liquidGlass(
                                    backdrop,
                                    RoundedCornerShape(26.dp),
                                    glass.spec,
                                    glass.scheme,
                                    shadowRadius = 12.dp,
                                    debugShowSample = glass.debugShowSample,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                // 独立 PNG（adaptive-icon XML 不支持 painterResource）。
                                painter = painterResource(R.drawable.ic_launcher_about),
                                contentDescription = null,
                                modifier = Modifier.size(64.dp).clip(RoundedCornerShape(16.dp)),
                            )
                        }

                        Spacer(Modifier.height(18.dp))

                        Text(
                            // Brand name, intentionally not localized.
                            "泥坛",
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                            fontSize = 13.sp,
                            color = colors.onSurfaceVariantSummary,
                        )

                        Spacer(Modifier.height(16.dp))

                        val updateModel = App.update
                        val updateState by updateModel.state.collectAsState()
                        val checking = updateState is UpdateState.Checking
                        Button(
                            onClick = { if (!updateModel.isBusy) updateModel.check() },
                            enabled = !updateModel.isBusy,
                            modifier = Modifier.width(200.dp),
                            cornerRadius = 24.dp,
                            minHeight = 48.dp,
                            colors = ButtonDefaults.buttonColorsPrimary(),
                        ) {
                            if (checking) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                )
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(
                                text = if (checking) {
                                    L.str(context, "Checking")
                                } else {
                                    L.str(context, "Check for Updates")
                                },
                                style = MiuixTheme.textStyles.button,
                            )
                        }
                    }
                }

                item(key = "version") {
                    Column(Modifier.fillMaxWidth()) {
                        SmallTitle(
                            text = L.str(context, "Version"),
                            insideMargin = PaddingValues(start = 4.dp, bottom = 8.dp),
                        )
                        GroupedList {
                            Column {
                                GroupedRow(
                                    // Brand name, intentionally not localized.
                                    title = "泥坛",
                                    subtitle = BuildConfig.VERSION_NAME,
                                )
                                GroupedRow(
                                    title = L.str(context, "System Version"),
                                    subtitle = "Android ${Build.VERSION.RELEASE} · API ${Build.VERSION.SDK_INT}",
                                )
                            }
                        }
                    }
                }

                item(key = "project") {
                    Column(Modifier.fillMaxWidth()) {
                        SmallTitle(
                            text = L.str(context, "Project"),
                            insideMargin = PaddingValues(start = 4.dp, bottom = 8.dp),
                        )
                        GroupedList {
                            Column {
                                GroupedRow(
                                    onClick = { open(Constants.GitHub.repoUrl) },
                                    title = L.str(context, "Project Address"),
                                    subtitle = Constants.GitHub.repoUrl,
                                )
                            }
                        }
                    }
                }

                item(key = "footer") {
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            L.str(context, "Nitan · An NGA forum client"),
                            fontSize = 12.sp,
                            color = colors.onSurfaceVariantSummary,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Copyright © 2026 Yuxiximyxx. All rights reserved.",
                            fontSize = 11.sp,
                            color = colors.onSurfaceVariantSummary.copy(alpha = 0.8f),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }

    UpdateFlowDialogs()
}
