package com.escaque.app.ui.profile

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.escaque.api.dto.EstadisticasDto
import com.escaque.api.dto.LogroDto
import com.escaque.api.dto.UsuarioDto
import com.escaque.app.R
import com.escaque.app.ui.account.AccountActivity
import com.escaque.app.ui.auth.LoginActivity
import com.escaque.app.ui.auth.RegisterActivity
import com.escaque.app.ui.auth.WelcomeActivity
import com.escaque.app.ui.base.BaseActivity
import com.escaque.app.ui.common.Labels
import com.escaque.app.ui.compose.EscaqueTheme
import com.escaque.app.ui.compose.LocalEscaqueColors
import com.escaque.app.ui.settings.SettingsActivity

class ProfileActivity : BaseActivity() {

    private val viewModel: ProfileViewModel by viewModels { ProfileViewModel.Factory }

    /** Dibuja la pantalla en Compose y escucha al ViewModel. */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        viewModel.loggedOut.collectWhileStarted { startActivity(clearTask(this, WelcomeActivity::class.java)) }
        setContent {
            EscaqueTheme {
                val state by viewModel.state.collectAsStateWithLifecycle()
                ProfileScreen(
                    state = state,
                    onNavigate = { openTopLevel(this, it) },
                    onSettings = { startActivity(Intent(this, SettingsActivity::class.java)) },
                    onAccount = { startActivity(Intent(this, AccountActivity::class.java)) },
                    onLogin = { startActivity(Intent(this, LoginActivity::class.java)) },
                    onRegister = { startActivity(Intent(this, RegisterActivity::class.java)) },
                    onLogout = viewModel::logout,
                )
            }
        }
    }

    /** Recarga los datos al volver a la pantalla. */
    override fun onResume() {
        super.onResume()
        viewModel.load()
    }
}

/** Pantalla de perfil con cabecera, estadísticas, gráfica, logros y botones de cuenta. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    state: ProfileState,
    onNavigate: (Int) -> Unit,
    onSettings: () -> Unit,
    onAccount: () -> Unit,
    onLogin: () -> Unit,
    onRegister: () -> Unit,
    onLogout: () -> Unit,
) {
    var confirmLogout by remember { mutableStateOf(false) }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.profile_title)) },
                actions = {
                    IconButton(onClick = onSettings) {
                        Icon(painterResource(R.drawable.ic_settings), contentDescription = stringResource(R.string.settings))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        bottomBar = { BottomBar(onNavigate) },
    ) { padding ->
        val user = state.user
        if (user == null) {
            GuestProfile(Modifier.padding(padding), onLogin, onRegister)
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (state.offline) item { OfflineNote() }
                item { Header(user) }
                item { StatsGrid(user, state.stats) }
                item { RatingChart(state.stats) }
                item {
                    Text(
                        stringResource(R.string.profile_achievements),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.semantics { heading() },
                    )
                }
                if (state.achievements.isEmpty()) {
                    item {
                        Text(
                            stringResource(R.string.profile_achievements_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                items(state.achievements, key = { it.id }) { AchievementRow(it) }
                item {
                    OutlinedButton(
                        onClick = onAccount,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                    ) {
                        Icon(painterResource(R.drawable.ic_person), contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.profile_edit_account))
                    }
                }
                item {
                    OutlinedButton(
                        onClick = { confirmLogout = true },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) {
                        Icon(painterResource(R.drawable.ic_logout), contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.profile_logout))
                    }
                }
            }
        }
    }
    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            text = { Text(stringResource(R.string.profile_logout_confirm)) },
            confirmButton = {
                TextButton(onClick = { confirmLogout = false; onLogout() }) { Text(stringResource(R.string.profile_logout)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmLogout = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

/** Barra inferior igual que la de las pantallas XML. */
@Composable
private fun BottomBar(onNavigate: (Int) -> Unit) {
    val items = listOf(
        Triple(R.id.nav_home, R.drawable.ic_home, R.string.nav_home),
        Triple(R.id.nav_explore, R.drawable.ic_search, R.string.nav_explore),
        Triple(R.id.nav_collections, R.drawable.ic_library, R.string.nav_collections),
        Triple(R.id.nav_profile, R.drawable.ic_person, R.string.nav_profile),
    )
    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        items.forEach { (id, icon, label) ->
            NavigationBarItem(
                selected = id == R.id.nav_profile,
                onClick = { if (id != R.id.nav_profile) onNavigate(id) },
                icon = { Icon(painterResource(icon), contentDescription = null) },
                label = { Text(stringResource(label)) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onSurface,
                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurface,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurface,
                ),
            )
        }
    }
}

/** Aviso para invitados con botones para entrar o crear cuenta. */
@Composable
private fun GuestProfile(modifier: Modifier, onLogin: () -> Unit, onRegister: () -> Unit) {
    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            painterResource(R.drawable.ic_person),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(64.dp),
        )
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.profile_guest_title), style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.profile_guest_text),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onRegister, modifier = Modifier.fillMaxWidth().height(48.dp)) {
            Text(stringResource(R.string.need_account_register))
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onLogin, modifier = Modifier.fillMaxWidth().height(48.dp)) {
            Text(stringResource(R.string.need_account_login))
        }
    }
}

/** Aviso de que los datos son los últimos guardados. */
@Composable
private fun OfflineNote() {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(LocalEscaqueColors.current.infoSoft)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ic_cloud_off), contentDescription = null, tint = LocalEscaqueColors.current.info)
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.profile_offline), style = MaterialTheme.typography.bodySmall)
    }
}

/** Cabecera con iniciales, nombre, nivel y barra de experiencia. */
@Composable
private fun Header(user: UsuarioDto) {
    val context = LocalContext.current
    val levelName = Labels.levelName(context, user.nivel)
    val avatarDesc = stringResource(R.string.profile_avatar_desc, user.nombreUsuario)
    ProfileCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .semantics { contentDescription = avatarDesc },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    initials(user.nombreUsuario),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(user.nombreUsuario, style = MaterialTheme.typography.titleLarge)
                Text(
                    stringResource(R.string.profile_next_level, user.nivel, levelName),
                    style = MaterialTheme.typography.labelLarge,
                    color = LocalEscaqueColors.current.gold,
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        LinearProgressIndicator(
            progress = { user.xpEnNivel / UsuarioDto.XP_POR_NIVEL.toFloat() },
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            strokeCap = StrokeCap.Round,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(R.string.profile_xp, user.xpEnNivel, UsuarioDto.XP_POR_NIVEL),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Rejilla con rating, resueltos, racha y acierto. */
@Composable
private fun StatsGrid(user: UsuarioDto, stats: EstadisticasDto?) {
    val rating = stats?.rating ?: user.rating
    val streak = stats?.rachaActual ?: user.rachaActual
    val record = stats?.rachaMaxima ?: user.rachaMaxima
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(
                stringResource(R.string.rating_label), rating.toString(), null, Modifier.weight(1f),
            )
            StatTile(
                stringResource(R.string.profile_solved),
                (stats?.resueltos ?: 0).toString(),
                (stats?.intentos ?: 0).let { pluralStringResource(R.plurals.profile_of_attempts, it, it) },
                Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(
                stringResource(R.string.profile_streak),
                pluralStringResource(R.plurals.streak_days, streak, streak),
                pluralStringResource(R.plurals.profile_record, record, record),
                Modifier.weight(1f),
            )
            StatTile(
                stringResource(R.string.profile_accuracy), "${stats?.porcentajeAcierto ?: 0} %", null, Modifier.weight(1f),
            )
        }
    }
}

/** Tarjeta con un dato del perfil. */
@Composable
private fun StatTile(label: String, value: String, detail: String?, modifier: Modifier) {
    ProfileCard(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.headlineSmall)
        if (detail != null) {
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Gráfica del historial de rating dibujada con Canvas. */
@Composable
private fun RatingChart(stats: EstadisticasDto?) {
    val points = stats?.historialRating.orEmpty().map { it.rating }
    ProfileCard {
        Text(
            stringResource(R.string.profile_rating_chart),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(12.dp))
        if (points.size < 2) {
            Text(
                stringResource(R.string.profile_chart_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@ProfileCard
        }
        val line = MaterialTheme.colorScheme.primary
        val grid = LocalEscaqueColors.current.divider
        val description = stringResource(R.string.profile_rating_chart_desc, points.first(), points.last())
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(140.dp)
                .semantics { contentDescription = description },
        ) {
            val min = points.min()
            val max = points.max()
            val range = (max - min).coerceAtLeast(1)
            val stepX = size.width / (points.size - 1)
            /** Altura en la gráfica de un valor de rating. */
            fun y(r: Int) = size.height - (r - min).toFloat() / range * size.height
            for (i in 0..2) {
                val gy = size.height * i / 2
                drawLine(grid, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1.dp.toPx())
            }
            val path = Path()
            points.forEachIndexed { i, r ->
                if (i == 0) path.moveTo(0f, y(r)) else path.lineTo(i * stepX, y(r))
            }
            drawPath(path, line, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
            drawCircle(line, radius = 5.dp.toPx(), center = Offset(size.width, y(points.last())))
        }
        Spacer(Modifier.height(8.dp))
        Row {
            Text(points.first().toString(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
            Text(
                points.last().toString(),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

/** Fila de un logro conseguido. */
@Composable
private fun AchievementRow(logro: LogroDto) {
    ProfileCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(LocalEscaqueColors.current.goldSoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(R.drawable.ic_trophy), contentDescription = null, tint = LocalEscaqueColors.current.gold)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(logro.nombre, style = MaterialTheme.typography.titleMedium)
                logro.descripcion?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                logro.conseguidoEn?.let {
                    Text(
                        stringResource(R.string.profile_achievement_date, shortDate(it)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                stringResource(R.string.profile_achievement_xp, logro.xpRecompensa),
                style = MaterialTheme.typography.labelLarge,
                color = LocalEscaqueColors.current.gold,
            )
        }
    }
}

/** Tarjeta redondeada que usan todas las secciones. */
@Composable
private fun ProfileCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(16.dp)) { content() }
    }
}

/** Devuelve las iniciales del nombre de usuario. */
private fun initials(name: String): String {
    val words = name.split('_', ' ', '.').filter { it.isNotBlank() }
    val letters = if (words.size >= 2) "${words[0][0]}${words[1][0]}" else name.take(2)
    return letters.uppercase()
}

/** Convierte una fecha ISO en día/mes/año. */
private fun shortDate(iso: String): String {
    val parts = iso.take(10).split('-')
    return if (parts.size == 3) "${parts[2]}/${parts[1]}/${parts[0]}" else iso
}

