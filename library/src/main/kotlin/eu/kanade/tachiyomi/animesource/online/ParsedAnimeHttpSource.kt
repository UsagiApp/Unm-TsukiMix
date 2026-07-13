package eu.kanade.tachiyomi.animesource.online

import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.animesource.model.SEpisode
import eu.kanade.tachiyomi.animesource.model.AnimesPage
import eu.kanade.tachiyomi.network.JavaScriptEngine
import eu.kanade.tachiyomi.util.asJsoup
import okhttp3.Response
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

@Deprecated("Source developers should make their own implementation")
abstract class ParsedAnimeHttpSource : AnimeHttpSource() {

	// --- Popular ---
	protected abstract fun popularAnimeSelector(): String
	protected abstract fun popularAnimeFromElement(element: Element): SAnime
	protected abstract fun popularAnimeNextPageSelector(): String?

	override fun popularAnimeParse(response: Response): AnimesPage {
		val document = response.asJsoup()
		val animes = document.select(popularAnimeSelector()).map { popularAnimeFromElement(it) }
		val hasNextPage = popularAnimeNextPageSelector()?.let { selector ->
			document.select(selector).first() != null
		} ?: false
		return AnimesPage(animes, hasNextPage)
	}

	// --- Search ---
	protected abstract fun searchAnimeSelector(): String
	protected abstract fun searchAnimeFromElement(element: Element): SAnime
	protected abstract fun searchAnimeNextPageSelector(): String?

	override fun searchAnimeParse(response: Response): AnimesPage {
		val document = response.asJsoup()
		val animes = document.select(searchAnimeSelector()).map { searchAnimeFromElement(it) }
		val hasNextPage = searchAnimeNextPageSelector()?.let { selector ->
			document.select(selector).first() != null
		} ?: false
		return AnimesPage(animes, hasNextPage)
	}

	// --- Latest ---
	protected abstract fun latestUpdatesSelector(): String
	protected abstract fun latestUpdatesFromElement(element: Element): SAnime
	protected abstract fun latestUpdatesNextPageSelector(): String?

	override fun latestUpdatesParse(response: Response): AnimesPage {
		val document = response.asJsoup()
		val animes = document.select(latestUpdatesSelector()).map { latestUpdatesFromElement(it) }
		val hasNextPage = latestUpdatesNextPageSelector()?.let { selector ->
			document.select(selector).first() != null
		} ?: false
		return AnimesPage(animes, hasNextPage)
	}

	// --- Details ---
	protected abstract fun animeDetailsParse(document: Document): SAnime

	override fun animeDetailsParse(response: Response): SAnime {
		val document = response.asJsoup()
		return animeDetailsParse(document)
	}

	// --- Episodes ---
	protected abstract fun episodeListSelector(): String
	protected abstract fun episodeFromElement(element: Element): SEpisode

	override fun episodeListParse(response: Response): List<SEpisode> {
		val document = response.asJsoup()
		return document.select(episodeListSelector()).map { episodeFromElement(it) }
	}

	// --- Seasons ---
	protected abstract fun seasonListSelector(): String
	protected abstract fun seasonFromElement(element: Element): SAnime

	override fun seasonListParse(response: Response): List<SAnime> {
		val document = response.asJsoup()
		return document.select(seasonListSelector()).map { seasonFromElement(it) }
	}
}
