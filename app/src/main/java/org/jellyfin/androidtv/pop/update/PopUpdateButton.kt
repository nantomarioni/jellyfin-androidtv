package org.jellyfin.androidtv.pop.update

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.ui.base.Icon
import org.jellyfin.androidtv.ui.base.JellyfinTheme
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.base.button.ButtonDefaults
import org.jellyfin.androidtv.ui.base.button.ProgressButton
import org.koin.compose.koinInject
import kotlin.time.Duration.Companion.minutes

private const val PERCENT = 100

// How often the toolbar asks the repository to look; the repository decides whether a look is due
private val AskEvery = 10.minutes

// As tall as the toolbar's text pills
private val CollapsedPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
private val CollapsedIconSize = 20.dp
private val ExpandedIconSize = 16.dp

/** Whether the toolbar has an update pill to show. */
@Composable
fun rememberPopUpdateVisible(): Boolean {
	val repository = koinInject<PopUpdateRepository>()
	val state by repository.state.collectAsState()
	return state !is PopUpdateState.Idle
}

/** The pill's text for [state]; empty while there is nothing to show. */
@Composable
internal fun popUpdateText(state: PopUpdateState): String = when (state) {
	is PopUpdateState.Available -> stringResource(R.string.pop_update_available, state.release.label)
	is PopUpdateState.Downloading -> stringResource(R.string.pop_update_downloading, (state.progress * PERCENT).toInt())
	is PopUpdateState.ReadyToInstall -> stringResource(R.string.pop_update_installing)
	is PopUpdateState.Failed -> stringResource(R.string.pop_update_failed)
	PopUpdateState.Idle -> ""
}

/**
 * Toolbar pill offering a newer fork release: nothing while there is none, then "Update to pop.N",
 * the download progress and the hand-over to the system installer. While the toolbar is on screen
 * it keeps asking the repository to look for a release (see [PopUpdateRepository.check]).
 *
 * The toolbar has no room for one more text pill, so only the icon shows until the pill is focused.
 * One and the same button for every state, so it keeps the focus while its text changes.
 */
@Composable
fun PopUpdateButton(
	modifier: Modifier = Modifier,
) {
	val repository = koinInject<PopUpdateRepository>()
	val state by repository.state.collectAsState()

	val lifecycleOwner = LocalLifecycleOwner.current
	LaunchedEffect(repository, lifecycleOwner) {
		lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
			while (true) {
				repository.check()
				delay(AskEvery)
			}
		}
	}

	val current = state
	if (current is PopUpdateState.Idle) return

	var focused by remember { mutableStateOf(false) }
	val text = popUpdateText(current)

	ProgressButton(
		progress = (current as? PopUpdateState.Downloading)?.progress ?: 0f,
		// Ignored by the repository while a download is running
		onClick = repository::downloadAndInstall,
		modifier = modifier.onFocusChanged { focused = it.hasFocus },
		colors = ButtonDefaults.colors(
			containerColor = JellyfinTheme.colorScheme.buttonActive,
			contentColor = JellyfinTheme.colorScheme.onButtonActive,
		),
		contentPadding = if (focused) ButtonDefaults.ContentPadding else CollapsedPadding,
	) {
		Icon(
			imageVector = ImageVector.vectorResource(R.drawable.ic_upload),
			contentDescription = text.takeUnless { focused },
			modifier = Modifier.size(if (focused) ExpandedIconSize else CollapsedIconSize),
		)
		if (focused) {
			Spacer(Modifier.width(8.dp))
			Text(text)
		}
	}
}
