package de.olidoh.relist.sync

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

class GraphException(val code: Int, message: String) : IOException(message)

@Serializable
data class ParentRef(val driveId: String? = null, val id: String? = null)

@Serializable
data class DriveItem(
    val id: String,
    val name: String = "",
    val eTag: String? = null,
    val parentReference: ParentRef? = null,
    val file: JsonObject? = null,
    val folder: JsonObject? = null,
) {
    val driveId: String get() = parentReference?.driveId.orEmpty()
}

@Serializable
private data class ItemPage(
    val value: List<DriveItem> = emptyList(),
    @SerialName("@odata.nextLink") val nextLink: String? = null,
)

@Serializable
private data class Me(val displayName: String? = null, val userPrincipalName: String? = null, val mail: String? = null)

@Serializable
private data class DriveInfo(val id: String)

@Serializable
private data class LinkInfo(val webUrl: String? = null)

@Serializable
private data class Permission(val link: LinkInfo? = null)

/** Zugriff auf OneDrive über Microsoft Graph: eigener App-Ordner `Apps › re.list` und geteilte Dateien anderer. */
class GraphClient(private val http: OkHttpClient, private val auth: AuthManager) {
    private val json = Json { ignoreUnknownKeys = true }
    private val jsonType = "application/json".toMediaType()

    /**
     * Der App-Ordner im eigenen OneDrive (`Apps › re.list`, benannt nach der App-Registrierung), wie bei modplayer
     * und PicTresor. OneDrive legt ihn beim ersten Zugriff selbst an.
     */
    suspend fun appFolder(): DriveItem {
        val folder = json.decodeFromString(DriveItem.serializer(), send("GET", "$GRAPH/me/drive/special/approot", null))
        if (folder.driveId.isNotEmpty()) return folder
        // Manche Konten liefern keine parentReference mit: Laufwerks-ID dann einzeln abfragen
        val drive = json.decodeFromString(DriveInfo.serializer(), send("GET", "$GRAPH/me/drive?\$select=id", null))
        return folder.copy(parentReference = ParentRef(driveId = drive.id, id = folder.parentReference?.id))
    }

    /** Der frühere Ordner `OneDrive › re.list` oder null, wenn es ihn nicht (mehr) gibt. */
    suspend fun legacyFolder(): DriveItem? =
        getOrNull("$GRAPH/me/drive/root:/$LEGACY_FOLDER")?.let { json.decodeFromString(DriveItem.serializer(), it) }

    /**
     * Verschiebt eine Datei innerhalb desselben OneDrive in einen anderen Ordner. Die Datei behält ihre ID und ihre
     * Freigaben, geteilte Links funktionieren also weiter. Gibt es dort schon eine Datei mit dem Namen: Code 409.
     */
    suspend fun move(driveId: String, itemId: String, folderId: String): DriveItem {
        val body = """{"parentReference":{"id":"$folderId"},"@microsoft.graph.conflictBehavior":"fail"}"""
        return json.decodeFromString(
            DriveItem.serializer(),
            send("PATCH", "$GRAPH/drives/$driveId/items/$itemId", body.toRequestBody(jsonType)),
        )
    }

    /** Löscht eine Datei oder einen Ordner (landet im OneDrive-Papierkorb). */
    suspend fun delete(driveId: String, itemId: String) {
        try {
            send("DELETE", "$GRAPH/drives/$driveId/items/$itemId", null)
        } catch (e: GraphException) {
            if (e.code != 404) throw e
        }
    }

    /** true, wenn der Ordner weder Dateien noch Unterordner enthält. */
    suspend fun isEmpty(driveId: String, folderId: String): Boolean {
        val body = getOrNull("$GRAPH/drives/$driveId/items/$folderId/children?\$select=id&\$top=1") ?: return true
        return json.decodeFromString(ItemPage.serializer(), body).value.isEmpty()
    }

    /** Dateien in einem Ordner. */
    suspend fun children(driveId: String, folderId: String): List<DriveItem> {
        val result = mutableListOf<DriveItem>()
        var url: String? = "$GRAPH/drives/$driveId/items/$folderId/children?\$select=id,name,eTag,parentReference,file&\$top=200"
        while (url != null) {
            val page = json.decodeFromString(ItemPage.serializer(), getOrNull(url) ?: return result)
            result += page.value.filter { it.file != null }
            url = page.nextLink
        }
        return result
    }

    /** Angaben zu einer Datei oder null, wenn es sie nicht (mehr) gibt oder der Zugriff entzogen wurde. */
    suspend fun item(driveId: String, itemId: String): DriveItem? = try {
        getOrNull("$GRAPH/drives/$driveId/items/$itemId?\$select=id,name,eTag,parentReference,file")
            ?.let { json.decodeFromString(DriveItem.serializer(), it) }
    } catch (e: GraphException) {
        if (e.code == 403) null else throw e
    }

    /** Inhalt einer Datei oder null, wenn es sie nicht gibt. */
    suspend fun download(driveId: String, itemId: String): ByteArray? = retrying {
        val token = auth.accessToken()
        withContext(Dispatchers.IO) {
            val req = Request.Builder().url("$GRAPH/drives/$driveId/items/$itemId/content")
                .header("Authorization", "Bearer $token").build()
            http.newCall(req).execute().use { resp ->
                when {
                    resp.code == 404 -> null
                    !resp.isSuccessful -> throw GraphException(resp.code, "OneDrive-Fehler ${resp.code} beim Laden")
                    else -> resp.body?.bytes() ?: throw IOException("Leere Antwort")
                }
            }
        }
    }

    /** Legt eine Datei im Ordner an (oder ersetzt sie). */
    suspend fun uploadNew(driveId: String, folderId: String, name: String, bytes: ByteArray): DriveItem {
        val body = send("PUT", "$GRAPH/drives/$driveId/items/$folderId:/$name:/content", bytes.toRequestBody(jsonType))
        return json.decodeFromString(DriveItem.serializer(), body)
    }

    /**
     * Ersetzt den Inhalt einer vorhandenen Datei. Mit [ifMatch] nur, wenn sie seitdem niemand geändert hat;
     * sonst kommt eine [GraphException] mit Code 412.
     */
    suspend fun upload(driveId: String, itemId: String, bytes: ByteArray, ifMatch: String?): DriveItem {
        val body = send("PUT", "$GRAPH/drives/$driveId/items/$itemId/content", bytes.toRequestBody(jsonType), ifMatch)
        return json.decodeFromString(DriveItem.serializer(), body)
    }

    /**
     * Erstellt einen Link, mit dem andere die Datei bearbeiten können. Zuerst für alle mit dem Link (geht auch zu
     * privaten Konten), sonst – wenn die Organisation das nicht erlaubt – für Personen der eigenen Organisation.
     */
    suspend fun createEditLink(driveId: String, itemId: String): String {
        var last: GraphException? = null
        for (scope in listOf("anonymous", "organization")) {
            try {
                val body = send(
                    "POST",
                    "$GRAPH/drives/$driveId/items/$itemId/createLink",
                    """{"type":"edit","scope":"$scope"}""".toRequestBody(jsonType),
                )
                json.decodeFromString(Permission.serializer(), body).link?.webUrl?.let { return it }
            } catch (e: GraphException) {
                if (e.code >= 500 || e.code == 401) throw e
                last = e
            }
        }
        throw last ?: IOException("Kein Freigabelink erhalten")
    }

    /** Öffnet einen Freigabelink und sichert sich dauerhaften Zugriff auf die Datei. */
    suspend fun resolveShare(url: String): DriveItem {
        val body = send("GET", "$GRAPH/shares/${ShareLinks.encode(url)}/driveItem", null, prefer = "redeemSharingLink")
        return json.decodeFromString(DriveItem.serializer(), body)
    }

    /** Angezeigter Kontoname (E-Mail-Adresse). */
    suspend fun accountName(): String? = runCatching {
        getOrNull("$GRAPH/me?\$select=displayName,userPrincipalName,mail")?.let {
            val me = json.decodeFromString(Me.serializer(), it)
            me.mail ?: me.userPrincipalName ?: me.displayName
        }
    }.getOrNull()

    private suspend fun getOrNull(url: String): String? = try {
        send("GET", url, null)
    } catch (e: GraphException) {
        if (e.code == 404) null else throw e
    }

    private suspend fun send(
        method: String,
        url: String,
        body: RequestBody?,
        ifMatch: String? = null,
        prefer: String? = null,
    ): String = retrying {
        val token = auth.accessToken()
        withContext(Dispatchers.IO) {
            val req = Request.Builder().url(url).header("Authorization", "Bearer $token")
                .apply {
                    if (ifMatch != null) header("If-Match", ifMatch)
                    if (prefer != null) header("Prefer", prefer)
                }
                .method(method, body)
                .build()
            http.newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) throw GraphException(resp.code, "OneDrive-Fehler ${resp.code}: ${errorText(text)}")
                text
            }
        }
    }

    private fun errorText(body: String): String =
        Regex("\"message\"\\s*:\\s*\"([^\"]*)\"").find(body)?.groupValues?.get(1) ?: body.take(200)

    /** Wiederholt bei Netzaussetzern und Drosselung mit wachsender Wartezeit (1, 2, 4 Sekunden). */
    private suspend fun <T> retrying(block: suspend () -> T): T {
        var wait = 1000L
        repeat(3) {
            try {
                return block()
            } catch (e: GraphException) {
                if (e.code != 429 && e.code < 500) throw e
            } catch (e: IOException) {
                // Netzwerkfehler: kurz warten und erneut versuchen
            }
            delay(wait)
            wait *= 2
        }
        return block()
    }

    companion object {
        private const val GRAPH = "https://graph.microsoft.com/v1.0"
        /** Früher lagen die Listen direkt in `OneDrive › re.list`; sie werden beim Abgleich in den App-Ordner verschoben. */
        const val LEGACY_FOLDER = "re.list"
    }
}
