package de.olidoh.relist.sync

import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WebDavTest {
    @Test
    fun parsesNextcloudMultistatus() {
        val xml = """<?xml version="1.0"?>
<d:multistatus xmlns:d="DAV:" xmlns:s="http://sabredav.org/ns" xmlns:oc="http://owncloud.org/ns">
 <d:response>
  <d:href>/remote.php/dav/files/oli/Apps/re.list/</d:href>
  <d:propstat><d:prop><d:getetag>&quot;674f1a&quot;</d:getetag><d:resourcetype><d:collection/></d:resourcetype></d:prop>
  <d:status>HTTP/1.1 200 OK</d:status></d:propstat>
 </d:response>
 <d:response>
  <d:href>/remote.php/dav/files/oli/Apps/re.list/abc-123.json</d:href>
  <d:propstat><d:prop><d:getetag>&quot;9f2e&quot;</d:getetag><d:resourcetype/></d:prop>
  <d:status>HTTP/1.1 200 OK</d:status></d:propstat>
 </d:response>
</d:multistatus>"""
        val entries = WebDavXml.parse(xml)
        assertEquals(2, entries.size)
        assertTrue(entries[0].collection)
        assertEquals("abc-123.json", entries[1].name)
        assertEquals("9f2e", entries[1].etag)
        assertFalse(entries[1].collection)
    }

    @Test
    fun parsesOtherPrefixAndMissingEtag() {
        val xml = """<?xml version="1.0" encoding="utf-8"?>
<D:multistatus xmlns:D="DAV:">
 <D:response>
  <D:href>/home/Apps/re.list/Liste%20eins.json</D:href>
  <D:propstat><D:prop><D:resourcetype/></D:prop><D:status>HTTP/1.1 200 OK</D:status></D:propstat>
  <D:propstat><D:prop><D:getetag/></D:prop><D:status>HTTP/1.1 404 Not Found</D:status></D:propstat>
 </D:response>
</D:multistatus>"""
        val e = WebDavXml.parse(xml).single()
        assertEquals("Liste eins.json", e.name)
        assertNull(e.etag)
    }

    @Test
    fun etagQuoting() {
        assertEquals("abc", WebDavXml.unquote("W/\"abc\""))
        assertEquals("\"abc\"", WebDavXml.quote("abc"))
    }

    @Test
    fun nextcloudBaseUrl() {
        assertEquals(
            "https://cloud.example.de/remote.php/dav/files/oli/",
            WebDavClient.baseUrl("cloud.example.de", "oli").toString(),
        )
        assertEquals(
            "https://example.de/nextcloud/remote.php/dav/files/oli/",
            WebDavClient.baseUrl("https://example.de/nextcloud/index.php/apps/files/", "oli").toString(),
        )
        assertEquals(
            "https://example.de/nextcloud/",
            WebDavClient.nextcloudRoot("https://example.de/nextcloud/remote.php/dav".toHttpUrl()).toString(),
        )
    }

    @Test
    fun synologyBaseUrl() {
        assertEquals("https://nas.example.de:5006/home/", WebDavClient.baseUrl("nas.example.de:5006/home", null).toString())
        assertEquals("https://nas.example.de:5006/home/", WebDavClient.baseUrl("https://nas.example.de:5006/home/", null).toString())
    }
}
