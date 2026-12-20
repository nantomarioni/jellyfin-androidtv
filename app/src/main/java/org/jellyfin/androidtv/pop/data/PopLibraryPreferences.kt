package org.jellyfin.androidtv.pop.data

import android.content.Context
import androidx.core.content.edit
import java.util.UUID

data class PopLibraryFilter(
	val requester: String = PopLibrary.REQUESTER_MINE,
	val sort: PopLibrarySort = PopLibrarySort.ADDED,
	val hideWatched: Boolean = false,
)

/**
 * The My library choices (requester, sort, hide watched), remembered on this device per user.
 */
class PopLibraryPreferences(context: Context) {
	private val preferences = context.getSharedPreferences("pop_library", Context.MODE_PRIVATE)

	fun get(userId: UUID) = PopLibraryFilter(
		requester = preferences.getString("$userId.requester", null) ?: PopLibrary.REQUESTER_MINE,
		sort = PopLibrarySort.fromKey(preferences.getString("$userId.sort", null)),
		hideWatched = preferences.getBoolean("$userId.hideWatched", false),
	)

	fun set(userId: UUID, filter: PopLibraryFilter) = preferences.edit {
		putString("$userId.requester", filter.requester)
		putString("$userId.sort", filter.sort.key)
		putBoolean("$userId.hideWatched", filter.hideWatched)
	}

	/**
	 * The shows the user removed from Continue watching, each with the Next Up episode it had then
	 * (null until Next Up is read). Jellyfin has no such notion, so the row leaves them out itself;
	 * a show comes back when its next episode is another one, or when one is started.
	 */
	fun getHiddenNextUp(userId: UUID): Map<UUID, UUID?> = preferences.getString("$userId.hiddenNextUp", null)
		.orEmpty()
		.split(',')
		.mapNotNull { entry ->
			val series = entry.substringBefore('=').toUuid() ?: return@mapNotNull null
			series to entry.substringAfter('=', "").toUuid()
		}
		.toMap()

	fun setHiddenNextUp(userId: UUID, hidden: Map<UUID, UUID?>) = preferences.edit {
		val entries = hidden.entries.toList().takeLast(HIDDEN_NEXT_UP_LIMIT)
		putString("$userId.hiddenNextUp", entries.joinToString(",") { (series, episode) -> "$series=${episode ?: ""}" })
	}

	private fun String.toUuid() = runCatching { UUID.fromString(this) }.getOrNull()

	private companion object {
		const val HIDDEN_NEXT_UP_LIMIT = 100
	}
}
