package de.olidoh.relist.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.olidoh.relist.BuildConfig
import de.olidoh.relist.sync.SyncState
import java.text.DateFormat
import java.util.Date

@Composable
fun SettingsScreen(vm: AppViewModel, onSignIn: () -> Unit) {
    val signedIn by vm.signedIn.collectAsStateWithLifecycle()
    val state by vm.syncState.collectAsStateWithLifecycle()
    val meta by vm.syncMeta.collectAsStateWithLifecycle()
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
            Text("OneDrive", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            if (!vm.hasClientId()) {
                Text(
                    "Diese Version ist noch nicht mit einer Microsoft-App-Registrierung verbunden. " +
                        "Die Listen bleiben auf diesem Gerät.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            } else if (!signedIn) {
                Text(
                    "Mit OneDrive verbinden, um die Listen auf allen Geräten zu haben und mit anderen zu teilen. " +
                        "Privates und geschäftliches Microsoft-Konto funktionieren beide. Die Listen liegen dann " +
                        "im Ordner „OneDrive › Apps › re.list“.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Button(onClick = onSignIn) { Text("Mit OneDrive verbinden") }
            } else {
                Text("Verbunden als ${meta.account ?: "Microsoft-Konto"}", style = MaterialTheme.typography.bodyLarge)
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
                    OutlinedButton(onClick = { vm.signOut() }) { Text("Abmelden") }
                }
            }

            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Text("Listen teilen", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            Text(
                "In einer Liste über das Menü „Teilen“ wählen und den Link z. B. per Messenger schicken. " +
                    "Die andere Person braucht re.list und ein Microsoft-Konto. Sie teilt die Nachricht an re.list " +
                    "oder fügt den Link auf der Startseite über „Geteilte Liste hinzufügen“ ein. Danach sehen und " +
                    "bearbeiten alle dieselbe Liste; gleichzeitige Änderungen werden je Eintrag zusammengeführt.",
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
}

private fun formatTime(time: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(time))
