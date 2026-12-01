package de.olidoh.relist.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.olidoh.relist.BuildConfig
import de.olidoh.relist.sync.Provider
import de.olidoh.relist.sync.SyncState
import java.text.DateFormat
import java.util.Date

@Composable
fun SettingsScreen(vm: AppViewModel, onSignIn: () -> Unit, onGoogle: () -> Unit) {
    val signedIn by vm.signedIn.collectAsStateWithLifecycle()
    val provider by vm.provider.collectAsStateWithLifecycle()
    val state by vm.syncState.collectAsStateWithLifecycle()
    val meta by vm.syncMeta.collectAsStateWithLifecycle()
    var webDav by rememberSaveable { mutableStateOf<Provider?>(null) }
    Scaffold(
        topBar = {
            RelistTopBar(
                title = { Text("Einstellungen") },
                navigationIcon = {
                    IconButton(onClick = { vm.goHome() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (vm.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            Text("Synchronisieren", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            val p = provider
            if (signedIn && p != null) {
                Text("Verbunden mit ${p.label}", style = MaterialTheme.typography.bodyLarge)
                meta.account?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                Text(
                    "Die Listen liegen im Ordner „${p.folderHint}“.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    when (val s = state) {
                        SyncState.Running -> "Synchronisiert gerade …"
                        is SyncState.Failed -> s.message
                        is SyncState.Done -> "Zuletzt synchronisiert: ${formatTime(s.time)}"
                        SyncState.Idle -> "Noch nicht synchronisiert"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (state is SyncState.Failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { vm.syncNow() }, enabled = state != SyncState.Running) { Text("Jetzt synchronisieren") }
                    OutlinedButton(onClick = { vm.signOut() }) { Text("Trennen") }
                }
                Text(
                    "Zum Wechseln des Ziels zuerst trennen. Die Listen bleiben dabei auf dem Gerät und werden " +
                        "danach in das neue Ziel hochgeladen.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                if (p == Provider.ONEDRIVE) {
                    Text(
                        "Die OneDrive-Anmeldung ist abgelaufen. Bitte neu verbinden.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Text(
                    "Verbinde re.list mit einem Speicher, um die Listen auf allen Geräten zu haben. Ohne Verbindung " +
                        "bleiben sie nur auf diesem Gerät.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                val enabled = !vm.busy
                if (vm.hasClientId()) {
                    Button(onClick = onSignIn, enabled = enabled, modifier = Modifier.fillMaxWidth()) { Text("OneDrive (privat oder geschäftlich)") }
                }
                Button(onClick = onGoogle, enabled = enabled, modifier = Modifier.fillMaxWidth()) { Text("Google Drive") }
                Button(onClick = { webDav = Provider.NEXTCLOUD }, enabled = enabled, modifier = Modifier.fillMaxWidth()) { Text("Nextcloud") }
                Button(onClick = { webDav = Provider.SYNOLOGY }, enabled = enabled, modifier = Modifier.fillMaxWidth()) { Text("Synology NAS") }
            }

            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Text("Listen teilen", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            Text(
                "Teilen geht mit OneDrive: In einer Liste über das Menü „Teilen“ wählen und den Link z. B. per " +
                    "Messenger schicken. Die andere Person braucht re.list und ein Microsoft-Konto. Sie teilt die " +
                    "Nachricht an re.list oder fügt den Link auf der Startseite über „Geteilte Liste hinzufügen“ ein. " +
                    "Danach sehen und bearbeiten alle dieselbe Liste; gleichzeitige Änderungen werden je Eintrag " +
                    "zusammengeführt. Mit Google Drive, Nextcloud oder Synology werden die Listen nur zwischen " +
                    "deinen eigenen Geräten abgeglichen.",
                style = MaterialTheme.typography.bodyMedium,
            )

            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Text(
                "re.list ${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    webDav?.let { target ->
        WebDavDialog(target, busy = vm.busy, onDismiss = { webDav = null }) { server, user, password ->
            vm.connectWebDav(target, server, user, password) { webDav = null }
        }
    }
}

/** Zugangsdaten für Nextcloud oder Synology. */
@Composable
private fun WebDavDialog(
    provider: Provider,
    busy: Boolean,
    onDismiss: () -> Unit,
    onConnect: (server: String, user: String, password: String) -> Unit,
) {
    var server by rememberSaveable { mutableStateOf("") }
    var user by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    val nextcloud = provider == Provider.NEXTCLOUD
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Mit ${provider.label} verbinden") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (nextcloud) {
                        "Adresse deiner Nextcloud, z. B. cloud.example.de. Als Passwort am besten ein App-Passwort " +
                            "verwenden (Nextcloud › Einstellungen › Sicherheit › Neues App-Passwort)."
                    } else {
                        "Auf der Synology das Paket „WebDAV Server“ installieren und HTTPS einschalten. Adresse mit " +
                            "freigegebenem Ordner angeben, z. B. nas.example.de:5006/home. Das Zertifikat der " +
                            "Synology muss gültig sein (z. B. Let’s Encrypt)."
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedTextField(
                    value = server,
                    onValueChange = { server = it },
                    label = { Text(if (nextcloud) "Serveradresse" else "WebDAV-Adresse mit Ordner") },
                    placeholder = { Text(if (nextcloud) "cloud.example.de" else "nas.example.de:5006/home") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = user,
                    onValueChange = { user = it },
                    label = { Text("Benutzername") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(if (nextcloud) "App-Passwort" else "Passwort") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConnect(server, user, password) },
                enabled = !busy && server.isNotBlank() && user.isNotBlank() && password.isNotEmpty(),
            ) { Text("Verbinden") }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text("Abbrechen") } },
    )
}

private fun formatTime(time: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(time))
