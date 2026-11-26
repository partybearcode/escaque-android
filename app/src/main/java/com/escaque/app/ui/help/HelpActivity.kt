package com.escaque.app.ui.help

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.viewModels
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import com.escaque.app.R
import com.escaque.app.databinding.ActivityHelpBinding
import com.escaque.app.databinding.ItemFaqBinding
import com.escaque.app.databinding.ItemHelpStepBinding
import com.escaque.app.ui.base.BaseActivity
import com.escaque.app.ui.licenses.LicensesActivity

class HelpActivity : BaseActivity() {

    private lateinit var binding: ActivityHelpBinding
    private val vm: HelpViewModel by viewModels()
    private val views = mutableListOf<ItemFaqBinding>()

    /** Crea los pasos y las preguntas y escucha al ViewModel. */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityHelpBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.toolbar.setNavigationOnClickListener { finish() }

        listOf(R.string.help_step1, R.string.help_step2, R.string.help_step3).forEachIndexed { i, text ->
            val step = ItemHelpStepBinding.inflate(layoutInflater, binding.steps, true)
            step.number.text = (i + 1).toString()
            step.text.setText(text)
        }

        val texts = listOf(
            R.string.help_q1 to R.string.help_a1,
            R.string.help_q2 to R.string.help_a2,
            R.string.help_q3 to R.string.help_a3,
            R.string.help_q4 to R.string.help_a4,
            R.string.help_q5 to R.string.help_a5,
            R.string.help_q6 to R.string.help_a6,
        )
        texts.forEachIndexed { i, (q, a) ->
            val item = ItemFaqBinding.inflate(layoutInflater, binding.faq, true)
            item.question.setText(q)
            item.answer.setText(a)
            item.header.setOnClickListener { vm.toggle(i) }
            views += item
        }
        vm.setFaqs(texts.map { (q, a) -> Faq(getString(q), getString(a)) })

        binding.search.doAfterTextChanged { vm.search(it?.toString().orEmpty()) }
        binding.btnContact.setOnClickListener { contact() }
        binding.btnLicenses.setOnClickListener { startActivity(Intent(this, LicensesActivity::class.java)) }

        vm.state.collectWhileStarted { render(it) }
    }

    /** Muestra las preguntas que coinciden y despliega las abiertas. */
    private fun render(s: HelpState) {
        val visible = s.visible
        views.forEachIndexed { i, item ->
            item.root.isVisible = i in visible
            val open = s.isOpen(i)
            item.answer.isVisible = open
            item.expandIcon.rotation = if (open) 180f else 0f
            ViewCompat.setStateDescription(item.header, getString(if (open) R.string.help_expanded else R.string.help_collapsed))
        }
        binding.noResults.isVisible = visible.isEmpty()
        binding.stepsTitle.isVisible = !s.searching
        binding.stepsCard.isVisible = !s.searching
    }

    /** Abre el correo para escribir a soporte. */
    private fun contact() {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$SUPPORT_EMAIL"))
            .putExtra(Intent.EXTRA_SUBJECT, getString(R.string.help_contact_subject))
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            snack(binding.root, SUPPORT_EMAIL)
        }
    }

    private companion object {
        const val SUPPORT_EMAIL = "soporte@escaque.app"
    }
}
