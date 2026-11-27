package com.vertexbank.app.ui.accounts

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.google.android.material.datepicker.CalendarConstraints
import com.google.android.material.datepicker.DateValidatorPointBackward
import com.google.android.material.datepicker.MaterialDatePicker
import com.vertexbank.app.R
import com.vertexbank.app.databinding.FragmentOpenAccountBinding
import com.vertexbank.app.ui.common.AppViewModelFactory
import com.vertexbank.app.ui.common.bindFieldErrors
import com.vertexbank.app.ui.common.bindItems
import com.vertexbank.app.ui.common.bindMessages
import com.vertexbank.app.ui.common.value
import com.vertexbank.app.util.BankOptions
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class OpenAccountFragment : Fragment() {

    private var _binding: FragmentOpenAccountBinding? = null
    private val binding get() = _binding!!

    private val viewModel: OpenAccountViewModel by viewModels { AppViewModelFactory }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentOpenAccountBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        bindMessages(viewModel)
        bindFieldErrors(
            viewModel, mapOf(
                OpenAccountViewModel.F_TYPE to binding.tilType,
                OpenAccountViewModel.F_CURRENCY to binding.tilCurrency,
                OpenAccountViewModel.F_DEPOSIT to binding.tilDeposit,
                OpenAccountViewModel.F_NAME to binding.tilName,
                OpenAccountViewModel.F_PHONE to binding.tilPhone,
                OpenAccountViewModel.F_DOB to binding.tilDob,
                OpenAccountViewModel.F_NATIONALITY to binding.tilNationality,
                OpenAccountViewModel.F_ID to binding.tilId,
                OpenAccountViewModel.F_ADDRESS to binding.tilAddress,
                OpenAccountViewModel.F_INCOME to binding.tilIncome
            )
        )

        val typeLabels = BankOptions.accountTypeLabels()
        binding.ddType.bindItems(typeLabels) { viewModel.typeIndex = it }
        binding.ddCurrency.bindItems(BankOptions.CURRENCIES) { viewModel.currencyIndex = it }

        if (savedInstanceState == null) {
            binding.ddType.setText(typeLabels[viewModel.typeIndex], false)
            binding.ddCurrency.setText(BankOptions.CURRENCIES[viewModel.currencyIndex], false)
            // Pre-fill with known customer data (only once, not after rotation).
            viewModel.user.observe(viewLifecycleOwner) { user ->
                if (user != null && binding.etName.text.isNullOrEmpty()) {
                    binding.etName.setText(user.fullName)
                    binding.etPhone.setText(user.phone.orEmpty())
                    binding.etNationality.setText(user.nationality.orEmpty())
                    binding.etId.setText(user.idNumber.orEmpty())
                    binding.etPassport.setText(user.passportNumber.orEmpty())
                    binding.etAddress.setText(user.address.orEmpty())
                    user.monthlyIncome?.let { binding.etIncome.setText(it.toBigDecimal().toPlainString()) }
                    if (viewModel.dob.isEmpty() && !user.dob.isNullOrBlank()) {
                        viewModel.dob = user.dob
                        binding.etDob.setText(user.dob)
                    }
                }
            }
        }

        binding.etDob.setOnClickListener { showDatePicker() }
        binding.tilDob.setStartIconOnClickListener { showDatePicker() }
        // Re-attach the listener if the picker survived a rotation.
        @Suppress("UNCHECKED_CAST")
        (childFragmentManager.findFragmentByTag(DOB_PICKER) as? MaterialDatePicker<Long>)?.let { attach(it) }

        binding.btnSubmit.setOnClickListener {
            viewModel.submit(
                initialDeposit = binding.tilDeposit.value,
                fullName = binding.tilName.value,
                phone = binding.tilPhone.value,
                nationality = binding.tilNationality.value,
                passport = binding.tilPassport.value,
                idNumber = binding.tilId.value,
                address = binding.tilAddress.value,
                income = binding.tilIncome.value,
                accepted = binding.cbConfirm.isChecked
            )
        }

        viewModel.loading.observe(viewLifecycleOwner) { loading ->
            binding.progress.visibility = if (loading) View.VISIBLE else View.INVISIBLE
            binding.btnSubmit.isEnabled = !loading
        }
        viewModel.opened.observe(viewLifecycleOwner) { event ->
            event.getIfNotHandled()?.let { findNavController().navigateUp() }
        }
    }

    private fun showDatePicker() {
        if (childFragmentManager.findFragmentByTag(DOB_PICKER) != null) return
        val constraints = CalendarConstraints.Builder()
            .setValidator(DateValidatorPointBackward.now())
            .build()
        val picker = MaterialDatePicker.Builder.datePicker()
            .setTitleText(R.string.hint_dob)
            .setCalendarConstraints(constraints)
            .setSelection(MaterialDatePicker.todayInUtcMilliseconds() - 25L * 365 * 24 * 60 * 60 * 1000)
            .build()
        attach(picker)
        picker.show(childFragmentManager, DOB_PICKER)
    }

    private fun attach(picker: MaterialDatePicker<Long>) {
        picker.addOnPositiveButtonClickListener { millis ->
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
            val date = fmt.format(Date(millis))
            viewModel.dob = date
            viewModel.clearError(OpenAccountViewModel.F_DOB)
            _binding?.etDob?.setText(date)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val DOB_PICKER = "dob_picker"
    }
}
