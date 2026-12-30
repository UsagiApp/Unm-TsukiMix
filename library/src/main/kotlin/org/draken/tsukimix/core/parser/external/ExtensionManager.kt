@file:Suppress("unused")

package org.draken.tsukimix.core.parser.external

import android.content.Context
import eu.kanade.tachiyomi.animesource.AnimeCatalogueSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.draken.tsukimix.core.parser.external.model.Anime
import org.draken.tsukimix.core.parser.external.model.AnimeResult
import tsuki.model.ContentType
import java.lang.ref.WeakReference
import java.util.concurrent.ConcurrentHashMap

class ExtensionManager(
	private val context: Context,
	private val loader: ExtensionLoader,
) {
	private val refreshMutex = Mutex()
	private val sourcesById = ConcurrentHashMap<Long, Anime>()
	private val sourcesByName = ConcurrentHashMap<String, Anime>()
	private val resolver = ExtensionLangResolver(context)

	private val _installedExtensions = MutableStateFlow<List<AnimeResult.Success>>(emptyList())
	private val _failedExtensions = MutableStateFlow<List<AnimeResult.Error>>(emptyList())
	private val _isLoading = MutableStateFlow(false)
	private val _isReady = MutableStateFlow(false)
	private val _sources = MutableStateFlow<List<Anime>>(emptyList())

	val installedExtensions: StateFlow<List<AnimeResult.Success>> = _installedExtensions
	val failedExtensions: StateFlow<List<AnimeResult.Error>> = _failedExtensions
	val isLoading: StateFlow<Boolean> = _isLoading
	val isReady: StateFlow<Boolean> = _isReady
	val sources: StateFlow<List<Anime>> = _sources

	init {
		activeInstance = WeakReference(this)
	}

	fun initialize() {
		activeInstance = WeakReference(this)
	}

	suspend fun loadExtensions() {
		refreshMutex.withLock {
			_isLoading.value = true
			try {
				val results = loader.loadExtensions(context)
				val successes = results.filterIsInstance<AnimeResult.Success>()
				_installedExtensions.value = successes
				_failedExtensions.value = results.filterIsInstance<AnimeResult.Error>()
				publish(successes)
				_isReady.value = true
			} finally {
				_isLoading.value = false
			}
		}
	}

	suspend fun ensureReady(forceRefresh: Boolean = false) {
		initialize()
		if (forceRefresh || (!_isReady.value && !_isLoading.value)) {
			loadExtensions()
		}
		if (_isLoading.value) {
			_isLoading.first { !it }
		}
	}

	fun getSourceById(sourceId: Long): Anime? = sourcesById[sourceId]

	fun getSourceByName(name: String): Anime? =
		sourcesByName[name]
			?: name
				.removePrefix("EXTERNAL_")
				.substringBefore(':')
				.toLongOrNull()
				?.let(sourcesById::get)

	fun getSources(): List<Anime> = sourcesById.values.toList()

	fun getActiveSources(): List<Anime> = resolver.selectActive(_sources.value)

	fun getLanguage(source: Anime): List<Anime> = resolver.getVariants(source, _sources.value)

	fun getActiveLanguage(source: Anime): String? = resolver.getActiveLanguage(source, _sources.value)

	fun setActiveLanguage(
		source: Anime,
		language: String,
	) {
		resolver.setActiveLanguage(source, language)
	}

	fun resolve(source: Anime): Anime = resolver.resolve(source, _sources.value)

	fun refresh(source: Anime): Anime {
		val result =
			runCatching {
				loader.loadExtensionSync(context, source.pkgName)
			}.getOrNull()
		if (result is AnimeResult.Success) {
			result.catalogueSources.firstOrNull { it.id == source.sourceId }?.let { new ->
				val updated = source.copy(catalogueSource = new)
				sourcesById[updated.sourceId] = updated
				sourcesByName[updated.name] = updated
				return updated
			}
		}
		return source
	}

	fun getSourcesByLanguage(): Map<String, List<AnimeCatalogueSource>> =
		_installedExtensions.value
			.flatMap { it.catalogueSources }
			.groupBy { it.lang }

	private fun publish(successes: List<AnimeResult.Success>) {
		val wrapped =
			successes.flatMap { success ->
				val counts = success.catalogueSources.groupingBy { it.name }.eachCount()
				success.catalogueSources.map { source ->
					Anime(
						catalogueSource = source,
						pkgName = success.pkgName,
						contentType = if (success.isNsfw) ContentType.HENTAI else ContentType.ANIME,
						hasLanguageSuffix = (counts[source.name] ?: 0) > 1,
						extName = success.appName,
						isPreInstalled = true,
					)
				}
			}
		val ids = HashSet<Long>(wrapped.size)
		val names = HashSet<String>(wrapped.size)
		wrapped.forEach {
			sourcesById[it.sourceId] = it
			sourcesByName[it.name] = it
			ids.add(it.sourceId)
			names.add(it.name)
		}
		sourcesById.keys.retainAll(ids)
		sourcesByName.keys.retainAll(names)
		_sources.value = wrapped
	}

	companion object {
		@Volatile
		private var activeInstance = WeakReference<ExtensionManager>(null)

		fun getByName(name: String): Anime? = activeInstance.get()?.getSourceByName(name)
	}
}
