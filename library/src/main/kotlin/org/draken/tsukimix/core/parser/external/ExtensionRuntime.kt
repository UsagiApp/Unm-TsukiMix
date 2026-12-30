@file:Suppress("unused")

package org.draken.tsukimix.core.parser.external

import androidx.preference.PreferenceScreen
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import org.draken.tsukimix.core.parser.external.model.Anime

fun interface TachiyomiDisabledSourceProvider {
	suspend fun getDisabledSourceNames(): Set<String>
}

fun interface TachiyomiSourcesPublisher {
	fun publish(sources: List<Anime>)
}

class ExtRuntime(
	private val installedManager: ExtensionManager,
	private val directManager: NativeExtManager,
	private val disabledSourceProvider: TachiyomiDisabledSourceProvider = TachiyomiDisabledSourceProvider { emptySet() },
	private val sourcesPublisher: TachiyomiSourcesPublisher? = null,
) {
	private val disabledSourceNames = MutableStateFlow<Set<String>>(emptySet())

	val sources: Flow<List<Anime>> =
		combine(installedManager.sources, directManager.sources, disabledSourceNames) { inst, dir, dis ->
			(dir + inst).distinctBy { it.sourceId }.filterNot { it.name in dis }
		}.distinctUntilChanged()

	suspend fun refreshSourceState() {
		disabledSourceNames.value = disabledSourceProvider.getDisabledSourceNames()
	}

	suspend fun ensureReady(forceRefresh: Boolean = false) {
		installedManager.ensureReady(forceRefresh)
		directManager.ensureReady(forceRefresh)
		refreshSourceState()
		sourcesPublisher?.publish(getInstalledSources())
	}

	fun getInstalledSources(): List<Anime> =
		(directManager.getActiveSources() + installedManager.getActiveSources())
			.distinctBy { it.pkgName to it.displayName }

	fun getAllSources(): List<Anime> =
		(directManager.sources.value + installedManager.sources.value)
			.distinctBy { it.sourceId }

	fun getActiveSources(): List<Anime> =
		(directManager.getActiveSources() + installedManager.getActiveSources())
			.distinctBy { it.sourceId }
			.filterNot { it.name in disabledSourceNames.value }

	fun getSourceByName(name: String): Anime? =
		directManager.getSourceByName(name) ?: installedManager.getSourceByName(name)

	fun getSourceById(id: Long): Anime? = directManager.getSourceById(id) ?: installedManager.getSourceById(id)

	fun resolve(s: Anime): Anime = if (directManager.owns(s)) directManager.resolve(s) else installedManager.resolve(s)

	fun refresh(s: Anime): Anime = if (directManager.owns(s)) directManager.refresh(s) else installedManager.refresh(s)

	fun getLanguage(s: Anime): List<Anime> =
		if (directManager.owns(s)) directManager.getLanguage(s) else installedManager.getLanguage(s)

	fun getSiblingSources(s: Anime): List<Anime> = getLanguage(s)

	fun getActiveLanguage(s: Anime): String? =
		if (directManager.owns(s)) directManager.getActiveLanguage(s) else installedManager.getActiveLanguage(s)

	fun setActiveLanguage(
		s: Anime,
		lang: String,
	) {
		if (directManager.owns(s)) directManager.setActiveLanguage(s, lang) else installedManager.setActiveLanguage(s, lang)
	}

	fun addLangToPref(
		screen: PreferenceScreen,
		source: Anime,
		title: CharSequence,
		onChanged: () -> Unit,
	) {
		ExtensionSourceSettings.addUaToPref(screen, source)
		addLanguagePreference(
			screen = screen,
			sources = getLanguage(source),
			activeLanguage = getActiveLanguage(source),
			title = title,
		) { lang ->
			setActiveLanguage(source, lang)
			onChanged()
		}
	}
}
