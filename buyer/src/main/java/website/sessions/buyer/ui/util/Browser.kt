package website.sessions.buyer.ui.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import website.sessions.core.util.openCustomTab

/** Launch a maps app for a coordinate (preferred) or free-text address query. */
fun openMaps(context: Context, latitude: Double?, longitude: Double?, query: String?) {
    val uri = when {
        latitude != null && longitude != null ->
            Uri.parse("geo:$latitude,$longitude?q=$latitude,$longitude${query?.let { "(${Uri.encode(it)})" } ?: ""}")
        query != null -> Uri.parse("geo:0,0?q=${Uri.encode(query)}")
        else -> return
    }
    val intent = Intent(Intent.ACTION_VIEW, uri)
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        query?.let { openCustomTab(context, "https://www.google.com/maps/search/?api=1&query=${Uri.encode(it)}") }
    }
}
