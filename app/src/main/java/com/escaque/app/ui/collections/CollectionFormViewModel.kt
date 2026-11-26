package com.escaque.app.ui.collections

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.escaque.api.ApiError
import com.escaque.api.ApiResult
import com.escaque.api.dto.ColeccionDto
import com.escaque.api.dto.ColeccionRequest
import com.escaque.app.data.CollectionRepository
import com.escaque.app.ui.auth.Validators
import com.escaque.app.ui.base.factory
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CollectionForm(
    val name: String = "",
    val description: String = "",
    val cover: String = "",
    val public: Boolean = false,
)

data class FormErrors(val name: Boolean = false, val description: Boolean = false, val cover: Boolean = false) {
    val count: Int get() = listOf(name, description, cover).count { it }
}

data class FormState(
    val form: CollectionForm = CollectionForm(),
    val errors: FormErrors = FormErrors(),
    val showErrors: Boolean = false,
    val saving: Boolean = false,
    val serverError: ApiError? = null,
)

data class FormSaved(val collection: ColeccionDto, val edited: Boolean)

class CollectionFormViewModel(private val collections: CollectionRepository) : ViewModel() {

    private val _state = MutableStateFlow(FormState())
    val state: StateFlow<FormState> = _state.asStateFlow()

    private val _saved = Channel<FormSaved>(Channel.BUFFERED)
    val saved = _saved.receiveAsFlow()

    private var editingId: Long? = null
    private var initial = CollectionForm()

    val isDirty: Boolean get() = _state.value.form != initial

    /** Rellena el formulario con la colección que se va a editar. */
    fun start(existing: ColeccionDto?) {
        if (editingId != null || existing == null) return
        editingId = existing.id
        initial = CollectionForm(existing.nombre, existing.descripcion.orEmpty(), existing.imagenUrl.orEmpty(), existing.publica)
        update(initial)
    }

    /** Guarda lo escrito y vuelve a validar. */
    fun update(form: CollectionForm) = _state.update { it.copy(form = form, errors = validate(form), serverError = null) }

    /** Crea o modifica la colección si el formulario es válido. */
    fun save() {
        val s = _state.value
        val errors = validate(s.form)
        _state.update { it.copy(showErrors = true, errors = errors) }
        if (errors.count > 0 || s.saving) return
        val request = ColeccionRequest(
            nombre = s.form.name.trim(),
            descripcion = s.form.description.trim().ifEmpty { null },
            imagenUrl = s.form.cover.trim().ifEmpty { null },
            publica = s.form.public,
        )
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            val id = editingId
            when (val r = if (id == null) collections.create(request) else collections.update(id, request)) {
                is ApiResult.Ok -> {
                    initial = s.form
                    _state.update { it.copy(saving = false) }
                    _saved.send(FormSaved(r.value, edited = id != null))
                }
                is ApiResult.Fail -> showServerError(r.error)
            }
        }
    }

    /** Marca en su campo los errores que devuelve el servidor. */
    private fun showServerError(error: ApiError) {
        val fields = (error as? ApiError.Validation)?.fields.orEmpty()
        _state.update { st ->
            st.copy(
                saving = false,
                serverError = error,
                errors = st.errors.copy(
                    name = st.errors.name || "nombre" in fields,
                    description = st.errors.description || "descripcion" in fields,
                    cover = st.errors.cover || "imagenUrl" in fields,
                ),
            )
        }
    }

    /** Comprueba cada campo del formulario. */
    private fun validate(f: CollectionForm) = FormErrors(
        name = !Validators.collectionName(f.name),
        description = !Validators.description(f.description),
        cover = !Validators.coverUrl(f.cover),
    )

    companion object {
        val Factory = factory { c, _ -> CollectionFormViewModel(c.collections) }
    }
}
