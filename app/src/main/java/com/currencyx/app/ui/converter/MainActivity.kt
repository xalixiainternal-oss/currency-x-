package com.currencyx.app.ui.converter

import android.content.Intent
import android.os.Bundle
import android.view.inputmethod.EditorInfo
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import com.currencyx.app.databinding.ActivityMainBinding
import com.currencyx.app.domain.model.Currency
import com.currencyx.app.ui.auth.AuthActivity
import com.currencyx.app.ui.util.collectWhenStarted
import com.currencyx.app.ui.util.requestHighRefreshRate
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import dagger.hilt.android.AndroidEntryPoint
import java.math.BigDecimal
import java.text.NumberFormat

/** Layer 1: a perfectly ordinary currency converter. Only the trigger amount leads anywhere else. */
@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val viewModel: CurrencyViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestHighRefreshRate()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupDropdown(binding.fromInput, "USD")
        setupDropdown(binding.toInput, "IDR")

        binding.convertButton.setOnClickListener { submit() }
        binding.amountInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) { submit(); true } else false
        }
        binding.swapButton.setOnClickListener {
            val from = binding.fromInput.text.toString()
            binding.fromInput.setText(binding.toInput.text.toString(), false)
            binding.toInput.setText(from, false)
        }

        collectWhenStarted(viewModel.state) { render(it) }
        collectWhenStarted(viewModel.events) {
            startActivity(Intent(this, AuthActivity::class.java))
        }
    }

    private fun setupDropdown(view: MaterialAutoCompleteTextView, default: String) {
        view.setSimpleItems(Currency.codes)
        view.setText(default, false)
    }

    private fun submit() = viewModel.convert(
        binding.amountInput.text.toString(),
        binding.fromInput.text.toString(),
        binding.toInput.text.toString()
    )

    private fun render(state: ConverterState) {
        binding.progress.isVisible = state is ConverterState.Loading
        binding.resultCard.isVisible = state is ConverterState.Success
        binding.errorText.isVisible = state is ConverterState.Error
        when (state) {
            is ConverterState.Success -> {
                val r = state.result
                binding.resultText.text = "${format(r.amount)} ${r.from} = ${format(r.converted)} ${r.to}"
                binding.detailText.text = "1 ${r.from} = ${format(r.rate)} ${r.to} · rates of ${r.date}"
            }
            is ConverterState.Error -> binding.errorText.text = state.message
            else -> Unit
        }
    }

    private fun format(value: BigDecimal): String =
        NumberFormat.getInstance().apply {
            maximumFractionDigits = if (value.abs() < BigDecimal.ONE) 6 else 2
        }.format(value)
}
