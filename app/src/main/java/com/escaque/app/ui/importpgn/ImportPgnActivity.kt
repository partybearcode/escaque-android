package com.escaque.app.ui.importpgn

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.IntentCompat
import androidx.core.view.isVisible
import com.escaque.app.R
import com.escaque.app.databinding.ActivityImportPgnBinding
import com.escaque.app.ui.auth.LoginActivity
import com.escaque.app.ui.auth.Validators
import com.escaque.app.ui.base.BaseActivity
import com.escaque.app.ui.collections.CollectionDetailActivity
import com.escaque.app.ui.common.message
import com.escaque.chess.PgnImport
import java.text.NumberFormat

class ImportPgnActivity : BaseActivity() {

    private lateinit var binding: ActivityImportPgnBinding
    private val vm: ImportPgnViewModel by viewModels { ImportPgnViewModel.Factory }
    private val numbers = NumberFormat.getIntegerInstance()

    private val pickFile = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.open(uri)
    }

    /** Prepara la pantalla y abre el fichero si llega desde otra app. */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityImportPgnBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.toolbar.setNavigationOnClickListener { finish() }

        binding.btnPick.setOnClickListener {
            pickFile.launch(arrayOf("application/x-chess-pgn", "application/vnd.chess-pgn", "text/plain", "*/*"))
        }
        binding.btnImport.setOnClickListener {
            vm.import(
                binding.inputName.text?.toString().orEmpty(),
                binding.inputDescription.text?.toString().orEmpty(),
            )
        }

        if (savedInstanceState == null) {
            val uri = when (intent.action) {
                Intent.ACTION_VIEW -> intent.data
                Intent.ACTION_SEND -> IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                else -> null
            }
            if (uri != null) vm.open(uri)
        }

        vm.state.collectWhileStarted { render(it) }
        vm.created.collectWhileStarted { id ->
            startActivity(CollectionDetailActivity.intent(this, id))
            finish()
        }
    }

    /** Pinta el fichero, el resumen, el formulario y los errores. */
    private fun render(s: ImportState) {
        if (s.needsAccount) {
            binding.serverError.isVisible = true
            binding.serverError.setText(R.string.import_need_account)
            binding.btnImport.setText(R.string.need_account_login)
            binding.btnImport.isEnabled = true
            binding.btnImport.setOnClickListener { startActivity(Intent(this, LoginActivity::class.java)) }
            binding.btnPick.isEnabled = false
            return
        }

        binding.reading.isVisible = s.reading
        binding.btnPick.isEnabled = !s.reading && !s.uploading
        binding.btnPick.setText(if (s.fileName == null) R.string.import_pick else R.string.import_pick_other)
        binding.fileName.text = s.fileName ?: getString(R.string.import_no_file)
        binding.fileError.isVisible = s.fileError != null
        binding.fileError.text = s.fileError?.let { getString(R.string.import_read_error, it) }

        val r = s.result
        binding.summary.isVisible = r != null
        if (r != null) {
            binding.statPuzzles.text = numbers.format(r.puzzles.size)
            binding.statGames.text = numbers.format(r.games)
            binding.statSkipped.text = numbers.format(r.games - r.puzzles.size)
            binding.skippedDetail.text = getString(R.string.import_skipped_detail, r.duplicates, r.withoutFen, r.invalid)
            binding.limitWarning.isVisible = r.puzzles.isEmpty() || r.puzzles.size > PgnImport.MAX_PUZZLES
            binding.limitWarning.text = if (r.puzzles.isEmpty()) getString(R.string.import_nothing)
            else getString(R.string.import_limit, r.puzzles.size, PgnImport.MAX_PUZZLES)
            binding.form.isVisible = r.puzzles.isNotEmpty()
            if (binding.inputName.text.isNullOrEmpty() && s.fileName != null) {
                binding.inputName.setText(s.fileName.substringBeforeLast('.').replace('_', ' ').take(Validators.NAME_MAX))
            }
        }
        binding.layoutName.error = if (s.nameError) getString(R.string.error_name) else null
        binding.destinationNote.setText(if (s.toServer) R.string.import_to_server else R.string.import_to_device)

        val count = minOf(r?.puzzles?.size ?: 0, PgnImport.MAX_PUZZLES)
        binding.btnImport.isEnabled = count > 0 && !s.uploading && !s.reading
        binding.btnImport.text = if (count > 0) getString(R.string.import_button_count, count) else getString(R.string.import_button)
        binding.uploading.isVisible = s.uploading
        binding.serverError.isVisible = s.error != null
        binding.serverError.text = s.error?.message(this)
    }
}
