package dev.foldbar.ui

import android.content.Intent
import android.Manifest
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.result.contract.ActivityResultContracts
import dev.foldbar.core.search.Source
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import dev.foldbar.search.Opener

class SearchActivity : ComponentActivity() {
    private lateinit var vm: SearchViewModel
    private val askPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { vm.refresh() }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val graph = Graph.get(this)
        vm = SearchViewModel(graph.sources, graph.usage, { Opener.open(this, it) })

        setContent {
            FoldbarTheme {
                val state by vm.state.collectAsState()
                LaunchedEffect(state.finished) { if (state.finished) close() }
                SearchScreen(
                    state = state,
                    onQuery = vm::onQuery,
                    onSubmit = vm::onSubmit,
                    onTap = vm::onTap,
                    onLongPress = {},
                    onDismiss = ::close,
                    onGrant = ::grant,
                )
            }
        }
    }

    /** Opened again while still alive: a fresh launch starts empty. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        vm.onQuery("")
    }

    override fun onDestroy() {
        vm.cancel()
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        vm.refresh() // a permission may have been granted or revoked while we were away
    }

    private fun grant(source: Source) {
        val permission = Graph.get(this).sources.firstOrNull { it.source == source }?.missingPermission() ?: return vm.refresh()
        if (permission == Manifest.permission.MANAGE_EXTERNAL_STORAGE) {
            startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName")))
        } else {
            askPermission.launch(permission)
        }
    }

    private fun close() {
        finish()
        overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
    }
}
