package eu.kanade.tachiyomi.animesource.model

import java.io.Closeable
import java.nio.ByteBuffer

interface MPVStreamable : Closeable {
	fun cancel()

	fun read(buffer: ByteBuffer): Int

	fun seek(position: Long): Long

	fun size(): Long
}
