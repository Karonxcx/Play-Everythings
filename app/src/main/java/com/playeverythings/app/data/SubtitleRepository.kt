package com.playeverythings.app.data

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale

class SubtitleRepository(private val context: Context) {

    private val prefs = context.getSharedPreferences("subtitle_options", Context.MODE_PRIVATE)

    fun getApiKey(): String = prefs.getString("api_key", "") ?: ""

    fun saveApiKey(value: String) {
        prefs.edit().putString("api_key", value.trim()).apply()
    }

    fun getSavedSubtitle(uri: Uri): File? {
        val name = prefs.getString("subtitle_$uri", null) ?: return null
        val file = File(File(context.cacheDir, "subtitles"), name)
        return file.takeIf { it.isFile && it.exists() }
    }

    fun saveSubtitleForMedia(uri: Uri, file: File) {
        prefs.edit().putString("subtitle_$uri", file.name).apply()
    }

    suspend fun importLocalSubtitle(uri: Uri): File = withContext(Dispatchers.IO) {
        val displayName = runCatching {
            context.contentResolver.query(uri, arrayOf("_display_name"), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull() ?: uri.lastPathSegment.orEmpty()

        val rawExt = displayName.substringAfterLast('.', "srt").lowercase(Locale.ROOT)
        val ext = rawExt.takeIf { it in SUPPORTED_EXTENSIONS } ?: "srt"
        val target = File.createTempFile("local-", ".$ext", ensureCacheDir())
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("Fichier inaccessible.")
        input.use { stream ->
            FileOutputStream(target).use { output ->
                copyWithLimit(stream, output)
            }
        }
        target
    }

    suspend fun searchOnline(
        query: String,
        language: String,
        apiKey: String,
        videoUri: Uri
    ): List<SubtitleResult> = withContext(Dispatchers.IO) {
        val movieHash = computeMovieHash(videoUri)
        val encodedLang = Uri.encode(language.lowercase(Locale.ROOT))
        val hashParam = movieHash?.let { "&moviehash=$it" }.orEmpty()
        val encodedQuery = URLEncoder.encode(query.trim().lowercase(Locale.ROOT), "UTF-8")

        val json = requestOpenSubtitles(
            path = "/subtitles?languages=$encodedLang$hashParam&query=$encodedQuery",
            apiKey = apiKey,
            body = null
        )
        val data = json.optJSONArray("data") ?: return@withContext emptyList()
        buildList {
            for (i in 0 until data.length()) {
                val item = data.optJSONObject(i) ?: continue
                val attributes = item.optJSONObject("attributes") ?: continue
                val files = attributes.optJSONArray("files") ?: continue
                for (j in 0 until files.length()) {
                    val fileObj = files.optJSONObject(j) ?: continue
                    val fileId = fileObj.optLong("file_id")
                    if (fileId > 0L) {
                        val release = attributes.optString("release")
                            .ifBlank { fileObj.optString("file_name") }
                        add(
                            SubtitleResult(
                                fileId = fileId,
                                release = release,
                                language = attributes.optString("language"),
                                downloads = attributes.optInt("download_count"),
                                exactMatch = attributes.optBoolean("moviehash_match")
                            )
                        )
                    }
                }
            }
        }
    }

    suspend fun downloadOnline(result: SubtitleResult, apiKey: String): File = withContext(Dispatchers.IO) {
        val payload = JSONObject()
            .put("file_id", result.fileId)
            .put("sub_format", "srt")
        val link = requestOpenSubtitles("/download", apiKey, payload).optString("link")
        if (!link.startsWith("https://")) {
            throw IllegalArgumentException("Lien de téléchargement indisponible.")
        }

        val connection = (URL(link).openConnection() as HttpURLConnection)
        try {
            connection.connectTimeout = 15_000
            connection.readTimeout = 20_000
            val code = connection.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("Téléchargement impossible.")
            }
            val file = File(ensureCacheDir(), "online-${result.fileId}.srt")
            connection.inputStream.use { input ->
                FileOutputStream(file).use { output ->
                    copyWithLimit(input, output)
                }
            }
            file
        } finally {
            connection.disconnect()
        }
    }

    private fun computeMovieHash(uri: Uri): String? = runCatching {
        if (uri.scheme !in setOf("content", "file")) return@runCatching null
        context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
            val length = afd.length
            if (length < HASH_CHUNK_SIZE * 2L) return@use null
            ParcelFileDescriptor.AutoCloseInputStream(ParcelFileDescriptor.dup(afd.fileDescriptor)).use { stream ->
                val channel = stream.channel
                val buffer = ByteBuffer.allocate(HASH_CHUNK_SIZE).order(ByteOrder.LITTLE_ENDIAN)
                val offsets = longArrayOf(
                    afd.startOffset,
                    afd.startOffset + length - HASH_CHUNK_SIZE
                )
                var hash = length
                for (offset in offsets) {
                    channel.position(offset)
                    buffer.clear()
                    while (buffer.hasRemaining()) {
                        if (channel.read(buffer) < 0) {
                            throw IllegalStateException("Lecture incomplète")
                        }
                    }
                    buffer.flip()
                    while (buffer.remaining() >= 8) {
                        hash += buffer.long
                    }
                }
                String.format(Locale.ROOT, "%016x", hash)
            }
        }
    }.getOrNull()

    private fun requestOpenSubtitles(path: String, apiKey: String, body: JSONObject?): JSONObject {
        if (apiKey.isBlank()) {
            throw IllegalArgumentException("Ajoutez une clé OpenSubtitles dans les réglages de recherche.")
        }
        val connection = (URL("https://api.opensubtitles.com/api/v1$path").openConnection() as HttpURLConnection)
        try {
            connection.connectTimeout = 15_000
            connection.readTimeout = 20_000
            connection.setRequestProperty("Api-Key", apiKey)
            connection.setRequestProperty("User-Agent", "PlayEverythings v2.3")
            connection.setRequestProperty("Accept", "application/json")
            if (body != null) {
                connection.requestMethod = "POST"
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.outputStream.use { out ->
                    out.write(body.toString().toByteArray(Charsets.UTF_8))
                }
            }
            val code = connection.responseCode
            if (code !in 200..299) {
                val message = when (code) {
                    401, 403 -> "Clé OpenSubtitles refusée ou accès indisponible."
                    406 -> "Quota de téléchargement atteint."
                    429 -> "Trop de demandes. Réessayez plus tard."
                    else -> "OpenSubtitles est indisponible (code $code)."
                }
                throw IllegalStateException(message)
            }
            val text = BufferedReader(InputStreamReader(connection.inputStream, Charsets.UTF_8)).use { it.readText() }
            return JSONObject(text)
        } finally {
            connection.disconnect()
        }
    }

    private fun ensureCacheDir(): File {
        val dir = File(context.cacheDir, "subtitles")
        dir.mkdirs()
        val files = dir.listFiles()?.sortedBy { it.lastModified() }.orEmpty()
        var totalSize = files.sumOf { it.length() }
        for (file in files) {
            if (totalSize <= MAX_CACHE_BYTES) break
            val size = file.length()
            if (file.delete()) {
                totalSize -= size
            }
        }
        return dir
    }

    private fun copyWithLimit(input: InputStream, output: FileOutputStream) {
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read < 0) return
            total += read
            if (total > MAX_SUBTITLE_FILE_BYTES) {
                throw IllegalArgumentException("Fichier de sous-titres trop volumineux.")
            }
            output.write(buffer, 0, read)
        }
    }

    companion object {
        private const val HASH_CHUNK_SIZE = 65_536
        private const val MAX_SUBTITLE_FILE_BYTES = 5 * 1024 * 1024
        private const val MAX_CACHE_BYTES = 32L * 1024L * 1024L
        private val SUPPORTED_EXTENSIONS = setOf("srt", "ass", "ssa", "vtt", "sub")
    }
}
