package website.sessions.buyer.ui.booking

import org.junit.Assert.assertEquals
import org.junit.Test

/** The tickets PDF lands under the server's name, or a PDF name of its own — as iOS's `TicketPdfFile`. */
class TicketPdfFilesTest {
    @Test
    fun keepsTheServersPdfName() {
        assertEquals("Gala tickets.pdf", TicketPdfFiles.fileName("Gala tickets.pdf"))
        assertEquals("GALA.PDF", TicketPdfFiles.fileName("GALA.PDF"))
    }

    @Test
    fun fallsBackWhenTheServerNamesNoPdf() {
        assertEquals("tickets.pdf", TicketPdfFiles.fileName(null))
        assertEquals("tickets.pdf", TicketPdfFiles.fileName("ticket.pkpass"))
    }
}
