package com.escaque.app.ui.collections

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.OnBackPressedCallback
import androidx.activity.viewModels
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import com.escaque.api.ApiClient
import com.escaque.api.dto.ColeccionDto
import com.escaque.app.R
import com.escaque.app.databinding.ActivityCollectionFormBinding
import com.escaque.app.ui.base.BaseActivity
import com.escaque.app.ui.common.message
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class CollectionFormActivity : BaseActivity() {

    private lateinit var binding: ActivityCollectionFormBinding
    private val vm: CollectionFormViewModel by viewModels { CollectionFormViewModel.Factory }

    /** Prepara el formulario y lo rellena si se está editando. */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCollectionFormBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val existing = intent.getStringExtra(EXTRA_COLLECTION)?.let { ApiClient.json.decodeFromString(ColeccionDto.serializer(), it) }
        if (savedInstanceState == null) {
            vm.start(existing)
            existing?.let {
                binding.inputName.setText(it.nombre)
                binding.inputDescription.setText(it.descripcion)
                binding.inputCover.setText(it.imagenUrl)
                binding.switchPublic.isChecked = it.publica
            }
        }
        binding.toolbar.setTitle(if (existing != null) R.string.form_edit_title else R.string.form_new_title)
        binding.toolbar.setNavigationOnClickListener { leave() }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            /** Pregunta antes de salir si hay cambios. */
            override fun handleOnBackPressed() = leave()
        })

        listOf(binding.inputName, binding.inputDescription, binding.inputCover).forEach { it.doAfterTextChanged { send() } }
        binding.switchPublic.setOnCheckedChangeListener { _, _ -> send() }
        binding.btnCancel.setOnClickListener { leave() }
        binding.btnSave.setOnClickListener { vm.save() }

        vm.state.collectWhileStarted { render(it) }
        vm.saved.collectWhileStarted { finishSaved(it) }
    }

    /** Envía al ViewModel lo que hay escrito. */
    private fun send() = vm.update(
        CollectionForm(
            name = binding.inputName.text.toString(),
            description = binding.inputDescription.text.toString(),
            cover = binding.inputCover.text.toString(),
            public = binding.switchPublic.isChecked,
        ),
    )

    /** Pinta los errores y el estado de guardado. */
    private fun render(s: FormState) {
        val e = s.errors
        val show = s.showErrors
        val nameError = show && e.name
        binding.layoutName.helperText = if (nameError) null else getString(R.string.field_name_counter, s.form.name.length)
        binding.layoutName.error = if (nameError) getString(R.string.error_name) else null
        binding.layoutDescription.error = if (e.description) getString(R.string.error_description) else null
        binding.layoutCover.error = if (show && e.cover) getString(R.string.error_cover) else null

        binding.alert.isVisible = show && e.count > 0 || s.serverError != null
        binding.alertTitle.text = getString(R.string.form_errors_title, maxOf(e.count, 1))
        binding.alertText.text = s.serverError?.message(this) ?: getString(R.string.form_errors_detail)

        binding.btnSave.isEnabled = !s.saving
        binding.progress.isVisible = s.saving
    }

    /** Cierra el formulario y devuelve la colección guardada. */
    private fun finishSaved(saved: FormSaved) {
        val data = Intent().putExtra(MyCollectionsActivity.EXTRA_NAME, saved.collection.nombre)
        if (saved.edited) data.putExtra(CollectionDetailActivity.EXTRA_EDITED, true)
        else data.putExtra(MyCollectionsActivity.EXTRA_CREATED_ID, saved.collection.id)
        setResult(RESULT_OK, data)
        finish()
    }

    /** Sale del formulario, preguntando antes si hay cambios sin guardar. */
    private fun leave() {
        if (!vm.isDirty) {
            finish()
            return
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.form_discard_title)
            .setMessage(R.string.form_discard_text)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.form_discard) { _, _ -> finish() }
            .show()
    }

    companion object {
        private const val EXTRA_COLLECTION = "coleccion"

        /** Intent para crear una colección. */
        fun newIntent(context: Context) = Intent(context, CollectionFormActivity::class.java)

        /** Intent para editar una colección. */
        fun editIntent(context: Context, c: ColeccionDto): Intent = newIntent(context)
            .putExtra(EXTRA_COLLECTION, ApiClient.json.encodeToString(ColeccionDto.serializer(), c))
    }
}
