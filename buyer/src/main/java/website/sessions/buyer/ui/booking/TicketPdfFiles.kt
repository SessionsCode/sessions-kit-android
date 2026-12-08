package website.sessions.buyer.ui.booking

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File

/**
 * A booking's tickets PDF as a file on the phone. The link
 * (`Booking.ticketsPdf`) is served to the viewer's session, so the system
 * browser (with none) would get a 401: the app downloads the bytes with its
 * Bearer, writes them to `cache/tickets/`, and hands a content URI from the
 * buyer library's FileProvider to a PDF viewer — or, with none installed, the
 * share sheet. The iOS twin is `TicketPdfFile` in `CheckInSheets.swift`.
 */
internal object TicketPdfFiles {
    private const val PDF = "application/pdf"
    private const val FALLBACK = "tickets.pdf"

    /**
     * `cache/tickets/`, where the downloaded files live — in a folder of its
     * own for a graph with a [storagePrefix] (Sessions Kit's business), still
     * under the FileProvider's `tickets/` path.
     */
    fun directory(context: Context, storagePrefix: String = ""): File =
        File(context.cacheDir, "tickets").let { if (storagePrefix.isEmpty()) it else File(it, storagePrefix.trimEnd('.')) }

    /** The server's name for the file, or `tickets.pdf` when it names none, or names no PDF. */
    fun fileName(serverName: String?): String =
        serverName?.takeIf { it.endsWith(".pdf", ignoreCase = true) } ?: FALLBACK

    /** Opens [file] in a PDF viewer, else the share sheet; false when nothing takes it. */
    fun open(context: Context, file: File, chooserTitle: String): Boolean {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.ticketfiles", file)
        val view = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, PDF)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(view)
            true
        } catch (_: ActivityNotFoundException) {
            val send = Intent(Intent.ACTION_SEND)
                .setType(PDF)
                .putExtra(Intent.EXTRA_STREAM, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            try {
                context.startActivity(Intent.createChooser(send, chooserTitle).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                true
            } catch (_: ActivityNotFoundException) {
                false
            }
        }
    }
}
