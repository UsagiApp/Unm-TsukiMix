@file:Suppress("unused")

package org.draken.tsukimix.core.parser.tachiyomi.model

import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.animesource.model.SEpisode
import eu.kanade.tachiyomi.animesource.model.Video
import org.draken.tsukimix.core.parser.external.model.Anime
import tsuki.model.Episode
import tsuki.model.Media
import tsuki.model.MediaPage
import org.draken.tsukimix.core.parser.external.model.toMedia as extToMedia
import org.draken.tsukimix.core.parser.external.model.toMediaPage as extToMediaPage
import org.draken.tsukimix.core.parser.external.model.toSAnime as extToSAnime
import org.draken.tsukimix.core.parser.external.model.toSEpisode as extToSEpisode
import org.draken.tsukimix.core.parser.external.model.toEpisode as extToEpisode
import tsuki.model.Media as TsukiMedia

typealias TachiyomiAnimeSource = Anime

fun SAnime.toMedia(
	source: Anime,
	fallbackUrl: String? = null,
	fallbackTitle: String? = null,
): TsukiMedia = extToMedia(source, fallbackUrl, fallbackTitle)

fun TsukiMedia.toSAnime(): SAnime = extToSAnime()

fun SEpisode.toEpisode(
	source: Anime,
	animeTitle: String,
	fallbackIndex: Int = 0,
): Episode = extToEpisode(source, animeTitle, fallbackIndex)

fun Episode.toSEpisode(): SEpisode = extToSEpisode()

fun Video.toMediaPage(
	source: Anime,
	resolvedUrl: String,
	index: Int = 0,
): MediaPage = extToMediaPage(source, resolvedUrl, index)
