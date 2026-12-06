package com.bugenzhao.mnga.ui.screens.messages

import androidx.compose.ui.graphics.Color

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bugenzhao.mnga.ui.components.FrostedCircleButton
import com.bugenzhao.mnga.ui.components.TopBarProgressiveBlur
import com.bugenzhao.mnga.ui.components.rememberTopBarBlurState
import com.bugenzhao.mnga.ui.components.topBarBlurSource
import com.bugenzhao.mnga.model.PlusFeature
import com.bugenzhao.mnga.model.appScope
import com.bugenzhao.mnga.protos.datamodel.PostContent
import com.bugenzhao.mnga.protos.datamodel.ShortMessage
import com.bugenzhao.mnga.protos.datamodel.ShortMessagePost
import com.bugenzhao.mnga.protos.service.AsyncRequest
import com.bugenzhao.mnga.ui.components.AdaptiveFooter
import com.bugenzhao.mnga.ui.nav.Navigator
import com.bugenzhao.mnga.ui.nav.Route
import com.bugenzhao.mnga.ui.nav.RouteDestination
import com.xah.container.component.base.sharedContainer
import com.bugenzhao.mnga.ui.screens.user.RawPostContent
import com.bugenzhao.mnga.ui.screens.user.UserView
import com.bugenzhao.mnga.ui.screens.user.UserViewStyle
import com.bugenzhao.mnga.ui.screens.user.checkPlusFeature
import com.bugenzhao.mnga.util.DateFormatters
import com.bugenzhao.mnga.util.L
import java.util.Date

/**
 * One short message conversation, ported from `ShortMessageDetailsView`:
 * participants strip plus paged post rows.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShortMessageDetailsScreen(
    navigator: Navigator,
    id: String,
    onReply: (ShortMessage) -> Unit = {},
    contentRenderer: (@Composable (PostContent) -> Unit)? = null,
) {
    val context = LocalContext.current

    // Entry-scoped ViewModel: the loaded posts survive pop-backs (composition
    // is disposed, ViewModel is not) — no refetch on return.
    val detailsVM: ShortMessageDetailsViewModel = viewModel(
        factory = ShortMessageDetailsViewModel.factory(id),
    )
    val dataSource = detailsVM.dataSource

    LaunchedEffect(dataSource) {
        if (dataSource.notLoaded) dataSource.initialLoad()
    }

    fun replyTarget(): ShortMessage =
        ShortMessage.newBuilder().setId(id).build()

    val topBarBlurState = rememberTopBarBlurState()
    Scaffold(
        contentWindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
            .exclude(WindowInsets.navigationBars),
        topBar = {
            // §9.8: progressive blur under the bar (see TopBarBlur.kt).
            TopBarProgressiveBlur(topBarBlurState) {
            // Miuix 0.8.8 SmallTopAppBar has no subtitle slot; the "#id"
            // subtitle is folded into the list header below (same approach
            // as TopicListScreen).
            SmallTopAppBar(
                color = Color.Transparent, // v1.8.5: no solid top band
                title = L.str(context, "Short Message Details"),
                navigationIcon = {
                    FrostedCircleButton(onClick = { navigator.pop() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            if (checkPlusFeature(PlusFeature.SHORT_MESSAGE)) {
                                onReply(replyTarget())
                            }
                        },
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Reply, contentDescription = L.str(context, "Reply"))
                    }
                },
            )
            }
        },
    ) { padding ->
        val state by dataSource.state.collectAsState()
        val listState = rememberLazyListState()

        // Prefetch when approaching the end.
        LaunchedEffect(listState, state.items.size) {
            snapshotFlow {
                val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                last >= state.items.size - 3
            }.collect { nearEnd ->
                if (nearEnd && state.items.isNotEmpty()) {
                    dataSource.loadMoreIfNeeded(state.items.size - 1)
                }
            }
        }

        PullToRefresh(
            isRefreshing = state.isRefreshing,
            onRefresh = { dataSource.refreshAsync(sleepMillis = 500) },
            // §9.8: extends under the top bar; the Scaffold's top
            // inset moves into the list's own top content padding.
            modifier = Modifier
                .fillMaxSize()
                .topBarBlurSource(topBarBlurState)
                .padding(bottom = padding.calculateBottomPadding()),
        ) {
            when {
                dataSource.isInitialLoading || dataSource.notLoaded ->
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                else -> LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp + padding.calculateTopPadding(), bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item(key = "message-id") {
                        Text(
                            "#$id",
                            style = MaterialTheme.typography.labelMedium,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    val participants = dataSource.latestResponse?.usersList.orEmpty()
                    if (participants.isNotEmpty()) {
                        item(key = "participants-label") {
                            Text(
                                L.str(context, "Participants"),
                                style = MaterialTheme.typography.labelMedium,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                        item(key = "participants") {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MiuixTheme.colorScheme.surface,
                            ) {
                                LazyRow(
                                    Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                ) {
                                    itemsIndexed(participants, key = { _, u -> u.id }) { _, user ->
                                        UserView(
                                            user = user,
                                            style = UserViewStyle.VERTICAL,
                                            // Participants are unique per
                                            // user in this row, so the cell
                                            // can own the profile's
                                            // shared-container registration:
                                            // morph it into the profile page.
                                            modifier = Modifier.sharedContainer(
                                                key = RouteDestination.keyFor(
                                                    Route.UserProfile(user = user)
                                                ),
                                                shape = RoundedCornerShape(12.dp),
                                                containerColor = null,
                                            ),
                                            onShowUserProfile = { u ->
                                                navigator.push(
                                                    com.bugenzhao.mnga.ui.nav.Route.UserProfile(
                                                        user = u,
                                                    )
                                                )
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    itemsIndexed(state.items, key = { _, post -> post.id }) { _, post ->
                        ShortMessagePostRow(post = post, contentRenderer = contentRenderer)
                    }

                    item(key = "footer") {
                        AdaptiveFooter(loading = state.isLoading, noMore = !dataSource.hasMore)
                    }
                }
            }
        }
    }

}

/**
 * One message post row, ported from `ShortMessagePostRowView`: author header,
 * subject + rich content and a switchable date footer.
 */
@Composable
internal fun ShortMessagePostRow(
    post: ShortMessagePost,
    modifier: Modifier = Modifier,
    contentRenderer: (@Composable (PostContent) -> Unit)? = null,
) {
    val context = LocalContext.current
    var detailedDate by rememberSaveable(post.id) { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MiuixTheme.colorScheme.surface,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(Modifier.weight(1f)) {
                    UserView(
                        id = post.authorId,
                        style = UserViewStyle.NORMAL,
                    )
                }
            }
            if (post.subject.isNotEmpty()) {
                Text(
                    post.subject,
                    style = MaterialTheme.typography.labelLarge,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val renderer = contentRenderer
            if (renderer != null) renderer(post.content)
            else RawPostContent(
                post.content,
                style = MaterialTheme.typography.bodyMedium,
            )
            Row(
                Modifier.fillMaxWidth().clickable { detailedDate = !detailedDate },
                horizontalArrangement = Arrangement.End,
            ) {
                Text(
                    if (detailedDate) {
                        DateFormatters.detailed(context, Date(post.postDate * 1000))
                    } else {
                        DateFormatters.automatic(context, Date(post.postDate * 1000))
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}
