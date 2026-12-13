package org.jellyfin.androidtv.pop.update

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.ui.base.CircularProgressIndicator
import org.jellyfin.androidtv.ui.base.Icon
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.base.list.ListButton
import org.jellyfin.androidtv.ui.navigation.focus.focusKey
import org.jellyfin.design.Tokens
import org.koin.compose.koinInject

/** What the settings entry tells and shows, worked out from the update and check states. */
private enum class PopUpdateEntry {
	/** A build that does not update itself. */
	UNSUPPORTED,
	IDLE,
	CHECKING,
	LATEST,
	CHECK_FAILED,

	/** A release is offered, being installed, or its install failed: the toolbar pill's states. */
	RELEASE,
}

private fun popUpdateEntry(installed: String?, state: PopUpdateState, check: PopUpdateCheck) = when {
	installed == null -> PopUpdateEntry.UNSUPPORTED
	check == PopUpdateCheck.CHECKING -> PopUpdateEntry.CHECKING
	state !is PopUpdateState.Idle -> PopUpdateEntry.RELEASE
	check == PopUpdateCheck.UP_TO_DATE -> PopUpdateEntry.LATEST
	check == PopUpdateCheck.FAILED -> PopUpdateEntry.CHECK_FAILED
	else -> PopUpdateEntry.IDLE
}

@Composable
private fun PopUpdateEntryIcon(entry: PopUpdateEntry, state: PopUpdateState) = when {
	entry == PopUpdateEntry.CHECKING || state is PopUpdateState.Downloading || state is PopUpdateState.ReadyToInstall ->
		CircularProgressIndicator(modifier = Modifier.size(20.dp))

	entry == PopUpdateEntry.CHECK_FAILED || state is PopUpdateState.Failed -> Icon(
		painter = painterResource(R.drawable.ic_error),
		tint = Tokens.Color.colorRed300,
		contentDescription = null,
	)

	entry == PopUpdateEntry.LATEST -> Icon(
		painter = painterResource(R.drawable.ic_check),
		tint = Tokens.Color.colorLime300,
		contentDescription = null,
	)

	else -> Icon(painterResource(R.drawable.ic_upload), contentDescription = null)
}

/**
 * Settings entry (About) that looks for a fork release now, without waiting for the toolbar's next
 * look or restarting the app. The caption tells how it went; once a release is found, pressing the
 * entry installs it, like the toolbar pill does.
 */
@Composable
fun PopUpdateListButton(
	modifier: Modifier = Modifier,
) {
	val repository = koinInject<PopUpdateRepository>()
	val state by repository.state.collectAsState()
	val check by repository.checkState.collectAsState()
	val installed = repository.installedLabel
	val entry = popUpdateEntry(installed, state, check)

	val caption = when (entry) {
		PopUpdateEntry.UNSUPPORTED -> stringResource(R.string.pop_update_check_unsupported)
		PopUpdateEntry.IDLE -> stringResource(R.string.pop_update_check_installed, installed.orEmpty())
		PopUpdateEntry.CHECKING -> stringResource(R.string.pop_update_checking)
		PopUpdateEntry.LATEST -> stringResource(R.string.pop_update_check_latest, installed.orEmpty())
		PopUpdateEntry.CHECK_FAILED -> stringResource(R.string.pop_update_check_failed)
		PopUpdateEntry.RELEASE -> popUpdateText(state)
	}

	ListButton(
		leadingContent = { PopUpdateEntryIcon(entry, state) },
		headingContent = { Text(stringResource(R.string.pop_update_check)) },
		captionContent = { Text(caption) },
		onClick = {
			when (entry) {
				PopUpdateEntry.UNSUPPORTED, PopUpdateEntry.CHECKING -> Unit
				// Installs the release; ignored by the repository while that is under way
				PopUpdateEntry.RELEASE -> repository.downloadAndInstall()
				else -> repository.check(force = true)
			}
		},
		modifier = modifier.focusKey("pop_update"),
	)
}
