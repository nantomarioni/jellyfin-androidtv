package org.jellyfin.androidtv.pop.discover

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.pop.PopDestinations
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.base.button.Button
import org.jellyfin.androidtv.ui.navigation.NavigationRepository
import org.jellyfin.androidtv.ui.search.SearchViewModel
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

/**
 * Set by the button below while the search screen is shown (there is one at a time): takes the focus
 * meant for the results when the library found nothing, and says whether it did.
 */
private var takeResultsFocus: (() -> Boolean)? = null

/**
 * Second hook on upstream's search screen, on the results' modifier. Upstream sends the focus to the
 * results when a search is submitted and only lets it out upwards (its leanback workaround), which
 * from an empty list leads to the search field and its keyboard. Empty results hand the focus to the
 * button instead.
 */
fun popSearchResultsFocus(): Modifier = Modifier.focusProperties {
	onEnter = {
		if (takeResultsFocus?.invoke() == true) cancelFocusChange()
	}
}

/**
 * The fork's button on upstream's search screen: upstream searches the library, this opens Discover
 * on what Seerr finds for the same text, to request what the library lacks.
 *
 * Reaching it with the D-pad: Up from the first row of results lands here, Down goes back to them;
 * when the library found nothing it takes the focus itself (see [popSearchResultsFocus]).
 */
@Composable
fun PopSearchOutsideButton(query: String) {
	val text = query.trim()
	val navigationRepository = koinInject<NavigationRepository>()
	val focusRequester = remember { FocusRequester() }

	// The screen's own view model (same owner), for whether the library found anything
	val results by koinViewModel<SearchViewModel>().searchResultsFlow.collectAsState()
	val libraryEmpty by rememberUpdatedState(text.isNotEmpty() && results.all { it.items.isEmpty() })

	DisposableEffect(Unit) {
		val take = { libraryEmpty && runCatching { focusRequester.requestFocus() }.getOrDefault(false) }
		takeResultsFocus = take
		onDispose { if (takeResultsFocus === take) takeResultsFocus = null }
	}

	// Back from Discover returns to the button, not to the search field upstream focuses (and its keyboard)
	var opened by rememberSaveable { mutableStateOf(false) }
	LaunchedEffect(Unit) {
		if (!opened) return@LaunchedEffect
		opened = false
		repeat(2) { withFrameNanos { } }
		runCatching { focusRequester.requestFocus() }
	}

	Button(
		onClick = {
			opened = true
			navigationRepository.navigate(if (text.isEmpty()) PopDestinations.discover else PopDestinations.discoverSearch(text))
		},
		modifier = Modifier
			.padding(start = 48.dp, end = 48.dp, top = 10.dp)
			.focusRequester(focusRequester),
	) {
		Text(
			if (text.isEmpty()) stringResource(R.string.pop_discover_search_outside_any)
			else stringResource(R.string.pop_discover_search_outside, text)
		)
	}
}
