package de.olidoh.relist

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import de.olidoh.relist.ui.AppViewModel
import de.olidoh.relist.ui.RelistRoot
import de.olidoh.relist.ui.RelistTheme

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    private val signIn = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        vm.onSignInResult(result.data)
    }

    private val googleAuth = registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        if (result.resultCode == RESULT_OK) {
            vm.onGoogleResult(result.data)
        } else {
            vm.message = "Google-Anmeldung abgebrochen."
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) handleIntent(intent)
        setContent {
            RelistTheme {
                RelistRoot(
                    vm,
                    onSignIn = { startSignIn() },
                    onGoogle = { startGoogle() },
                    onShareText = { shareText(it) },
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        vm.syncOnStart()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
        // Liste direkt öffnen, z. B. vom Widget aus (Schritt 3)
        intent.getStringExtra(EXTRA_LIST_ID)?.let { vm.open(it) }
        // Freigabelink, der per „Teilen“ an re.list geschickt wurde
        if (intent.action == Intent.ACTION_SEND) {
            intent.getStringExtra(Intent.EXTRA_TEXT)?.let { vm.addShared(it) }
        }
    }

    private fun startSignIn() {
        if (!vm.hasClientId()) {
            vm.message = "OneDrive ist in dieser Version noch nicht eingerichtet (Client-ID fehlt)."
            return
        }
        signIn.launch(vm.signInIntent())
    }

    private fun startGoogle() {
        vm.connectGoogle { pending -> googleAuth.launch(IntentSenderRequest.Builder(pending.intentSender).build()) }
    }

    private fun shareText(text: String) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        startActivity(Intent.createChooser(send, "Liste teilen"))
    }

    companion object {
        const val EXTRA_LIST_ID = "listId"
    }
}
