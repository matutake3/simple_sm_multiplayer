package jp.simplist.smmultiplayer.diagnostic

import android.content.Context
import android.net.Uri

/**
 * What can be said about a video URI without saying which video it is.
 *
 * Never the path, the document id or the file name: only which kind of
 * provider it came from, whether this app still holds a lasting read grant
 * for it, and whether it opens right now (and if not, the exception class:
 * SecurityException = the permission is gone, FileNotFoundException = the
 * file was deleted or moved).
 */
object UriDiag {

    /** Provider kind, from a fixed list. Unknown third-party providers are "other". */
    fun kind(uri: Uri?): String {
        if (uri == null) return "none"
        if (uri.scheme == "file") return "file"
        return when (uri.authority) {
            "com.android.providers.media.documents" -> "docs_media"
            "com.android.externalstorage.documents" -> "docs_storage"
            "com.android.providers.downloads.documents" -> "docs_downloads"
            "media" -> "mediastore"
            null -> "no_authority"
            else -> if (uri.authority!!.startsWith("com.google.android.apps.photos")) "photos" else "other"
        }
    }

    /** Whether a persisted (survives restart) read grant is held for [uri]. */
    fun persisted(context: Context, uri: Uri): Boolean = runCatching {
        context.contentResolver.persistedUriPermissions.any { it.uri == uri && it.isReadPermission }
    }.getOrDefault(false)

    /** "ok", or the exception class that opening it for reading threw. */
    fun openCheck(context: Context, uri: Uri): String = try {
        context.contentResolver.openFileDescriptor(uri, "r")?.use { "ok" } ?: "null_fd"
    } catch (t: Throwable) {
        t.javaClass.simpleName
    }

    /** Lasting grants held by the app (Android caps these at 512). */
    fun persistedCount(context: Context): Int = runCatching {
        context.contentResolver.persistedUriPermissions.size
    }.getOrDefault(-1)
}
