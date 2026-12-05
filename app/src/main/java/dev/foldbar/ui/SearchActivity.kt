package dev.foldbar.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import dev.foldbar.search.Opener

class SearchActivity : ComponentActivity() {
    private lateinit var vm: SearchViewModel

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

    private fun close() {
        finish()
        overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
    }
}
