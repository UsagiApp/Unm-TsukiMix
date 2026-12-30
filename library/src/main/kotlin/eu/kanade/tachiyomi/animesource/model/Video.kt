package eu.kanade.tachiyomi.animesource.model

import okhttp3.Headers

data class Track(val url: String, val lang: String)

enum class ChapterType { Opening, Ending, Recap, MixedOp, Other }

data class TimeStamp(
	val start: Double,
	val end: Double,
	val name: String,
	val type: ChapterType,
)

data class Video(
	var videoUrl: String = "",
	val videoTitle: String = "",
	val resolution: Int? = null,
	val bitrate: Int? = null,
	val headers: Headers? = null,
	val preferred: Boolean = false,
	val subtitleTracks: List<Track> = emptyList(),
	val audioTracks: List<Track> = emptyList(),
	val timestamps: List<TimeStamp> = emptyList(),
	val mpvArgs: List<Pair<String, String>> = emptyList(),
	val ffmpegStreamArgs: List<Pair<String, String>> = emptyList(),
	val ffmpegVideoArgs: List<Pair<String, String>> = emptyList(),
	val internalData: String = "",
	val initialized: Boolean = false,
) {
	val quality: String
		get() = videoTitle

	@Deprecated("Use the new Video constructor", ReplaceWith("Video(videoTitle = quality, videoUrl = videoUrl, headers = headers, subtitleTracks = subtitleTracks, audioTracks = audioTracks)"))
	constructor(
		url: String,
		quality: String,
		videoUrl: String?,
		headers: Headers? = null,
		subtitleTracks: List<Track> = emptyList(),
		audioTracks: List<Track> = emptyList(),
	) : this(
		videoTitle = quality,
		videoUrl = videoUrl ?: "null",
		headers = headers,
		subtitleTracks = subtitleTracks,
		audioTracks = audioTracks,
	)
}
