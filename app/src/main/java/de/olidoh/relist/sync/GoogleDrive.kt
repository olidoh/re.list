package de.olidoh.relist.sync

import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException

/**
 * Google-Anmeldung über die Google-Play-Dienste (Identity AuthorizationClient). Erlaubt wird nur `drive.file`:
 * re.list sieht ausschließlich die Dateien, die es selbst angelegt hat. Die App wird bei Google über Paketname und
 * SHA-1 des Signaturzertifikats erkannt (Android-OAuth-Client im Google-Cloud-Projekt); eine Client-ID im Code
 * ist nicht nötig.
 */
class GoogleAuth(context: Context) {
    private val app = context.applicationContext
    private val client get() = Identity.getAuthorizationClient(app)
    @Volatile private var cached: Pair<String, Long>? = null

    private val request: AuthorizationRequest =
        AuthorizationRequest.builder().setRequestedScopes(listOf(Scope(DRIVE_FILE))).build()

    /** Startet die Anmeldung. Hat das Ergebnis eine Auflösung, muss sie die Activity anzeigen. */
    suspend fun authorize(): AuthorizationResult = client.authorize(request).await()

    fun resultFromIntent(data: Intent?): AuthorizationResult = client.getAuthorizationResultFromIntent(data)

    /** Gültiges Zugriffstoken; ohne Bildschirm, solange die Freigabe besteht. */
    suspend fun accessToken(): String {
        cached?.let { (token, until) -> if (System.currentTimeMillis() < until) return token }
        val result = try {
            authorize()
        } catch (e: Exception) {
            throw IOException("Google-Anmeldung nicht möglich: ${e.message ?: e.javaClass.simpleName}", e)
        }
        if (result.hasResolution()) throw NotSignedInException()
        val token = result.accessToken ?: throw NotSignedInException()
        remember(token)
        return token
    }

    fun remember(token: String) {
        cached = token to System.currentTimeMillis() + 45 * 60 * 1000L
    }

    /** Verwirft ein abgelehntes Token, damit beim nächsten Versuch ein neues geholt wird. */
    suspend fun invalidate(token: String) {
        cached = null
        withContext(Dispatchers.IO) { runCatching { GoogleAuthUtil.clearToken(app, token) } }
    }

    fun forget() {
        cached = null
    }

    companion object {
        const val DRIVE_FILE = "https://www.googleapis.com/auth/drive.file"
    }
}

@Serializable
private data class GFile(val id: String, val name: String = "", val version: String? = null, val trashed: Boolean = false)

@Serializable
private data class GFileList(val files: List<GFile> = emptyList(), val nextPageToken: String? = null)

@Serializable
private data class GUser(val emailAddress: String? = null, val displayName: String? = null)

@Serializable
private data class GAbout(val user: GUser? = null)

/**
 * Der Ordner `re.list` in „Meine Ablage“ von Google Drive. Mit `drive.file` sieht die App nur selbst angelegte
 * Ordner; deshalb liegt er direkt in „Meine Ablage“ und nicht in einem vorhandenen Ordner „Apps“.
 * Google Drive kennt kein If-Match: vor dem Überschreiben wird die Versionsnummer der Datei verglichen.
 */
class GoogleDriveClient(private val http: OkHttpClient, private val auth: GoogleAuth) : CloudFolder {
    private val json = Json { ignoreUnknownKeys = true }
    private var folderId: String? = null

    override suspend fun list(): List<RemoteFile> {
        val folder = folder()
        val result = mutableListOf<RemoteFile>()
        var page: String? = null
        do {
            val url = API.newBuilder().addPathSegment("files")
                .addQueryParameter("q", "'$folder' in parents and trashed = false")
                .addQueryParameter("fields", "nextPageToken,files(id,name,version)")
                .addQueryParameter("pageSize", "1000")
                .addQueryParameter("spaces", "drive")
                .apply { page?.let { addQueryParameter("pageToken", it) } }
                .build()
            val list = json.decodeFromString(GFileList.serializer(), send(Request.Builder().url(url).get())!!)
            result += list.files.map { RemoteFile(it.id, it.name, it.version) }
            page = list.nextPageToken
        } while (page != null)
        return result
    }

    override suspend fun download(file: RemoteFile): ByteArray? {
        val url = API.newBuilder().addPathSegment("files").addPathSegment(file.id).addQueryParameter("alt", "media").build()
        return sendBytes(Request.Builder().url(url).get())
    }

    override suspend fun create(name: String, bytes: ByteArray): RemoteFile {
        val meta = """{"name":${quote(name)},"parents":[${quote(folder())}],"mimeType":"application/json"}"""
        val body = MultipartBody.Builder().setType("multipart/related".toMediaType())
            .addPart(meta.toRequestBody(JSON))
            .addPart(bytes.toRequestBody(JSON))
            .build()
        val url = UPLOAD.newBuilder().addPathSegment("files")
            .addQueryParameter("uploadType", "multipart")
            .addQueryParameter("fields", FIELDS)
            .build()
        return toRemote(send(Request.Builder().url(url).post(body))!!)
    }

    override suspend fun update(file: RemoteFile, bytes: ByteArray, expectedTag: String?): RemoteFile {
        if (expectedTag != null) {
            val now = stat(file) ?: throw CloudConflictException()
            if (now.tag != expectedTag) throw CloudConflictException()
        }
        val url = UPLOAD.newBuilder().addPathSegment("files").addPathSegment(file.id)
            .addQueryParameter("uploadType", "media")
            .addQueryParameter("fields", FIELDS)
            .build()
        return toRemote(send(Request.Builder().url(url).patch(bytes.toRequestBody(JSON)))!!)
    }

    override suspend fun stat(file: RemoteFile): RemoteFile? {
        val url = API.newBuilder().addPathSegment("files").addPathSegment(file.id)
            .addQueryParameter("fields", "$FIELDS,trashed").build()
        val body = send(Request.Builder().url(url).get(), allow404 = true) ?: return null
        val f = json.decodeFromString(GFile.serializer(), body)
        return if (f.trashed) null else RemoteFile(f.id, f.name, f.version)
    }

    override suspend fun accountName(): String? = runCatching {
        val url = API.newBuilder().addPathSegment("about").addQueryParameter("fields", "user(emailAddress,displayName)").build()
        val user = json.decodeFromString(GAbout.serializer(), send(Request.Builder().url(url).get())!!).user
        user?.emailAddress ?: user?.displayName
    }.getOrNull()

    /** ID des Ordners `re.list`; legt ihn beim ersten Mal an. */
    private suspend fun folder(): String {
        folderId?.let { return it }
        val url = API.newBuilder().addPathSegment("files")
            .addQueryParameter(
                "q",
                "name = '$FOLDER' and mimeType = '$FOLDER_MIME' and 'root' in parents and trashed = false",
            )
            .addQueryParameter("fields", "files(id,name)")
            .addQueryParameter("orderBy", "createdTime")
            .addQueryParameter("spaces", "drive")
            .build()
        val found = json.decodeFromString(GFileList.serializer(), send(Request.Builder().url(url).get())!!).files.firstOrNull()
        val id = found?.id ?: run {
            val meta = """{"name":"$FOLDER","mimeType":"$FOLDER_MIME","parents":["root"]}"""
            val create = API.newBuilder().addPathSegment("files").addQueryParameter("fields", "id").build()
            json.decodeFromString(GFile.serializer(), send(Request.Builder().url(create).post(meta.toRequestBody(JSON)))!!).id
        }
        folderId = id
        return id
    }

    private fun toRemote(body: String): RemoteFile =
        json.decodeFromString(GFile.serializer(), body).let { RemoteFile(it.id, it.name, it.version) }

    private suspend fun send(builder: Request.Builder, allow404: Boolean = false): String? =
        execute(builder, allow404) { it.body?.string().orEmpty() }

    private suspend fun sendBytes(builder: Request.Builder): ByteArray? =
        execute(builder, allow404 = true) { it.body?.bytes() ?: throw IOException("Leere Antwort") }

    private suspend fun <T> execute(builder: Request.Builder, allow404: Boolean, read: (Response) -> T): T? {
        var wait = 1000L
        var renewed = false
        var attempt = 0
        while (true) {
            attempt++
            val token = auth.accessToken()
            try {
                return withContext(Dispatchers.IO) {
                    http.newCall(builder.header("Authorization", "Bearer $token").build()).execute().use { resp ->
                        when {
                            resp.code == 404 && allow404 -> null
                            !resp.isSuccessful -> throw CloudException(resp.code, "Google-Drive-Fehler ${resp.code}: ${errorText(resp)}")
                            else -> read(resp)
                        }
                    }
                }
            } catch (e: CloudException) {
                if (e.code == 401 && !renewed) {
                    auth.invalidate(token)
                    renewed = true
                    continue
                }
                if ((e.code != 429 && e.code < 500 && e.code != 403) || attempt >= 3) throw e
            } catch (e: IOException) {
                if (attempt >= 3) throw e
            }
            delay(wait)
            wait *= 2
        }
    }

    private fun errorText(resp: Response): String {
        val body = resp.body?.string().orEmpty()
        return Regex("\"message\"\\s*:\\s*\"([^\"]*)\"").find(body)?.groupValues?.get(1) ?: body.take(200)
    }

    private fun quote(s: String): String = "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

    companion object {
        private val API: HttpUrl = "https://www.googleapis.com/drive/v3/".toHttpUrl()
        private val UPLOAD: HttpUrl = "https://www.googleapis.com/upload/drive/v3/".toHttpUrl()
        private val JSON = "application/json; charset=utf-8".toMediaType()
        private const val FIELDS = "id,name,version"
        private const val FOLDER = "re.list"
        private const val FOLDER_MIME = "application/vnd.google-apps.folder"
    }
}
