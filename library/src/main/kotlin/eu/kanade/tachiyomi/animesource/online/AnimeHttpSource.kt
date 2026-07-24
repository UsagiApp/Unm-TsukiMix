package eu.kanade.tachiyomi.animesource.online

import eu.kanade.tachiyomi.animesource.AnimeCatalogueSource
import eu.kanade.tachiyomi.animesource.model.AnimeFilterList
import eu.kanade.tachiyomi.animesource.model.AnimesPage
import eu.kanade.tachiyomi.animesource.model.Hoster
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.animesource.model.SEpisode
import eu.kanade.tachiyomi.animesource.model.Video
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.network.await
import okhttp3.Headers
import okhttp3.Headers.Companion.headersOf
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.security.MessageDigest

abstract class AnimeHttpSource : AnimeCatalogueSource {

	protected abstract val network: NetworkHelper
	protected abstract val baseUrl: String

	open val versionId: Int = 1

	override val id: Long by lazy {
		val key = if (baseUrl.startsWith("https://")) baseUrl else "https://$baseUrl"
		val bytes = MessageDigest.getInstance("MD5").digest(key.toByteArray())
		(bytes[0].toLong() and 0xff shl 24) or
			(bytes[1].toLong() and 0xff shl 16) or
			(bytes[2].toLong() and 0xff shl 8) or
			(bytes[3].toLong() and 0xff)
	}

	open val headers: Headers by lazy {
        headersOf(
            ("User-Agent" to network.defaultUserAgentProvider()).toString(),
        )
	}

	open val client: OkHttpClient get() = network.client

	// --- Popular ---
	protected abstract fun popularAnimeRequest(page: Int): Request
	protected abstract fun popularAnimeParse(response: Response): AnimesPage

	override suspend fun getPopularAnime(page: Int): AnimesPage {
		val response = client.newCall(popularAnimeRequest(page)).await()
		return popularAnimeParse(response)
	}

	// --- Search ---
	protected abstract fun searchAnimeRequest(page: Int, query: String, filters: AnimeFilterList): Request
	protected abstract fun searchAnimeParse(response: Response): AnimesPage

	override suspend fun getSearchAnime(page: Int, query: String, filters: AnimeFilterList): AnimesPage {
		val response = client.newCall(searchAnimeRequest(page, query, filters)).await()
		return searchAnimeParse(response)
	}

	// --- Latest ---
	protected abstract fun latestUpdatesRequest(page: Int): Request
	protected abstract fun latestUpdatesParse(response: Response): AnimesPage

	override suspend fun getLatestUpdates(page: Int): AnimesPage {
		val response = client.newCall(latestUpdatesRequest(page)).await()
		return latestUpdatesParse(response)
	}

	// --- Details ---
	open fun animeDetailsRequest(anime: SAnime): Request {
		return Request.Builder().url(anime.url).headers(headers).get().build()
	}

	protected abstract fun animeDetailsParse(response: Response): SAnime

	override suspend fun getAnimeDetails(anime: SAnime): SAnime {
		val response = client.newCall(animeDetailsRequest(anime)).await()
		return animeDetailsParse(response)
	}

	// --- Episodes ---
	protected open fun episodeListRequest(anime: SAnime): Request {
		return Request.Builder().url(anime.url).headers(headers).get().build()
	}

	protected abstract fun episodeListParse(response: Response): List<SEpisode>

	override suspend fun getEpisodeList(anime: SAnime): List<SEpisode> {
		val response = client.newCall(episodeListRequest(anime)).await()
		return episodeListParse(response)
	}

	// --- Seasons ---
	protected open fun seasonListRequest(anime: SAnime): Request {
		return Request.Builder().url(anime.url).headers(headers).get().build()
	}

	protected abstract fun seasonListParse(response: Response): List<SAnime>

	override suspend fun getSeasonList(anime: SAnime): List<SAnime> {
		val response = client.newCall(seasonListRequest(anime)).await()
		return seasonListParse(response)
	}

	// --- Hosters ---
	protected open fun hosterListRequest(episode: SEpisode): Request {
		return Request.Builder().url(episode.url).headers(headers).get().build()
	}

	protected abstract fun hosterListParse(response: Response): List<Hoster>

	override suspend fun getHosterList(episode: SEpisode): List<Hoster> {
		val response = client.newCall(hosterListRequest(episode)).await()
		return hosterListParse(response)
	}

	// --- Videos ---
	protected open fun videoListRequest(hoster: Hoster): Request {
		return Request.Builder().url(hoster.hosterUrl).headers(headers).get().build()
	}

	protected open fun videoListParse(response: Response, hoster: Hoster): List<Video> {
		val body = response.body?.string() ?: return emptyList()
		val videos = parseVideosFromJson(body, hoster)
		return videos.sortVideos()
	}

	override suspend fun getVideoList(hoster: Hoster): List<Video> {
		val response = client.newCall(videoListRequest(hoster)).await()
		return videoListParse(response, hoster)
	}

	open suspend fun resolveVideo(video: Video): Video? = video

	// --- Sorting ---
	open fun List<Hoster>.sortHosters(): List<Hoster> = this
	protected open fun List<Video>.sortVideos(): List<Video> = this

	// --- URL utilities ---
	fun SEpisode.setUrlWithoutDomain(url: String) {
		this.url = getUrlWithoutDomain(url)
	}

	fun SAnime.setUrlWithoutDomain(url: String) {
		this.url = getUrlWithoutDomain(url)
	}

	private fun getUrlWithoutDomain(url: String): String {
		return if (url.startsWith("http")) {
			url.substringAfter("://").substringAfter("/")
		} else {
			url
		}
	}

	open fun getAnimeUrl(anime: SAnime): String = anime.url
	open fun getEpisodeUrl(episode: SEpisode): String = episode.url
	open fun prepareNewEpisode(episode: SEpisode, anime: SAnime) {}

	override fun getFilterList(): AnimeFilterList = AnimeFilterList(emptyList())

	// --- JSON parsing helper ---
	protected open fun parseVideosFromJson(json: String, hoster: Hoster): List<Video> {
		return emptyList()
	}

	// --- Deprecated ---
	@Deprecated("Use getVideoList instead")
	open suspend fun getVideoUrl(video: Video): String = video.videoUrl

	@Deprecated("Use videoListRequest instead")
	protected open fun videoUrlRequest(video: Video): Request {
		return Request.Builder().url(video.videoUrl).headers(headers).get().build()
	}

	@Deprecated("Use videoListParse instead")
	protected open fun videoUrlParse(response: Response): String = ""
}
