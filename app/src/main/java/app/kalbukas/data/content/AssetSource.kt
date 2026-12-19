package app.kalbukas.data.content

import android.content.res.AssetManager
import javax.inject.Inject

/** Read-only access to bundled files; faked in tests to simulate new content versions. */
fun interface AssetSource {
    fun readText(path: String): String
}

class AndroidAssetSource
    @Inject
    constructor(private val assets: AssetManager) : AssetSource {
        override fun readText(path: String): String =
            assets.open(path).bufferedReader(Charsets.UTF_8).use { it.readText() }
    }
