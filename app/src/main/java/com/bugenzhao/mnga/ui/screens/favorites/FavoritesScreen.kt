package com.bugenzhao.mnga.ui.screens.favorites


import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseIn
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Create
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.extra.WindowDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.bugenzhao.mnga.ui.root.ScreenBackdropProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bugenzhao.mnga.logicCallAsync
import com.bugenzhao.mnga.model.PlusFeature
import com.bugenzhao.mnga.model.PlusModel
import com.bugenzhao.mnga.model.ToastModel
import com.bugenzhao.mnga.model.appScope
import com.bugenzhao.mnga.protos.datamodel.FavoriteTopicFolder
import com.bugenzhao.mnga.protos.datamodel.Topic
import com.bugenzhao.mnga.protos.service.AsyncRequest
import com.bugenzhao.mnga.protos.service.FavoriteFolderModifyRequest
import com.bugenzhao.mnga.protos.service.TopicFavorRequest
import com.bugenzhao.mnga.protos.service.TopicFavorResponse
import androidx.compose.ui.graphics.Color
import com.bugenzhao.mnga.ui.components.AdaptiveFooter
import com.bugenzhao.mnga.ui.components.DialogConfirmRow
import com.bugenzhao.mnga.ui.components.FrostedCircleButton
import com.bugenzhao.mnga.ui.components.TopBarProgressiveBlur
import com.bugenzhao.mnga.ui.components.dialogGlassColor
import com.bugenzhao.mnga.ui.components.rememberTopBarBlurState
import com.bugenzhao.mnga.ui.components.topBarBlurSource
import com.bugenzhao.mnga.ui.components.MiuixDropdownMenu
import com.bugenzhao.mnga.ui.components.MiuixMenuHeader
import com.bugenzhao.mnga.ui.components.MiuixMenuItem
import com.bugenzhao.mnga.ui.components.ErrorPlaceholder
import com.bugenzhao.mnga.ui.components.ListPlaceholder
import com.bugenzhao.mnga.ui.nav.Navigator
import com.bugenzhao.mnga.ui.nav.Route
import com.bugenzhao.mnga.ui.screens.topiclist.TopicRow
import com.bugenzhao.mnga.util.Haptics
import com.bugenzhao.mnga.util.L
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** The default folder forced first, mirroring `sortedFolders`. */
private fun List<FavoriteTopicFolder>.sortedFolders(): List<FavoriteTopicFolder> =
    sortedByDescending { it.isDefault }

/**
 * All favorite deletes share one app-lifetime queue. NGA's write endpoint is
 * sensitive to bursts, while a composition-scoped queue is cancelled as soon
 * as the user leaves the favorites screen and silently drops pending deletes.
 */
private val favoriteDeleteMutex = Mutex()

/**
 * Favorite topics grouped by folder, a port of `FavoriteTopicListView`: a
 * paged topic list for the selected folder, folder management menu
 * (rename/delete/make default/create/switch) and swipe-to-delete rows.
 */
@OptIn(ExperimentalMaterial3Api::class)
/**
 * Entry point: publishes the dock backdrop as this screen's backdrop
 * (v1.8.0, when Favorites became a dock tab root): the favorite list
 * records into it while this tab is current — one recording serving
 * the dock below and this screen's popup menus, the same arrangement
 * as the home tab (see DockBackdrop.kt / ScreenBackdrop.kt).
 */
@Composable
fun FavoritesScreen(navigator: Navigator, initialFolderId: String? = null) {
    ScreenBackdropProvider(com.bugenzhao.mnga.ui.root.LocalDockBackdrop.current) {
        FavoritesScreenContent(navigator, initialFolderId)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FavoritesScreenContent(navigator: Navigator, initialFolderId: String? = null) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    // §9.6 non-sampling glass for this screen's dialogs (hoisted: the
    // dialog calls sit inside conditional branches below).
    val dialogBg = dialogGlassColor()

    val favoritesVM: FavoritesViewModel = viewModel()
    val foldersModel = favoritesVM.foldersModel
    val folders by foldersModel.folders.collectAsState()
    var currentFolder by remember { mutableStateOf<FavoriteTopicFolder?>(null) }

    // v1.7.7: a folder switch used to swap the whole list in place — a
    // hard cut, and the only content switch in the Mine area with no
    // animation at all. The content column is now driven by
    // [displayedFolder], which lags the selection while the column fades
    // out and back in (asymmetric, mirroring the tab crossfade's
    // longer-enter/shorter-exit: 110ms out, 190ms in). A fade-through
    // rather than a crossfade is deliberate: rows of two folders can
    // register the same shared-container key (a topic favorited into
    // both), so the two lists must never be composed at the same time.
    var displayedFolder by remember { mutableStateOf<FavoriteTopicFolder?>(null) }
    val folderContentAlpha = remember { Animatable(1f) }
    // First resolution and same-folder updates (rename, restore) apply
    // in place — the page push already animates the entrance, and a
    // rename must not blink the list.
    LaunchedEffect(currentFolder) {
        val target = currentFolder
        if (target == null || displayedFolder == null ||
            displayedFolder?.id == target.id
        ) {
            displayedFolder = target
        }
    }
    LaunchedEffect(currentFolder?.id) {
        val target = currentFolder
        if (target == null) {
            // The shown folder was deleted mid-fade: never leave the
            // content stuck at a partial alpha.
            folderContentAlpha.snapTo(1f)
            return@LaunchedEffect
        }
        val shown = displayedFolder
        if (shown == null || shown.id == target.id) return@LaunchedEffect
        folderContentAlpha.animateTo(0f, tween(110, easing = EaseIn))
        displayedFolder = target
        folderContentAlpha.animateTo(1f, tween(190, easing = EaseOut))
    }

    // Load folders on entry, keeping the previous selection when possible.
    // The ViewModel (and the loaded folder list) survives pop-backs, so only
    // a first entry or process death triggers a fetch.
    LaunchedEffect(Unit) {
        if (currentFolder == null && foldersModel.folders.value.isEmpty()) {
            foldersModel.load(force = true)
        }
    }
    LaunchedEffect(folders) {
        if (folders.isNotEmpty()) {
            val restored = folders.firstOrNull { it.id == currentFolder?.id }
                ?: favoritesVM.currentFolderId?.let { id -> folders.firstOrNull { it.id == id } }
                ?: folders.firstOrNull { it.id == initialFolderId }
                ?: folders.firstOrNull { it.isDefault }
                ?: folders.first()
            if (restored.id != currentFolder?.id) {
                currentFolder = restored
                favoritesVM.currentFolderId = restored.id
            }
        } else if (currentFolder != null && folders.none { it.id == currentFolder?.id }) {
            currentFolder = null
        }
    }

    var folderMenuExpanded by remember { mutableStateOf(false) }
    var showingRename by remember { mutableStateOf(false) }
    var showingCreate by remember { mutableStateOf(false) }
    var showingDeleteConfirmation by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }

    fun modifyCurrent(build: (FavoriteFolderModifyRequest.Builder) -> Unit) {
        val folder = currentFolder ?: return
        val builder = FavoriteFolderModifyRequest.newBuilder().setFolderId(folder.id)
        build(builder)
        scope.launch {
            val ok = foldersModel.modify(builder.build())
            if (ok) Haptics.play(view, Haptics.NotificationType.SUCCESS)
        }
    }

    val topBarBlurState = rememberTopBarBlurState()
    Scaffold(
        contentWindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
            .exclude(WindowInsets.navigationBars),
        topBar = {
            // A dock tab root since v1.8.0: no back button; the large
            // TopAppBar matches the home tab's title bar.
            // Transparent since v1.8.5 (no solid top band). The bar
            // itself must not sample: v1.8.5 laid a Kyant glass
            // background layer sampling this screen's backdrop under
            // the bar, and on device this screen (and Personal
            // Center) crashed on open; removed in v1.8.6 (see
            // ScreenBackdrop.kt). §9.8 (v1.8.14) wraps the bar in the
            // Haze progressive blur instead — Haze captures the
            // content subtree itself, not the Kyant texture, so the
            // crash geometry does not transfer; the bar stays
            // non-sampling.
            TopBarProgressiveBlur(topBarBlurState) {
            TopAppBar(
                title = L.str(context, "Favorite Topics"),
                color = Color.Transparent,
                actions = {
                    // Box anchor so the folder popup attaches to this
                    // button (phase 3 Miuix menu anchoring).
                    Box {
                        FrostedCircleButton(onClick = { folderMenuExpanded = true }) {
                            Icon(
                                if (currentFolder?.isDefault == true) {
                                    Icons.Outlined.FolderOpen
                                } else {
                                    Icons.Outlined.Folder
                                },
                                contentDescription = L.str(context, "Folder"),
                            )
                        }
                        FolderMenu(
                        expanded = folderMenuExpanded,
                        onDismiss = { folderMenuExpanded = false },
                        folders = folders.sortedFolders(),
                        currentFolder = currentFolder,
                        onSwitchFolder = { folder ->
                            if (folder.id != currentFolder?.id &&
                                PlusModel.checkPlus(PlusFeature.MULTI_FAVORITE)
                            ) {
                                currentFolder = folder
                                favoritesVM.currentFolderId = folder.id
                            }
                        },
                        onMakeDefault = { modifyCurrent { it.setSetDefault(true) } },
                        onRename = {
                            newName = currentFolder?.name.orEmpty()
                            showingRename = true
                        },
                        onDelete = { showingDeleteConfirmation = true },
                            onCreate = {
                                newName = ""
                                showingCreate = true
                            },
                        )
                    }
                },
            )
            }
        },
    ) { padding ->
        // Miuix 0.8.8 SmallTopAppBar has no subtitle slot; the current
        // folder name (the old subtitle) is folded into a header label
        // above the list so the information stays on screen.
        // §9.8 note: the column keeps the Scaffold's top inset — the
        // folder label is a fixed sub-header in flow, so the list
        // below it can never scroll into the bar region; the column
        // still carries the blur source and the band renders its
        // tint form, the same face other pages show at rest.
        Column(
            Modifier.fillMaxSize().padding(padding)
                .topBarBlurSource(topBarBlurState)
                .graphicsLayer { alpha = folderContentAlpha.value },
        ) {
            Text(
                displayedFolder?.name ?: L.str(context, "Default Folder"),
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            Box(Modifier.fillMaxSize()) {
                val folder = displayedFolder
                if (folder == null) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else {
                    FavoriteTopicList(folder = folder, navigator = navigator)
                }
            }
        }
    }

    // Rename dialog.
    if (showingRename) {
        WindowDialog(
            show = true,
            title = L.str(context, "Rename Folder"),
            backgroundColor = dialogBg,
            onDismissRequest = { showingRename = false },
        ) {
            TextField(
                value = newName,
                onValueChange = { newName = it },
                label = L.str(context, "Folder Name"),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(
                    text = L.str(context, "Cancel"),
                    onClick = { showingRename = false },
                )
                TextButton(
                    text = L.str(context, "Done"),
                    onClick = {
                        modifyCurrent { it.setRename(newName) }
                        showingRename = false
                    },
                )
            }
        }
    }
    // Create-folder dialog.
    if (showingCreate) {
        WindowDialog(
            show = true,
            title = L.str(context, "New Folder"),
            backgroundColor = dialogBg,
            onDismissRequest = { showingCreate = false },
        ) {
            TextField(
                value = newName,
                onValueChange = { newName = it },
                label = L.str(context, "Folder Name"),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(
                    text = L.str(context, "Cancel"),
                    onClick = { showingCreate = false },
                )
                TextButton(
                    text = L.str(context, "Done"),
                    onClick = {
                        val name = newName.trim()
                        showingCreate = false
                        if (name.isNotEmpty()) {
                            scope.launch {
                                val id = foldersModel.create(name)
                                if (id != null) {
                                    Haptics.play(view, Haptics.NotificationType.SUCCESS)
                                }
                            }
                        }
                    },
                )
            }
        }
    }
    // Delete confirmation.
    if (showingDeleteConfirmation) {
        WindowDialog(
            show = true,
            title = L.str(context, "Delete the folder and all its topics?"),
            backgroundColor = dialogBg,
            onDismissRequest = { showingDeleteConfirmation = false },
        ) {
            DialogConfirmRow(
                cancelText = L.str(context, "Cancel"),
                confirmText = L.str(context, "Delete"),
                onCancel = { showingDeleteConfirmation = false },
                onConfirm = {
                    modifyCurrent { it.setDelete(true) }
                    showingDeleteConfirmation = false
                },
                dangerConfirm = true,
            )
        }
    }
}

/**
 * The folder picker + management dropdown (SS15).
 *
 * Phase 3: rebuilt on the shared Miuix menu components (see
 * ui/components/MiuixMenu.kt) - the two-line folder entries and the
 * current-folder header are MiuixMenuItem summaries / a MiuixMenuHeader,
 * which Miuix 0.8.8's own DropdownImpl rows could not express.
 */
@Composable
private fun FolderMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    folders: List<FavoriteTopicFolder>,
    currentFolder: FavoriteTopicFolder?,
    onSwitchFolder: (FavoriteTopicFolder) -> Unit,
    onMakeDefault: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onCreate: () -> Unit,
) {
    val context = LocalContext.current
    MiuixDropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        if (currentFolder != null) {
            MiuixMenuHeader(
                text = "#${currentFolder.id} ${currentFolder.name}",
                summary = if (currentFolder.isDefault) L.str(context, "Default") else null,
            )
            if (!currentFolder.isDefault) {
                MiuixMenuItem(
                    text = L.str(context, "Make Default"),
                    icon = Icons.Outlined.FolderOpen,
                    onClick = {
                        onMakeDefault()
                        onDismiss()
                    },
                )
            }
            MiuixMenuItem(
                text = L.str(context, "Rename"),
                icon = Icons.Outlined.Create,
                onClick = {
                    onRename()
                    onDismiss()
                },
            )
            MiuixMenuItem(
                text = L.str(context, "Delete"),
                icon = Icons.Outlined.Delete,
                onClick = {
                    onDelete()
                    onDismiss()
                },
            )
        }
        // Folder switcher.
        folders.forEach { folder ->
            MiuixMenuItem(
                text = folder.name,
                summary = if (folder.isDefault) L.str(context, "Default Folder") else null,
                showCheck = folder.id == currentFolder?.id,
                onClick = { onSwitchFolder(folder) },
            )
        }
        MiuixMenuItem(
            text = L.str(context, "New Folder"),
            icon = Icons.Outlined.Add,
            onClick = {
                onCreate()
                onDismiss()
            },
        )
    }
}

/**
 * The paged favorite-topic list of one folder with swipe-to-delete (SS15).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FavoriteTopicList(folder: FavoriteTopicFolder, navigator: Navigator) {
    val context = LocalContext.current

    // The per-folder paged list lives in the entry-scoped ViewModel: it
    // survives pop-backs (composition is disposed, ViewModel is not), so
    // returning here does not refetch.
    val favoritesVM: FavoritesViewModel = viewModel()
    val dataSource = favoritesVM.topicDataSource(folder.id)
    val state by dataSource.state.collectAsState()

    // Load on first entry only: after a pop-back the ViewModel still holds
    // the data, so notLoaded is false and nothing is refetched.
    LaunchedEffect(folder.id) {
        if (dataSource.notLoaded) dataSource.initialLoad()
    }

    val listState = rememberLazyListState()
    // Optimistically hidden rows after swipe-delete (no refresh, no flash).
    val hiddenIds = remember(folder.id) { mutableStateListOf<String>() }
    // Ids with a delete RPC in flight: guards against confirmValueChange
    // firing more than once for a single swipe sending duplicate deletes.
    val deletingIds = remember(folder.id) { mutableStateSetOf<String>() }
    val visibleItems = state.items.filter { it.id !in hiddenIds }

    // Use the same global unfavorite request as the topic-details menu. The
    // folder-specific variant can return success without actually removing
    // the topic, so it reappears the next time the list is fetched.
    // Optimistic: the caller hides the row immediately; the caller un-hides it
    // only if all retries fail.
    // No isFavored check and no refresh — the server response cache may
    // be stale.
    //
    // 连续删除时 NGA 的 nuke.php 写接口可能限流/抖动导致偶发失败：
    // 删除请求串行化发出，失败时带退避重试（最多 3 次），全部失败才
    // 通知调用方恢复该行。
    suspend fun requestDeleteFavorite(topicId: String): Pair<Boolean, String?> {
        var lastError: String? = null
        repeat(3) { attempt ->
            if (attempt > 0) delay(1000L * attempt)
            val result = logicCallAsync(
                AsyncRequest.newBuilder()
                    .setTopicFavor(
                        TopicFavorRequest.newBuilder()
                            .setTopicId(topicId)
                            .setOperation(TopicFavorRequest.Operation.DELETE)
                            .build()
                    )
                    .build(),
                TopicFavorResponse.parser(),
            )
            if (result.isSuccess) return true to null
            lastError = result.exceptionOrNull()?.message
        }
        return false to lastError
    }
    fun deleteFavorite(topicId: String, onSettled: (Boolean) -> Unit) {
        // App scope deliberately outlives this composition: leaving the page
        // must not cancel deletes that are waiting behind the mutex.
        appScope.launch {
            favoriteDeleteMutex.withLock {
                val (ok, error) = requestDeleteFavorite(topicId)
                // 调试提示：成功/失败都 Toast，失败时带上服务端错误信息。
                if (ok) {
                    ToastModel.showAuto(
                        ToastModel.Message.Success(
                            L.str(context, "Unfavorited"),
                        ),
                    )
                } else {
                    ToastModel.showAuto(
                        ToastModel.Message.Error(
                            L.str(context, "Unfavorite failed") +
                                (error?.let { ": $it" } ?: ""),
                        ),
                    )
                }
                if (ok) {
                    // The entry-scoped data source survives while this route is
                    // covered. Remove the confirmed item there as well as from
                    // the optimistic UI, otherwise recomposition brings it back.
                    dataSource.removeItem(topicId)
                }
                onSettled(ok)
            }
        }
    }
    LaunchedEffect(listState, visibleItems.size) {
        snapshotFlow {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            last >= visibleItems.size - 3
        }.collect { nearEnd ->
            if (nearEnd && visibleItems.isNotEmpty()) {
                dataSource.loadMoreIfNeeded(visibleItems.size - 1)
            }
        }
    }

    // While this tab root is current, its list is the dock's glass
    // sample source (see DockBackdrop.kt); the recorded texture doubles
    // as this screen's menu backdrop via the entry-point provider.
    val navStack by navigator.stack.collectAsState()
    val dockSource = com.bugenzhao.mnga.ui.root.rememberDockBackdropSourceModifier(
        navStack.lastOrNull() is Route.Favorites,
    )
    PullToRefresh(
        isRefreshing = state.isRefreshing,
        onRefresh = { dataSource.refreshAsync(sleepMillis = 500) },
        modifier = Modifier.fillMaxSize().then(dockSource),
    ) {
        when {
            dataSource.isInitialLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            visibleItems.isEmpty() && state.latestError != null ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    ErrorPlaceholder(state.latestError!!) { dataSource.refresh() }
                }
            visibleItems.isEmpty() ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    ListPlaceholder(L.str(context, "No Favorites"))
                }
            else -> LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                // Bottom clears the floating tab dock (tab-root screen).
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                    bottom = com.bugenzhao.mnga.ui.root.tabDockContentBottomPadding(),
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(visibleItems, key = { _, topic -> topic.id }) { _, topic ->
                    // Same as history: swipe left to delete, optimistic hide,
                    // no refresh (no flash). Un-hide if the RPC fails.
                    val dismissState = rememberSwipeToDismissBoxState(
                        confirmValueChange = { value ->
                            if (value == SwipeToDismissBoxValue.EndToStart) {
                                if (deletingIds.add(topic.id)) {
                                    hiddenIds.add(topic.id)
                                    deleteFavorite(topic.id) {
                                        deletingIds.remove(topic.id)
                                        hiddenIds.remove(topic.id)
                                    }
                                }
                                true
                            } else {
                                false
                            }
                        },
                    )
                    SwipeToDismissBox(
                        state = dismissState,
                        modifier = Modifier.animateItem(),
                        backgroundContent = {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(MiuixTheme.colorScheme.errorContainer)
                                    .padding(horizontal = 20.dp),
                                contentAlignment = Alignment.CenterEnd,
                            ) {
                                Icon(
                                    Icons.Outlined.Delete,
                                    contentDescription = L.str(context, "Delete"),
                                    tint = MiuixTheme.colorScheme.onErrorContainer,
                                )
                            }
                        },
                        enableDismissFromStartToEnd = false,
                        enableDismissFromEndToStart = true,
                    ) {
                        TopicRow(
                            topic = topic,
                            dimmedSubject = false,
                            showIndicators = false,
                            sharedContainerKey = "topic-details/${topic.id}",
                            onClick = {
                                navigator.push(
                                    Route.TopicDetails(
                                        topicId = topic.id,
                                        fav = topic.fav.takeIf { it.isNotEmpty() },
                                    )
                                )
                            },
                        )
                    }
                }
                item(key = "footer") {
                    AdaptiveFooter(loading = state.isLoading, noMore = !dataSource.hasMore)
                }
            }
        }
    }
}
