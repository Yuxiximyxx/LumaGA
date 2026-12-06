package com.bugenzhao.mnga.ui.screens.messages

import androidx.compose.ui.graphics.Color

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.TheaterComedy
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.viewmodel.compose.viewModel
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
import com.bugenzhao.mnga.model.isAnonymous
import com.bugenzhao.mnga.protos.datamodel.ShortMessage
import com.bugenzhao.mnga.protos.datamodel.UserName
import com.bugenzhao.mnga.protos.service.AsyncRequest
import com.bugenzhao.mnga.ui.components.PagedList
import com.bugenzhao.mnga.ui.components.RepliesBadge
import com.bugenzhao.mnga.ui.nav.Navigator
import com.bugenzhao.mnga.ui.nav.Route
import com.bugenzhao.mnga.ui.nav.RouteDestination
import com.xah.container.component.base.sharedContainer
import com.bugenzhao.mnga.ui.screens.user.checkPlusFeature
import com.bugenzhao.mnga.ui.screens.user.displayString
import com.bugenzhao.mnga.util.DateFormatters
import com.bugenzhao.mnga.util.L
import java.util.Date

/**
 * Short message conversation list, ported from `ShortMessageListView`:
 * paged rows with participants, subject, reply count and last post date.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShortMessageListScreen(
    navigator: Navigator,
    onNewMessage: () -> Unit = {},
) {
    val context = LocalContext.current

    // Entry-scoped ViewModel: the loaded list survives pop-backs (composition
    // is disposed, ViewModel is not) — no refetch on return.
    val listVM: ShortMessageListViewModel = viewModel()
    val dataSource = listVM.dataSource

    LaunchedEffect(dataSource) {
        if (dataSource.notLoaded) dataSource.initialLoad()
    }

    val topBarBlurState = rememberTopBarBlurState()
    Scaffold(
        contentWindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
            .exclude(WindowInsets.navigationBars),
        topBar = {
            // §9.8: progressive blur under the bar (see TopBarBlur.kt).
            TopBarProgressiveBlur(topBarBlurState) {
                SmallTopAppBar(
                    color = Color.Transparent, // v1.8.5: no solid top band
                    title = L.str(context, "Short Messages"),
                    navigationIcon = {
                        FrostedCircleButton(onClick = { navigator.pop() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                if (checkPlusFeature(PlusFeature.SHORT_MESSAGE)) onNewMessage()
                            },
                        ) {
                            Icon(
                                Icons.Outlined.AddComment,
                                contentDescription = L.str(context, "New Short Message"),
                            )
                        }
                    },
                )
            }
        },
    ) { padding ->
        Box(
            // §9.8: extends under the top bar; the Scaffold's top
            // inset moves into the list's own top content padding.
            Modifier
                .fillMaxSize()
                .topBarBlurSource(topBarBlurState)
                .padding(bottom = padding.calculateBottomPadding()),
        ) {
            PagedList(
                dataSource = dataSource,
                key = { it.id },
                emptyPlaceholder = L.str(context, "No Short Messages"),
                // Subpage bottom clearance (layout spec §3): the last
                // conversation must scroll fully clear of the gesture
                // area — navigation-bar inset + 24dp.
                contentPadding = PaddingValues(
                    start = 16.dp, end = 16.dp, top = 8.dp + padding.calculateTopPadding(),
                    bottom = WindowInsets.navigationBars.asPaddingValues()
                        .calculateBottomPadding() + 24.dp,
                ),
            ) { _, message ->
                ShortMessageRow(
                    message = message,
                    // Morph the conversation row into its details page
                    // (SharedNav shared container; key = destination key).
                    modifier = Modifier.sharedContainer(
                        key = RouteDestination.keyFor(
                            Route.ShortMessageDetails(id = message.id)
                        ),
                        shape = RoundedCornerShape(12.dp),
                        containerColor = null,
                    ),
                ) {
                    navigator.push(Route.ShortMessageDetails(id = message.id))
                }
            }
        }
    }

}

/** One conversation row, ported from `ShortMessageRowView`. */
@Composable
internal fun ShortMessageRow(
    message: ShortMessage,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MiuixTheme.colorScheme.surface,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier.fillMaxWidth().clickable { onClick() }.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    Icons.AutoMirrored.Outlined.Chat,
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.primary,
                )
                Text(
                    message.subject.ifEmpty { L.str(context, "Short Message") },
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                RepliesBadge(replies = message.postNum)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ParticipantsLabel(
                    names = message.userNamesList,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    DateFormatters.automatic(
                        context,
                        Date(message.lastPostDate * 1000),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}

/** Participant names: none, one (person / masks icon), or many (group icon). */
@Composable
private fun ParticipantsLabel(
    names: List<UserName>,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    if (names.isEmpty()) {
        Icon(
            Icons.Outlined.MailOutline,
            contentDescription = null,
            tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            modifier = modifier,
        )
        return
    }
    Row(
        modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        when (names.size) {
            1 -> {
                val name = names.first()
                Icon(
                    if (name.isAnonymous()) Icons.Outlined.TheaterComedy
                    else Icons.Filled.Person,
                    contentDescription = null,
                    modifier = Modifier.padding(0.dp),
                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Text(
                    name.displayString,
                    style = MaterialTheme.typography.bodySmall,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            else -> {
                Icon(
                    Icons.Filled.Group,
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Text(
                    names.joinToString(", ") { it.displayString },
                    style = MaterialTheme.typography.bodySmall,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
