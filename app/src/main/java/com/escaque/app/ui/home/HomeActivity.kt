package com.escaque.app.ui.home

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.viewModels
import androidx.core.view.isVisible
import com.escaque.api.dto.ColeccionDto
import com.escaque.api.dto.UsuarioDto
import com.escaque.app.R
import com.escaque.app.databinding.ActivityHomeBinding
import com.escaque.app.databinding.ItemCollectionBinding
import com.escaque.app.ui.auth.RegisterActivity
import com.escaque.app.ui.base.BaseActivity
import com.escaque.app.ui.board.BoardTheme
import com.escaque.app.ui.collections.CollectionDetailActivity
import com.escaque.app.ui.common.ChessUi
import com.escaque.app.ui.common.CollectionRow
import com.escaque.app.ui.common.CollectionViews
import com.escaque.app.ui.common.Labels
import com.escaque.app.ui.finales.FinalesActivity
import com.escaque.app.ui.importpgn.ImportPgnActivity
import com.escaque.app.ui.play.PlayActivity
import com.escaque.app.ui.puzzle.PuzzleActivity
import com.escaque.app.ui.settings.SettingsActivity
import com.escaque.chess.Puzzle
import com.escaque.chess.Side
import java.text.NumberFormat

class HomeActivity : BaseActivity() {

    private lateinit var binding: ActivityHomeBinding
    private val vm: HomeViewModel by viewModels { HomeViewModel.Factory }

    /** Prepara las tarjetas del Inicio y la navegación. */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityHomeBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setupBottomNav(binding.bottomNav.root, R.id.nav_home)

        binding.toolbar.setOnMenuItemClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
            true
        }
        binding.dailyBoard.interactive = false
        binding.dailyBoard.showCoordinates = false
        binding.btnGuestRegister.setOnClickListener { startActivity(Intent(this, RegisterActivity::class.java)) }
        binding.cardFinales.setOnClickListener { startActivity(Intent(this, FinalesActivity::class.java)) }
        binding.cardPlay.setOnClickListener { startActivity(Intent(this, PlayActivity::class.java)) }
        binding.cardImport.setOnClickListener { startActivity(Intent(this, ImportPgnActivity::class.java)) }
        binding.seeAllContinue.setOnClickListener { openTopLevel(this, R.id.nav_collections) }
        binding.seeAllForYou.setOnClickListener { openTopLevel(this, R.id.nav_explore) }

        vm.state.collectWhileStarted(::render)
        vm.pendingSent.collectWhileStarted { snack(binding.root, getString(R.string.pending_sent, it)) }
    }

    /** Recarga los datos cada vez que se vuelve al Inicio. */
    override fun onResume() {
        super.onResume()
        binding.bottomNav.root.selectedItemId = R.id.nav_home
        vm.load()
    }

    /** Pinta el estado completo del Inicio. */
    private fun render(s: HomeState) {
        renderUser(s.user)
        binding.guestBanner.isVisible = s.user == null
        binding.offlineBanner.isVisible = s.offline
        s.daily?.let { renderDaily(it, s.board.theme) }
        renderCard(s.continueWith, binding.continueHeader, binding.continueCard, s.board.theme)
        renderCard(s.forYou, binding.forYouHeader, binding.forYouCard, s.board.theme)
        binding.finalesSub.text = getString(R.string.progress_x_of_y, s.localSolved, s.localTotal)
    }

    /** Pinta el saludo, el nivel y las estadísticas del usuario. */
    private fun renderUser(user: UsuarioDto?) {
        binding.statsCard.isVisible = user != null
        binding.levelBadge.isVisible = user != null
        if (user == null) {
            binding.greeting.setText(R.string.home_hello_guest)
            return
        }
        binding.greeting.text = getString(R.string.home_hello, user.nombreUsuario)
        Labels.badge(binding.levelBadge, getString(R.string.level_badge, user.nivel, Labels.levelName(this, user.nivel)), R.color.gold)
        binding.statStreak.text = getString(R.string.streak_days, user.rachaActual)
        binding.statRating.text = NumberFormat.getIntegerInstance().format(user.rating)
        binding.statXp.text = getString(R.string.xp_progress, user.xpEnNivel, UsuarioDto.XP_POR_NIVEL)
        binding.statXpLabel.text = getString(R.string.xp_next_level, user.nivel + 1)
    }

    /** Pinta la tarjeta del estudio del día. */
    private fun renderDaily(daily: Puzzle, theme: BoardTheme) {
        binding.dailyBoard.theme = theme
        binding.dailyBoard.flipped = daily.player == Side.BLACK
        binding.dailyBoard.setPosition(daily.start)
        binding.dailyTitle.text = ChessUi.goalText(this, daily)
        binding.dailyMeta.text = getString(R.string.difficulty_of_ten, daily.difficulty)
        val open = View.OnClickListener { startActivity(PuzzleActivity.local(this, daily.id)) }
        binding.btnDaily.setOnClickListener(open)
        binding.cardDaily.setOnClickListener(open)
    }

    /** Muestra u oculta una tarjeta de colección con su cabecera. */
    private fun renderCard(c: ColeccionDto?, header: View, card: ItemCollectionBinding, theme: BoardTheme) {
        header.isVisible = c != null
        card.root.isVisible = c != null
        if (c != null) CollectionViews.bind(card, CollectionRow.Item(c), theme) { startActivity(CollectionDetailActivity.intent(this, c.id)) }
    }
}
