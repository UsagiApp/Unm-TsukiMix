package eu.kanade.tachiyomi.animesource.model

import fi.iki.elonen.NanoHTTPD

open class HttpServer : NanoHTTPD(0) {
	val url: String
		get() = "http://localhost:$listeningPort"

	fun isRunning(): Boolean = running

	@Volatile
	private var running = false

	override fun start() {
		try {
			super.start()
			running = true
		} catch (_: Exception) {
		}
	}

	override fun stop() {
		super.stop()
		running = false
	}

	companion object {
		const val PLACEHOLDER_URL = "http://localhost:1"
	}
}
