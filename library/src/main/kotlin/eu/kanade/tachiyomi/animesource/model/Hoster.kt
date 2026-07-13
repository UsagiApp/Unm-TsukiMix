package eu.kanade.tachiyomi.animesource.model

class Hoster(
	val hosterUrl: String = "",
	val hosterName: String = "",
	val videoList: List<Video>? = null,
	val internalData: String = "",
	val lazy: Boolean = false,
) {
	companion object {
		const val NO_HOSTER_LIST = "no_hoster_list"

		fun List<Video>.toHosterList(): List<Hoster> {
			return if (isEmpty()) {
				listOf(Hoster(hosterName = NO_HOSTER_LIST, videoList = emptyList()))
			} else {
				map { video -> Hoster(hosterUrl = video.videoUrl, hosterName = video.videoTitle, videoList = listOf(video)) }
			}
		}
	}
}
