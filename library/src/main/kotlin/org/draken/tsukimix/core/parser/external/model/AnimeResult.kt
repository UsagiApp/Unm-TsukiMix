@file:Suppress("unused")

package org.draken.tsukimix.core.parser.external.model

import eu.kanade.tachiyomi.animesource.AnimeCatalogueSource
import eu.kanade.tachiyomi.animesource.AnimeSource

sealed class AnimeResult {
	data class Success(
		val pkgName: String,
		val appName: String,
		val versionCode: Long,
		val versionName: String,
		val libVersion: Double,
		val lang: String,
		val isNsfw: Boolean,
		val sources: List<AnimeSource>,
	) : AnimeResult() {
		val catalogueSources: List<AnimeCatalogueSource>
			get() = sources.filterIsInstance<AnimeCatalogueSource>()
	}

	data class Error(
		val pkgName: String,
		val message: String,
		val exception: Throwable? = null,
	) : AnimeResult()

	data class Untrusted(
		val pkgName: String,
		val appName: String,
		val versionCode: Long,
		val versionName: String,
	) : AnimeResult()
}

data class TachiyomiExtensionInfo(
	val pkgName: String,
	val appName: String,
	val versionCode: Long,
	val versionName: String,
	val libVersion: Double,
	val lang: String,
	val isNsfw: Boolean,
	val sourceClassName: String,
	val apkPath: String,
)
