package com.bugenzhao.mnga.ui.root

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Modifier
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Per-screen backdrop plumbing for the floating faces that live inside a
 * screen — popup menus above all (v1.7.6), the generalisation of the
 * dock's v1.7.2 architecture ("the Dock standard" the user approved in
 * v1.7.5):
 *
 * - the **recorder** is the host screen's own scrolling content root,
 *   recorded for the screen's whole composition lifetime — never
 *   attached/detached when a consumer appears;
 * - the **consumer** sits outside that recorded subtree;
 * - the effect chain is the one shared defaultGlassSpec.
 *
 * Why a screen-level [CompositionLocal]: Miuix 0.8.8's SuperListPopup
 * does not compose its content at the anchor call site. `PopupLayout`
 * (MiuixPopupUtils) stores the content lambda into a `PopupState` via
 * rememberUpdatedState + SideEffect, and the Scaffold's `MiuixPopupHost`
 * composes it later, inside the host slot of the (root) Scaffold.
 * Composition locals therefore resolve at the HOST, not at the call
 * site — a local provided around the `MiuixDropdownMenu` call never
 * reaches the panel. Providing [LocalScreenBackdrop] above the screen's
 * outermost Scaffold covers both the content and the popup host, which
 * are both its descendants, so the panel reads the screen's backdrop.
 *
 * The 1.7.3 crash geometry is excluded by construction: the consumer
 * (popup host slot of the Scaffold) is a sibling of the recorded content
 * root, never inside it, and the recording node lives and dies with the
 * screen, not with any menu. Where a screen already records a backdrop
 * for another consumer (the tab roots record the dock's, TopicList its
 * FAB's, TopicDetails its page capsule's), that same recording is the
 * screen backdrop — one recording, several consumers, all outside the
 * recorded subtree.
 *
 * Full-surface glass audit (v1.8.1) — what is NOT backdrop glass, and
 * why each item stays that way:
 * - **Miuix SuperBottomSheet panels** (post editor, attachments,
 *   signature editor): Miuix 0.8.8 composes
 *   them in their own Dialog window. (The jump-to-floor selector
 *   left this list in v1.8.5: on device it never appeared from
 *   inside a navigation entry, so it is an in-window overlay now —
 *   see TopicJumpSelector.kt.) A backdrop texture lives in the
 *   activity window's graphics layer; another window cannot sample
 *   it — the same hard limit as the v1.7.4 menu crash, not a styling
 *   choice. The in-window alternative would be Miuix's Overlay*
 *   family, which needs an overlay host installed at the root plus a
 *   per-sheet migration of dismissal/IME semantics; not attempted
 *   blind (no runtime verification available for the editor flow).
 * - **Dialogs** (settings pickers, login, cache, update flow, delete
 *   confirmations, …): since v1.10.0 these are host-layer overlays
 *   (GlassDialog.kt) rendered at the root outside every recording,
 *   sampling this registry's active backdrop (dock backdrop as
 *   fallback) — true glass, no longer separate windows. While a
 *   dialog is present the dock/capsule/back-to-top glass layers hide.
 * - **Switches** (Miuix SuperSwitch): drawn by the library with no
 *   backdrop hook, and every switch sits inside the scrolling content
 *   that is itself the recorded subtree — a backdrop consumer there
 *   would sample its own recording, the forbidden geometry above.
 *   A tint-styled app-drawn switch would be a global settings-UI
 *   restyle; it needs the user's visual sign-off first, not a blind
 *   swap.
 * - **Attached top bars** on secondary screens (Miuix
 *   SmallTopAppBar / Material TopAppBar in Scaffold slots): attached
 *   chrome, not floating surfaces — content does not scroll beneath
 *   them, so there is nothing for glass to sample. The app's glass
 *   top elements are the floating in-content headers, which are
 *   already glass.
 * - **System Toasts** (`android.widget.Toast`): rendered by the
 *   system, not the app. The app's own toast host IS glass (it reads
 *   the registry above).
 * - Screens that publish no screen backdrop (search, history,
 *   messages, settings, misc) have no in-window floating consumers —
 *   their menus/dialogs are all window-based (above) — so recording
 *   one would buy nothing; if a floating consumer is ever added to
 *   such a screen, it joins this plumbing first.
 * The image viewer's buttons are the one Dialog-window exception that
 * IS true glass: the viewer records and consumes inside its own
 * window (see ImageViewer.kt), which works because the sampled
 * content lives in the same window.
 *
 * Second sweep (v1.8.4) — the header control layer joins, with
 * two of its three conversions REVERTED in v1.8.6 after device
 * evidence falsified the geometry assumption behind them:
 * - The topic list's header round buttons (home-forum picker, range,
 *   more, search) and its unselected filter chips were made glass
 *   in v1.8.4 on the assumption that a consumer in the Column ABOVE
 *   the recorded list box samples "the texture's top edge (page
 *   background)". It does not: the consumer's position maps outside
 *   the recorded texture, and the v1.8.5 device screenshots (light
 *   theme) show the buttons filled with magnified glyph fragments
 *   of the first topic titles, washed-out and dirty. Kyant's
 *   drawBackdrop exposes no sample-offset/clamp control to correct
 *   the mapping, so v1.8.6 reverts buttons and chips to the v1.8.3
 *   plain forms. The refresh FAB keeps its glass: it floats OVER
 *   the recorded list (inside the texture's bounds), the geometry
 *   proven since v1.7.1.
 * - The home tab's TopAppBar icon buttons (picker, bell, search,
 *   more) were made glass circles in v1.8.4 with the same
 *   above-the-recording sampling of the dock backdrop — reverted
 *   to plain IconButtons in v1.8.6 for the same reason. The topic
 *   screen's header star / more circles were kept glass then on the
 *   assumption that their flat, crash-isolated recording made the
 *   offset error invisible; v1.8.6's device screenshots falsified
 *   that too — faceted ghost shapes and a washed-out fill inside
 *   the circles, and an orange dispersion wedge inside the round
 *   reply button (also sampled, in-bounds) under the liquid
 *   preset's 24/24dp lens + dispersion. v1.8.7 converts all three
 *   topic-details buttons to the NON-sampling frosted material
 *   (frostedGlass / FrostedGlassButton in GlassSurface.kt): no
 *   texture, no effect chain, deterministic. The details backdrop
 *   itself stays, still sampled by that screen's menus and the
 *   toast host (large, veil-dominant faces; no reported artifact).
 *   Lesson: a uniform recorded texture does NOT make a sampled
 *   consumer safe — the lens/dispersion chain and out-of-bounds
 *   sampling can still fabricate structure, and Kyant exposes no
 *   clamp to rule it out.
 *   v1.8.8 follow-up: the device patch survived v1.8.7's material
 *   swap essentially pixel-for-pixel, so it never came from the
 *   outer material at all. Two residual layers were removed: the
 *   header pair's INNER Miuix IconButton (its own Box + miuixShape
 *   clip layer; its source-verified defaults paint no background —
 *   backgroundColor is Color.Unspecified and its min size is
 *   exactly the circle's 40.dp — but it was the one inner layer
 *   both builds shared) is gone, the circles own their clicks and
 *   hold bare Icons; and the frosted veil itself was too thin
 *   (0.48 alpha, no blur), letting shapes beneath the disc show
 *   through — frostedGlass now enforces a ~0.9 per-scheme opacity
 *   floor, decoupled from the sampled spec. Remaining stack for
 *   all three buttons: dense uniform veil + rim + icon, nothing
 *   else drawable.
 * - v1.8.5's GlassTopBarBackground (a full-width glass layer under
 *   the transparent TopAppBar of the home / favorites /
 *   personal-center tab roots, sampling the same backdrops from
 *   the bar slot) crashed Favorites and Personal Center on open
 *   on device. Removed in v1.8.6 (component and all three usages);
 *   those bars stay plain transparent. The forum directory got no
 *   such layer in v1.8.5 and never crashed — the three converted
 *   roots are the whole blast radius. Do not re-add bar-slot
 *   consumers over a tab root's dock backdrop.
 * - NOT converted, by geometry: the forum directory's title-row
 *   buttons and the favorites / personal-center headers live INSIDE
 *   their screens' recorded scrolling content (the tab roots record
 *   the whole scrolling root for the dock) — glass there would be a
 *   consumer inside its own recording, the forbidden geometry.
 *   Same for every in-list row button everywhere.
 * - v1.8.11 §9.6 promotion: the ban above covers SAMPLING consumers
 *   only. The layout spec's non-sampling glass clause (frost fill +
 *   highlight rim, no texture read) is geometry-free, so the plain
 *   forms the sampling ban left behind — the topic-list header
 *   circles, the home/favorites top-bar buttons, the subpage back
 *   buttons — now wear the frostedGlass material via
 *   FrostedCircleButton, and every dialog / bottom-sheet surface
 *   takes the matching dialogGlassColor veil. Sampling surfaces are
 *   unchanged.
 */
val LocalScreenBackdrop = compositionLocalOf<LayerBackdrop?> { null }

/**
 * Which participating screen is on top, for root-level consumers (the
 * toast host) that sit outside every screen subtree and so cannot read
 * [LocalScreenBackdrop]. Screens register their backdrop for their
 * composition lifetime via [ScreenBackdropProvider]; the registry is a
 * stack in composition order, so its top is the most recently composed
 * still-alive screen — with keep-alive navigation that tracks the
 * navigation stack: pushes register later (on top), pops dispose (and
 * unregister) the leaving screen.
 *
 * Generic over the backdrop type so the stack semantics are unit
 * testable without a graphics layer; production uses
 * `ScreenBackdropRegistry<LayerBackdrop>`.
 */
class ScreenBackdropRegistry<T : Any> {
    private val entries = mutableStateListOf<T>()

    /** The topmost participating screen's backdrop, if any. */
    val activeBackdrop: T? get() = entries.lastOrNull()

    internal fun register(backdrop: T) {
        if (backdrop !in entries) entries.add(backdrop)
    }

    internal fun unregister(backdrop: T) {
        entries.remove(backdrop)
    }
}

/** Provided once by the root, above both the navigation surface and the
 * global overlays, so screens can register and the toast host can read. */
val LocalScreenBackdropRegistry =
    compositionLocalOf<ScreenBackdropRegistry<LayerBackdrop>?> { null }

/**
 * Publishes [backdrop] as this screen's [LocalScreenBackdrop] (menus in
 * this screen sample it) and registers it with the root
 * [ScreenBackdropRegistry] (toasts sample the topmost screen's) for the
 * provider's composition lifetime. Must wrap the screen's outermost
 * Scaffold — see the file doc for why.
 *
 * A null [backdrop] is a pass-through (no local provided, nothing
 * registered): consumers in the subtree then take their tint fallback.
 */
@Composable
fun ScreenBackdropProvider(
    backdrop: LayerBackdrop?,
    content: @Composable () -> Unit,
) {
    val registry = LocalScreenBackdropRegistry.current
    DisposableEffect(registry, backdrop) {
        if (backdrop != null) registry?.register(backdrop)
        onDispose {
            if (backdrop != null) registry?.unregister(backdrop)
        }
    }
    if (backdrop == null) {
        content()
    } else {
        CompositionLocalProvider(LocalScreenBackdrop provides backdrop, content = content)
    }
}

/**
 * The recording modifier for a screen's scrolling content root: records
 * into the screen backdrop published by the enclosing
 * [ScreenBackdropProvider], or is a no-op when the screen does not
 * participate. Mirrors `rememberDockBackdropSourceModifier`. The
 * recording always carries its page-background underlay (see
 * [recordedPageBackground]).
 */
@Composable
fun rememberScreenBackdropSourceModifier(): Modifier {
    val backdrop = LocalScreenBackdrop.current
    return if (backdrop != null) {
        Modifier.layerBackdrop(backdrop).recordedPageBackground()
    } else {
        Modifier
    }
}

/**
 * The page background as an underlay drawn INSIDE a recording node,
 * beneath its content — the Miuix Scaffold's default container color
 * (`colorScheme.surface`), the very value every screen backs its
 * content with, read from the same theme so it can never drift from
 * what is on screen.
 *
 * Why it must live inside the recording (v1.7.8): Kyant records exactly
 * what the recording node draws. That container color is painted by an
 * ANCESTOR of every screen's content root (the screen's Scaffold), so
 * recordings used to hold only the scrolling content itself. Over the
 * screens' undrawn regions — spacing, list tails, and above all the
 * ≈94dp of bottom content padding the tab roots keep clear of the
 * dock — the texture stayed transparent, and a glass surface sampling
 * it blurred / refracted see-through pixels to near-black: the dock
 * read as a smoked-black capsule whatever the material, its backdrop
 * invisible rather than veiled. The sister forks record whole pages
 * (background included), which is why the identical spec read clear
 * there. Painting the background as the recording's own first layer
 * makes the texture an opaque page again; on screen nothing changes,
 * the same color already shows through those regions.
 */
@Composable
fun Modifier.recordedPageBackground(): Modifier =
    this.background(MiuixTheme.colorScheme.surface)
