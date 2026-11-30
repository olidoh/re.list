package de.olidoh.relist

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import de.olidoh.relist.ui.AppViewModel
import de.olidoh.relist.ui.RelistRoot
import de.olidoh.relist.ui.RelistTheme

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) handleIntent(intent)
        setContent {
            RelistTheme {
                RelistRoot(vm)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    /** Öffnet direkt eine Liste, z. B. vom Widget aus (Schritt 3). */
    private fun handleIntent(intent: Intent?) {
        intent?.getStringExtra(EXTRA_LIST_ID)?.let { vm.open(it) }
    }

    companion object {
        const val EXTRA_LIST_ID = "listId"
    }
}
