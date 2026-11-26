package com.escaque.app.ui.licenses

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import com.escaque.app.ui.base.BaseActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.escaque.app.R
import com.escaque.app.ui.compose.LocalEscaqueColors
import com.escaque.app.ui.compose.EscaqueTheme

data class LicenseEntry(
    val icon: Int,
    val title: String,
    val author: String,
    val license: String,
    val url: String,
    val tinted: Boolean = true,
)

class LicensesActivity : BaseActivity() {

    /** Dibuja la lista de licencias en Compose. */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val entries = listOf(
            LicenseEntry(R.drawable.piece_wknight, "Piezas Cburnett", "Colin M.L. Burnett",
                "CC BY-SA 3.0 / GPLv2+", "https://commons.wikimedia.org/wiki/Category:SVG_chess_pieces", tinted = false),
            LicenseEntry(R.drawable.ic_search, "Stockfish 19", "Equipo de Stockfish",
                "GPLv3", "https://github.com/official-stockfish/Stockfish"),
            LicenseEntry(R.drawable.ic_search, "stockfish.js (WebAssembly)", "Nathan Rugg y Chess.com",
                "GPLv3", "https://github.com/nmrugg/stockfish.js"),
            LicenseEntry(R.drawable.ic_info, "Figtree", "The Figtree Project Authors",
                "SIL Open Font License 1.1", "https://github.com/erikdkennedy/figtree"),
            LicenseEntry(R.drawable.ic_info, "Bricolage Grotesque", "The Bricolage Grotesque Project Authors",
                "SIL Open Font License 1.1", "https://github.com/ateliertriay/bricolage"),
            LicenseEntry(R.drawable.ic_info, "JetBrains Mono", "JetBrains",
                "SIL Open Font License 1.1", "https://github.com/JetBrains/JetBrainsMono"),
            LicenseEntry(R.drawable.ic_settings, "Material Icons", "Google",
                "Apache License 2.0", "https://github.com/google/material-design-icons"),
            LicenseEntry(R.drawable.ic_play, "Efectos de sonido", "Escaque (generados por síntesis)",
                "CC0 1.0", "https://creativecommons.org/publicdomain/zero/1.0/"),
            LicenseEntry(R.drawable.ic_logo_small, "Logotipo de Escaque", "Escaque",
                "CC0 1.0", "https://creativecommons.org/publicdomain/zero/1.0/", tinted = false),
        )
        setContent {
            EscaqueTheme {
                LicensesScreen(entries, onBack = { finish() }) { url ->
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                }
            }
        }
    }
}

/** Pantalla con los créditos y licencias de los recursos. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LicensesScreen(entries: List<LicenseEntry>, onBack: () -> Unit, onOpen: (String) -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.licenses)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = stringResource(R.string.back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Text(stringResource(R.string.licenses_intro), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
            items(entries) { e ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth().clickable { onOpen(e.url) },
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painterResource(e.icon),
                            contentDescription = null,
                            modifier = Modifier.size(36.dp),
                            colorFilter = if (e.tinted) ColorFilter.tint(MaterialTheme.colorScheme.primary) else null,
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(e.title, style = MaterialTheme.typography.titleMedium)
                            Text(e.author, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(e.license, style = MaterialTheme.typography.labelMedium, color = LocalEscaqueColors.current.gold)
                        }
                    }
                }
            }
            item {
                Text(
                    stringResource(R.string.licenses_puzzles_note),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}
