package de.olidoh.relist.data

import de.olidoh.relist.sync.ShareLinks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShareLinksTest {
    @Test
    fun kodiertWieVonMicrosoftBeschrieben() {
        // Beispiel aus der Graph-Dokumentation zu /shares
        assertEquals(
            "u!aHR0cHM6Ly9vbmVkcml2ZS5saXZlLmNvbS9yZWRpcj9yZXNpZD0xMjM0",
            ShareLinks.encode("https://onedrive.live.com/redir?resid=1234"),
        )
    }

    @Test
    fun findetLinkInNachricht() {
        val text = ShareLinks.message("Einkauf", "https://1drv.ms/u/s!AbCd-123")
        assertEquals("https://1drv.ms/u/s!AbCd-123", ShareLinks.find(text))
        assertEquals(
            "https://contoso-my.sharepoint.com/:u:/g/personal/x/EaBc?e=1",
            ShareLinks.find("Hier: https://contoso-my.sharepoint.com/:u:/g/personal/x/EaBc?e=1."),
        )
        assertNull(ShareLinks.find("https://example.com/liste"))
    }
}
