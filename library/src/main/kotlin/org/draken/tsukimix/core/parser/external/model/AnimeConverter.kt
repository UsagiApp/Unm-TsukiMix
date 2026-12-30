@file:Suppress("unused")

package org.draken.tsukimix.core.parser.external.model

import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.animesource.model.SEpisode
import eu.kanade.tachiyomi.animesource.model.Track
import eu.kanade.tachiyomi.animesource.model.Video
import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import org.draken.tsukimix.core.parser.external.chapter.ResolveTitle
import tsuki.model.ContentRating
import tsuki.model.Episode
import tsuki.model.Media
import tsuki.model.MediaPage
import tsuki.model.MediaState
import tsuki.model.MediaTag
import tsuki.model.RATING_UNKNOWN
import tsuki.model.SubtitleTrack
import tsuki.util.nl2br
import java.util.Locale
import java.util.zip.CRC32
import org.draken.tsukimix.core.parser.external.model.Anime as ExternalAnime

private const val MEMO_TAG = "#memo="
private val MD_RULES =
	listOf(
		Regex("""\*\*(.+?)\*\*""") to "<b>$1</b>",
		Regex("""(?<![*\w])\*(?!\s)([^*\n]+?)\*(?![*\w])""") to "<i>$1</i>",
		Regex("""\[([^]]+)]\((\S+?)\)""") to "<a href=\"$2\">$1</a>",
		Regex("""^\s*[-*] """, RegexOption.MULTILINE) to "• ",
	)

fun resolveBranch(
	source: ExternalAnime,
	scanlator: String? = null,
): String? {
	val lang =
		if (source.locale.isBlank() || source.locale.equals("all", ignoreCase = true)) {
			null
		} else {
			val loc = Locale.forLanguageTag(source.locale)
			loc.getDisplayName(loc).takeIf { it.isNotBlank() && it != source.locale }
				?: loc.getDisplayName(Locale.getDefault()).takeIf { it.isNotBlank() && it != source.locale }
				?: loc.displayLanguage.takeIf { it.isNotBlank() }
				?: source.locale.uppercase(Locale.ROOT)
		}
	val group = scanlator?.trim()?.takeIf { it.isNotBlank() }
	return when {
		lang != null && group != null -> "$lang ($group)"
		group != null -> group
		else -> lang
	}
}

fun Media.toSAnime(): SAnime =
	SAnime.create().also {
		val (cleanUrl, _) = url.decodeMemo()
		it.url = cleanUrl
		it.title = title
		it.thumbnail_url = coverUrl
		it.background_url = largeCoverUrl
		it.author = authors.firstOrNull()
		it.artist = authors.drop(1).firstOrNull()
		it.description = description
		it.genre = tags.joinToString(", ") { tag -> tag.title }
		it.status = state.toSAnimeStatus()
		it.initialized = true
	}

fun Episode.toSEpisode(): SEpisode =
	SEpisode.create().also {
		val (cleanUrl, _) = url.decodeMemo()
		it.url = cleanUrl
		it.name = title.orEmpty()
		it.episode_number = number
		it.scanlator = scanlator
		it.date_upload = uploadDate
	}

fun Video.toMediaPage(
	source: ExternalAnime,
	resolvedUrl: String,
	index: Int = 0,
): MediaPage =
	MediaPage(
		id = stableId(source.name, "$index:$resolvedUrl"),
		url = resolvedUrl,
		preview = null,
		source = source,
		subtitles = subtitleTracks.orEmpty().mapNotNull { it.toSubtitleTrack() },
	)

/**
 * Convert an Aniyomi subtitle track into a Tsuki [SubtitleTrack].
 * Returns null when the track has no usable URL.
 */
fun Track.toSubtitleTrack(): SubtitleTrack? {
	val trackUrl = runCatching { url }.getOrNull()?.trim().orEmpty()
	if (trackUrl.isBlank()) return null
	val trackLang = runCatching { lang }.getOrNull()?.trim().orEmpty()
	return SubtitleTrack(
		url = trackUrl,
		lang = trackLang,
		label = trackLang.takeIf { it.isNotBlank() },
	)
}

fun SEpisode.toEpisode(
	source: ExternalAnime,
	animeTitle: String,
	fallbackIndex: Int = 0,
): Episode {
	val safeUrl =
		runCatching { url }.getOrNull()?.takeIf { it.isNotBlank() }
			?: "$animeTitle#$fallbackIndex"
	val safeName = runCatching { name }.getOrNull().orEmpty()
	val number =
		runCatching { episode_number }.getOrNull()?.takeIf { it >= 0f }
			?: ResolveTitle.parseChapterNumber(animeTitle, safeName).toFloat().takeIf { it >= 0f }
			?: 0f
	val group = runCatching { scanlator }.getOrNull()?.trim()?.takeIf { it.isNotBlank() }
	val rawUrl = safeUrl.substringBefore(MEMO_TAG)
	return Episode(
		id = stableId(source.name, rawUrl),
		title = safeName.takeIf { it.isNotBlank() },
		number = number,
		season = 0,
		url = safeUrl,
		fansub = group,
		uploadDate = runCatching { date_upload }.getOrDefault(0),
		duration = null,
		dub = null,
		source = source,
		volume = 0,
		scanlator = group,
		branch = resolveBranch(source, group),
	)
}

fun SAnime.toMedia(
	source: ExternalAnime,
	fallbackUrl: String? = null,
	fallbackTitle: String? = null,
): Media {
	val safeUrl = safeUrl(fallbackUrl)
	val safeTitle = safeTitle(fallbackTitle ?: safeUrl)
	val publicUrl =
		runCatching {
			(source.catalogueSource as? AnimeHttpSource)?.getAnimeUrl(this)
		}.getOrNull() ?: safeUrl
	val rawUrl = safeUrl.substringBefore(MEMO_TAG)
	val cover = runCatching { thumbnail_url }.getOrNull()
	return Media(
		id = stableId(source.name, rawUrl.ifBlank { safeTitle }),
		title = safeTitle,
		altTitles = extractAltTitles(),
		url = safeUrl,
		publicUrl = publicUrl,
		rating = RATING_UNKNOWN,
		contentRating = if (source.isNsfw) ContentRating.ADULT else null,
		coverUrl = cover,
		tags =
			safeGenres().mapTo(LinkedHashSet()) {
				MediaTag(title = it, key = it, source = source)
			},
		state = runCatching { status }.getOrDefault(SAnime.UNKNOWN).toMediaState(),
		authors =
			setOfNotNull(
				runCatching { author }.getOrNull(),
				runCatching { artist }.getOrNull(),
			).filterTo(LinkedHashSet()) { it.isNotBlank() },
		largeCoverUrl = cover,
		description = runCatching { description }.getOrNull()?.toHtml(),
		source = source,
	)
}

// Some private helper functions

private fun stableId(vararg parts: String): Long {
	val crc = CRC32()
	parts.forEach {
		crc.update(it.toByteArray())
		crc.update(0)
	}
	return crc.value
}

private fun Int.toMediaState(): MediaState? =
	when (this) {
		SAnime.ONGOING -> MediaState.ONGOING
		SAnime.COMPLETED -> MediaState.FINISHED
		SAnime.LICENSED -> MediaState.RESTRICTED
		SAnime.PUBLISHING_FINISHED -> MediaState.FINISHED
		SAnime.CANCELLED -> MediaState.ABANDONED
		SAnime.ON_HIATUS -> MediaState.PAUSED
		else -> null
	}

private fun MediaState?.toSAnimeStatus(): Int =
	when (this) {
		MediaState.ONGOING -> SAnime.ONGOING
		MediaState.FINISHED -> SAnime.COMPLETED
		MediaState.RESTRICTED -> SAnime.LICENSED
		MediaState.ABANDONED -> SAnime.CANCELLED
		MediaState.PAUSED -> SAnime.ON_HIATUS
		MediaState.UPCOMING -> SAnime.ONGOING
		else -> SAnime.UNKNOWN
	}

private fun SAnime.safeUrl(fallback: String?): String =
	runCatching { url }.getOrNull()?.takeIf { it.isNotBlank() } ?: fallback.orEmpty()

private fun SAnime.safeTitle(fallback: String): String =
	runCatching { title }.getOrNull()?.takeIf { it.isNotBlank() } ?: fallback

private fun SAnime.safeGenres(): List<String> =
	runCatching { genre }.getOrNull().orEmpty()
		.split(',')
		.mapNotNull { it.trim().takeIf(String::isNotBlank) }

private val ALT_TITLES_RE =
	Regex(
		"""^\*{0,2}(?:alternative\s*(?:names?|titles?)|nombres?\s*alternativos?)\s*:?\*{0,2}\s*""",
		setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE),
	)

private fun SAnime.extractAltTitles(): Set<String> {
	val desc = runCatching { description }.getOrNull() ?: return emptySet()
	val match = ALT_TITLES_RE.find(desc) ?: return emptySet()
	val after = desc.substring(match.range.last + 1)
	// markdown list items: "- Title" or "* Title"
	val listItems =
		after
			.lineSequence()
			.takeWhile {
				val trimmed = it.trimStart()
				trimmed.startsWith("- ") || trimmed.startsWith("* ")
			}.mapNotNullTo(LinkedHashSet()) { line ->
				line
					.trimStart()
					.removePrefix("- ")
					.removePrefix("* ")
					.trim()
					.takeIf { it.isNotEmpty() }
			}
	if (listItems.isNotEmpty()) return listItems
	// inline comma/semicolon separated
	val inline =
		after
			.lineSequence()
			.firstOrNull()
			?.trim()
			.orEmpty()
	return inline.split(',', ';').mapNotNullTo(LinkedHashSet()) { it.trim().takeIf(String::isNotEmpty) }
}

private fun String.decodeMemo(): Pair<String, JsonObject> {
	val idx = indexOf(MEMO_TAG)
	if (idx != -1) {
		val json =
			runCatching {
				Json.parseToJsonElement(substring(idx + MEMO_TAG.length)).jsonObject
			}.getOrNull()
		if (json != null) return substring(0, idx) to json
	}
	return this to JsonObject(emptyMap())
}

private fun String.toHtml() = MD_RULES.fold(trim()) { s, (re, to) -> s.replace(re, to) }.nl2br()
