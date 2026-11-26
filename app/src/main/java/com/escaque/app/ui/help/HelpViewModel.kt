package com.escaque.app.ui.help

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.text.Normalizer

data class Faq(val question: String, val answer: String)

data class HelpState(
    val faqs: List<Faq> = emptyList(),
    val query: String = "",
    val expanded: Set<Int> = emptySet(),
) {
    val searching: Boolean get() = query.isNotBlank()

    val visible: Set<Int>
        get() {
            val q = normalize(query.trim())
            return faqs.indices.filter { i ->
                q.isEmpty() || normalize(faqs[i].question).contains(q) || normalize(faqs[i].answer).contains(q)
            }.toSet()
        }

    /** Indica si una pregunta debe verse desplegada. */
    fun isOpen(index: Int): Boolean = if (searching) index in visible else index in expanded

    private companion object {
        /** Pasa a minúsculas y quita las tildes para comparar. */
        fun normalize(text: String): String =
            Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}"), "")
    }
}

class HelpViewModel : ViewModel() {

    private val _state = MutableStateFlow(HelpState())
    val state: StateFlow<HelpState> = _state.asStateFlow()

    /** Recibe las preguntas frecuentes ya traducidas. */
    fun setFaqs(faqs: List<Faq>) = _state.update { if (it.faqs.isEmpty()) it.copy(faqs = faqs) else it }

    /** Filtra las preguntas por el texto buscado. */
    fun search(query: String) = _state.update { it.copy(query = query) }

    /** Despliega o pliega una pregunta. */
    fun toggle(index: Int) = _state.update {
        it.copy(expanded = if (index in it.expanded) it.expanded - index else it.expanded + index)
    }
}
