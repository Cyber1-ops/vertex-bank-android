package com.vertexbank.app.ui.beneficiaries

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.vertexbank.app.data.SessionManager
import com.vertexbank.app.data.local.entity.BeneficiaryEntity
import com.vertexbank.app.data.repository.BeneficiaryRepository
import com.vertexbank.app.ui.common.BaseViewModel
import com.vertexbank.app.util.Event
import com.vertexbank.app.util.Outcome
import com.vertexbank.app.util.Validators
import kotlinx.coroutines.launch

/** List screen: Read + Delete (with undo). */
class BeneficiariesViewModel(
    private val session: SessionManager,
    private val repository: BeneficiaryRepository
) : BaseViewModel() {

    val beneficiaries: LiveData<List<BeneficiaryEntity>> = repository.observeBeneficiaries(session.userId)

    /** Emits the deleted item so the screen can offer "Undo". */
    private val _deleted = MutableLiveData<Event<BeneficiaryEntity>>()
    val deleted: LiveData<Event<BeneficiaryEntity>> = _deleted

    fun delete(b: BeneficiaryEntity) {
        viewModelScope.launch {
            when (val r = repository.delete(session.userId, b)) {
                is Outcome.Success -> _deleted.value = Event(b)
                is Outcome.Error -> showMessage(r.message)
            }
        }
    }

    fun undoDelete(b: BeneficiaryEntity) {
        viewModelScope.launch { handle(repository.restore(session.userId, b)) }
    }
}

/** Add / edit screen: Create + Update (+ Delete). */
class BeneficiaryEditViewModel(
    state: SavedStateHandle,
    private val session: SessionManager,
    private val repository: BeneficiaryRepository
) : BaseViewModel() {

    val beneficiaryId: Long = state.get<Long>("beneficiaryId") ?: 0L
    val isEdit: Boolean get() = beneficiaryId > 0

    private val _existing = MutableLiveData<BeneficiaryEntity?>()
    val existing: LiveData<BeneficiaryEntity?> = _existing

    private val _saved = MutableLiveData<Event<Unit>>()
    val saved: LiveData<Event<Unit>> = _saved

    init {
        if (isEdit) viewModelScope.launch { _existing.value = repository.getBeneficiary(beneficiaryId) }
    }

    fun save(name: String, accountNumber: String, bank: String) {
        val valid = validate(
            F_NAME to Validators.fullName(name),
            F_ACCOUNT to Validators.accountNumber(accountNumber),
            F_BANK to Validators.required(bank)
        )
        if (!valid || loading.value == true) return
        launchWithLoading {
            val r = repository.save(session.userId, beneficiaryId, name.trim(), accountNumber.trim(), bank.trim())
            if (handle(r)) _saved.value = Event(Unit)
        }
    }

    fun delete() {
        val b = _existing.value ?: return
        launchWithLoading {
            if (handle(repository.delete(session.userId, b))) _saved.value = Event(Unit)
        }
    }

    companion object {
        const val F_NAME = "name"
        const val F_ACCOUNT = "account"
        const val F_BANK = "bank"
    }
}
