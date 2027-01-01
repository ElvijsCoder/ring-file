package app.ringfile

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

// The only code in the app that goes online, and only when Look up is tapped.

data class Found(val title: String, val by: String, val pages: Int, val cover: Int)

private fun coverFile(dir: File, id: Int) = File(dir, "cover-$id.jpg")

private fun fetch(url: String): ByteArray {
    val c = URL(url).openConnection() as HttpURLConnection
    c.connectTimeout = 10_000
    c.readTimeout = 10_000
    c.setRequestProperty("User-Agent", "RingFile (personal app)")
    return try {
        c.inputStream.use { it.readBytes() }
    } finally {
        c.disconnect()
    }
}

/** Success with null means Open Library has no match; failure means it couldn't be reached. */
suspend fun lookUp(title: String, by: String, dir: File): Result<Found?> = withContext(Dispatchers.IO) {
    runCatching {
        fun enc(s: String) = URLEncoder.encode(s.trim(), "UTF-8")
        val author = if (by.isBlank()) "" else "&author=${enc(by)}"
        val json = String(fetch("https://openlibrary.org/search.json?title=${enc(title)}$author&limit=1&fields=title,author_name,number_of_pages_median,cover_i"))
        JSONObject(json).getJSONArray("docs").optJSONObject(0)?.let { doc ->
            var cover = doc.optInt("cover_i", 0)
            // a missing picture shouldn't lose the rest of the answer
            if (cover > 0) runCatching {
                coverFile(dir, cover).writeBytes(fetch("https://covers.openlibrary.org/b/id/$cover-M.jpg?default=false"))
            }.onFailure { cover = 0 }
            Found(
                doc.getString("title"),
                doc.optJSONArray("author_name")?.optString(0) ?: "",
                doc.optInt("number_of_pages_median", 0),
                cover,
            )
        }
    }
}

/** A cover already saved on the phone; draws nothing if there isn't one. */
@Composable
fun Cover(id: Int, modifier: Modifier) {
    val dir = LocalContext.current.filesDir
    val image = remember(id) { if (id > 0) BitmapFactory.decodeFile(coverFile(dir, id).path)?.asImageBitmap() else null }
    if (image != null) Image(image, contentDescription = null, modifier)
}
