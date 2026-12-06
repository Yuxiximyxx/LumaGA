package com.bugenzhao.mnga.ui.components

import android.view.View
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.bugenzhao.mnga.logicCallAsync
import com.bugenzhao.mnga.protos.service.AsyncRequest
import com.bugenzhao.mnga.protos.service.TopicFavorRequest
import com.bugenzhao.mnga.protos.service.TopicFavorResponse
import com.bugenzhao.mnga.util.Haptics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Topic favoring: the `topicFavor` call behind the favorite toggles
 * (the topic screen's star button and menus) and the swipe-to-favorite
 * row wrapper.
 *
 * History: `SwipeToFavorBox`'s swipe background used to be a star icon.
 * The flat rows of v1.8.0 lost the opaque card that used to hide that
 * background star, so it leaked onto every row (v1.8.2 gated it on the
 * swipe progress); the user then asked for the star gone outright, and
 * v1.8.3 removed the wrapper and the gesture with it. The v1.8.11
 * upstream merge brought the gesture back as an approved, toggleable
 * feature — but it also restored upstream's unconditional star
 * background, and the leak with it. v1.8.12 deletes the star again,
 * for good: the gesture stays, its swipe background is empty by
 * design. Do not put any background art back into [SwipeToFavorBox].
 */

/**
 * Toggles the topic's server-side favorite state through `topicFavor` and
 * reports the settled state through [onResult]; the caller keeps it as a local
 * override so its rows update without a refetch.
 */
fun toggleTopicFavor(
    scope: CoroutineScope,
    view: View,
    topicId: String,
    currentFavored: Boolean,
    onResult: (Boolean) -> Unit,
    onFailure: () -> Unit = {},
) {
    val operation = if (currentFavored) {
        TopicFavorRequest.Operation.DELETE
    } else {
        TopicFavorRequest.Operation.ADD
    }
    scope.launch {
        val result = logicCallAsync(
            AsyncRequest.newBuilder()
                .setTopicFavor(
                    TopicFavorRequest.newBuilder()
                        .setTopicId(topicId)
                        .setOperation(operation)
                        .build()
                )
                .build(),
            TopicFavorResponse.parser(),
        )
        result.onSuccess { response ->
            onResult(response.isFavored)
            Haptics.play(view, Haptics.NotificationType.SUCCESS)
        }.onFailure {
            onFailure()
        }
    }
}

/**
 * The swipe-to-favorite row wrapper: when [enabled], a swipe from the start
 * edge triggers [onFavor] and the row snaps back — favoriting keeps the row.
 * When disabled, renders [content] directly without a swipe gesture detector
 * so normal scrolling/gestures cannot accidentally favorite topics.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwipeToFavorBox(
    onFavor: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    if (!enabled) {
        Row(modifier = modifier, content = content)
        return
    }
    val boxState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.StartToEnd) {
                onFavor()
            }
            false // Never actually dismiss: favoriting keeps the row.
        }
    )

    SwipeToDismissBox(
        state = boxState,
        modifier = modifier,
        // No background art: upstream's star background leaked onto every
        // row (the rows paint no opaque layer over this box). The star is
        // deleted per the standing v1.8.3 decision — see the file header.
        backgroundContent = {},
        enableDismissFromStartToEnd = true,
        enableDismissFromEndToStart = false,
        content = content,
    )
}
