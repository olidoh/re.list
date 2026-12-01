package de.olidoh.relist.sync

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.w3c.dom.Element
import java.io.IOException
import java.net.URLDecoder
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Zugriff per WebDAV auf Nextcloud oder eine Synology (Paket „WebDAV Server“). [base] ist die WebDAV-Adresse des
 * eigenen Speichers, z. B. `https://cloud.example.de/remote.php/dav/files/oli/` oder `https://nas:5006/home/`.
 * Die Listen liegen darunter im Ordner `Apps/re.list`, wie bei OneDrive.
 */
class WebDavClient(
    private val http: OkHttpClient,
    private val base: HttpUrl,
    private val user: String,
    private val password: String,
    private val label: String,
) : CloudFolder {
    private val folder: HttpUrl = base.newBuilder().addPathSegment("Apps").addPathSegment("re.list").addPathSegment("").build()
    private var folderReady = false

    override suspend fun list(): List<RemoteFile> {
        ensureFolder()
        val xml = propfind(folder, depth = 1) ?: return emptyList()
        return WebDavXml.parse(xml)
            .filter { !it.collection }
            .map { RemoteFile(folder.resolve(it.href)?.encodedPath ?: it.href, it.name, it.etag) }
    }

    override suspend fun download(file: RemoteFile): ByteArray? = retrying {
        call(Request.Builder().url(url(file)).get()) { resp ->
            when {
                resp.code == 404 -> null
                !resp.isSuccessful -> throw error(resp, "beim Laden")
                else -> resp.body?.bytes() ?: throw IOException("Leere Antwort")
            }
        }
    }

    override suspend fun create(name: String, bytes: ByteArray): RemoteFile {
        ensureFolder()
        val target = folder.newBuilder().addPathSegment(name).build()
        val file = RemoteFile(target.encodedPath, name, null)
        return put(file, bytes) { it.header("If-None-Match", "*") }
            ?: throw CloudConflictException()
    }

    override suspend fun update(file: RemoteFile, bytes: ByteArray, expectedTag: String?): RemoteFile =
        put(file, bytes) { b -> expectedTag?.let { b.header("If-Match", WebDavXml.quote(it)) } }
            ?: throw CloudConflictException()

    override suspend fun stat(file: RemoteFile): RemoteFile? {
        val xml = propfind(url(file), depth = 0) ?: return null
        val entry = WebDavXml.parse(xml).firstOrNull() ?: return null
        return file.copy(tag = entry.etag)
    }

    override suspend fun accountName(): String = label

    /** Prüft Adresse und Anmeldung und legt den App-Ordner an. Wirft eine verständliche Meldung bei Fehlern. */
    suspend fun check() {
        folderReady = false
        ensureFolder()
    }

    /** Lädt hoch. Null, wenn die Bedingung (If-Match / If-None-Match) nicht erfüllt ist. */
    private suspend fun put(file: RemoteFile, bytes: ByteArray, condition: (Request.Builder) -> Unit): RemoteFile? = retrying {
        val req = Request.Builder().url(url(file)).put(bytes.toRequestBody(JSON)).also(condition)
        val etag = call(req) { resp ->
            when {
                resp.code == 412 -> return@call null
                !resp.isSuccessful -> throw error(resp, "beim Speichern")
                else -> resp.header("ETag") ?: resp.header("OC-ETag") ?: ""
            }
        } ?: return@retrying null
        // Manche Server (z. B. Synology) schicken kein ETag zurück: dann einzeln nachfragen
        if (etag.isNotEmpty() && !etag.startsWith("W/")) file.copy(tag = WebDavXml.unquote(etag))
        else stat(file) ?: file
    }

    private suspend fun ensureFolder() {
        if (folderReady) return
        if (propfind(folder, depth = 0) == null) {
            mkcol(base.newBuilder().addPathSegment("Apps").addPathSegment("").build())
            mkcol(folder)
        }
        folderReady = true
    }

    private suspend fun mkcol(url: HttpUrl) = retrying {
        call(Request.Builder().url(url).method("MKCOL", null)) { resp ->
            // 405: Ordner gibt es schon
            if (!resp.isSuccessful && resp.code != 405) throw error(resp, "beim Anlegen des Ordners ${url.encodedPath}")
        }
    }

    /** PROPFIND; null, wenn es den Pfad nicht gibt. */
    private suspend fun propfind(url: HttpUrl, depth: Int): String? = retrying {
        val req = Request.Builder().url(url)
            .header("Depth", depth.toString())
            .method("PROPFIND", PROPFIND_BODY.toRequestBody(XML))
        call(req) { resp ->
            when {
                resp.code == 404 -> null
                !resp.isSuccessful -> throw error(resp, "beim Lesen des Ordners")
                else -> resp.body?.string().orEmpty()
            }
        }
    }

    private fun url(file: RemoteFile): HttpUrl = base.resolve(file.id) ?: throw IOException("Ungültiger Pfad ${file.id}")

    private suspend fun <T> call(builder: Request.Builder, handle: (Response) -> T): T = withContext(Dispatchers.IO) {
        val req = builder.header("Authorization", Credentials.basic(user, password, Charsets.UTF_8)).build()
        http.newCall(req).execute().use(handle)
    }

    private fun error(resp: Response, what: String): CloudException = CloudException(
        resp.code,
        when (resp.code) {
            401 -> "Anmeldung abgelehnt. Benutzername und (App-)Passwort prüfen."
            403 -> "Kein Zugriff $what (403). Hat das Konto Schreibrechte?"
            404 -> "Adresse nicht gefunden (404). WebDAV-Adresse prüfen."
            else -> "$label: Fehler ${resp.code} $what"
        },
    )

    /** Wiederholt bei Netzaussetzern und Serverfehlern mit wachsender Wartezeit (1, 2 Sekunden). */
    private suspend fun <T> retrying(block: suspend () -> T): T {
        var wait = 1000L
        repeat(2) {
            try {
                return block()
            } catch (e: CloudException) {
                if (e.code != 429 && e.code < 500) throw e
            } catch (e: CloudConflictException) {
                throw e
            } catch (e: IOException) {
                // Netzwerkfehler: kurz warten und erneut versuchen
            }
            delay(wait)
            wait *= 2
        }
        return block()
    }

    companion object {
        private val JSON = "application/json".toMediaType()
        private val XML = "application/xml; charset=utf-8".toMediaType()
        private const val PROPFIND_BODY = """<?xml version="1.0" encoding="utf-8"?>
<d:propfind xmlns:d="DAV:"><d:prop><d:getetag/><d:resourcetype/></d:prop></d:propfind>"""

        /**
         * Macht aus der Eingabe des Nutzers die WebDAV-Adresse. Nextcloud: Serveradresse genügt, der Pfad
         * `remote.php/dav/files/<id>/` wird ergänzt. Synology: Adresse samt freigegebenem Ordner, z. B.
         * `https://nas.example.de:5006/home`.
         */
        fun baseUrl(input: String, nextcloudUserId: String?): HttpUrl? {
            var text = input.trim()
            if (text.isEmpty()) return null
            if (!text.contains("://")) text = "https://$text"
            val url = text.toHttpUrlOrNull() ?: return null
            if (nextcloudUserId == null) return url.newBuilder().addPathSegment("").build().normalized()
            val root = nextcloudRoot(url)
            return root.newBuilder()
                .addPathSegments("remote.php/dav/files")
                .addPathSegment(nextcloudUserId)
                .addPathSegment("")
                .build()
                .normalized()
        }

        /** Serveradresse von Nextcloud ohne `index.php`, `remote.php` usw., mit Schrägstrich am Ende. */
        fun nextcloudRoot(url: HttpUrl): HttpUrl {
            val segments = url.pathSegments.filter { it.isNotEmpty() }
            val cut = segments.indexOfFirst { it == "index.php" || it == "remote.php" || it == "apps" || it == "ocs" }
            val keep = if (cut >= 0) segments.take(cut) else segments
            val b = url.newBuilder().encodedPath("/").query(null).fragment(null)
            keep.forEach { b.addPathSegment(it) }
            return b.addPathSegment("").build()
        }

        /**
         * Fragt bei Nextcloud die Benutzer-ID ab. Sie steht im WebDAV-Pfad und kann vom Anmeldenamen abweichen
         * (z. B. bei Anmeldung mit E-Mail-Adresse).
         */
        suspend fun nextcloudUserId(http: OkHttpClient, root: HttpUrl, user: String, password: String): String =
            withContext(Dispatchers.IO) {
                val url = root.newBuilder().addPathSegments("ocs/v1.php/cloud/user").addQueryParameter("format", "json").build()
                val req = Request.Builder().url(url)
                    .header("OCS-APIRequest", "true")
                    .header("Authorization", Credentials.basic(user, password, Charsets.UTF_8))
                    .build()
                http.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    when {
                        resp.code == 401 -> throw CloudException(401, "Anmeldung abgelehnt. Benutzername und App-Passwort prüfen.")
                        resp.code == 404 -> throw CloudException(404, "Unter dieser Adresse wurde keine Nextcloud gefunden.")
                        !resp.isSuccessful -> throw CloudException(resp.code, "Nextcloud antwortet mit Fehler ${resp.code}.")
                    }
                    Regex("\"id\"\\s*:\\s*\"([^\"]+)\"").find(body)?.groupValues?.get(1)
                        ?: throw IOException("Unter dieser Adresse wurde keine Nextcloud gefunden.")
                }
            }

        /** Entfernt doppelte Schrägstriche am Ende. */
        private fun HttpUrl.normalized(): HttpUrl {
            val segs = pathSegments.filter { it.isNotEmpty() }
            val b = newBuilder().encodedPath("/")
            segs.forEach { b.addPathSegment(it) }
            return b.addPathSegment("").build()
        }
    }
}

/** Liest die Antwort eines PROPFIND (multistatus). */
object WebDavXml {
    data class Entry(val href: String, val name: String, val etag: String?, val collection: Boolean)

    fun parse(xml: String): List<Entry> {
        val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        val doc = factory.newDocumentBuilder().parse(xml.byteInputStream(Charsets.UTF_8))
        val responses = doc.getElementsByTagNameNS("DAV:", "response")
        return (0 until responses.length).mapNotNull { i ->
            val r = responses.item(i) as Element
            val href = r.child("href")?.textContent?.trim() ?: return@mapNotNull null
            // Nur Eigenschaften mit Status 200 zählen
            var etag: String? = null
            var collection = false
            val stats = r.getElementsByTagNameNS("DAV:", "propstat")
            for (j in 0 until stats.length) {
                val ps = stats.item(j) as Element
                val status = ps.child("status")?.textContent.orEmpty()
                if (status.isNotEmpty() && !status.contains(" 200")) continue
                ps.getElementsByTagNameNS("DAV:", "getetag").item(0)?.textContent?.trim()?.takeIf { it.isNotEmpty() }
                    ?.let { etag = unquote(it) }
                if (ps.getElementsByTagNameNS("DAV:", "collection").length > 0) collection = true
            }
            val name = href.trimEnd('/').substringAfterLast('/').let { URLDecoder.decode(it.replace("+", "%2B"), "UTF-8") }
            Entry(href, name, etag, collection || href.endsWith("/"))
        }
    }

    fun unquote(etag: String): String = etag.removePrefix("W/").trim().removeSurrounding("\"")

    fun quote(etag: String): String = "\"$etag\""

    private fun Element.child(local: String): Element? {
        val list = getElementsByTagNameNS("DAV:", local)
        return if (list.length > 0) list.item(0) as Element else null
    }
}
