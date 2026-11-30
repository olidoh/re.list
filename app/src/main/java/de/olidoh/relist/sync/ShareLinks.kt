package de.olidoh.relist.sync

import java.util.Base64

/** Hilfen rund um OneDrive-Freigabelinks. */
object ShareLinks {
    private val urlRegex = Regex("""https://\S+""")

    /** Kodiert einen Freigabelink für den Graph-Aufruf `/shares/{id}` („u!“ + Base64url ohne Auffüllung). */
    fun encode(url: String): String =
        "u!" + Base64.getUrlEncoder().withoutPadding().encodeToString(url.trim().toByteArray(Charsets.UTF_8))

    /** Sucht einen OneDrive- oder SharePoint-Link in einem Text, z. B. in einer weitergeleiteten Nachricht. */
    fun find(text: String): String? = urlRegex.findAll(text).map { it.value.trimEnd('.', ',', ')', '“', '"', '\'') }
        .firstOrNull { isOneDrive(it) }

    fun isOneDrive(url: String): Boolean {
        val host = url.removePrefix("https://").substringBefore('/').lowercase()
        return host == "1drv.ms" || host.endsWith("onedrive.live.com") || host.endsWith(".sharepoint.com") ||
            host.endsWith("onedrive.com")
    }

    /** Text zum Weitergeben, z. B. per Messenger. */
    fun message(listName: String, url: String): String =
        "Ich habe die Liste „$listName“ in re.list mit dir geteilt. Öffne re.list, tippe auf „Geteilte Liste " +
            "hinzufügen“ und füge diesen Link ein (oder teile diese Nachricht direkt an re.list):\n$url"
}
