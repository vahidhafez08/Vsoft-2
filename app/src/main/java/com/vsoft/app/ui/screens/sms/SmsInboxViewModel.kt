package com.vsoft.app.ui.screens.sms

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vsoft.app.data.model.AccountEntity
import com.vsoft.app.data.model.SmsInboxEntity
import com.vsoft.app.data.repository.FinanceRepository
import com.vsoft.app.data.repository.SmsInboxRepository
import com.vsoft.app.util.UiEvents
import com.vsoft.app.util.safeLaunch
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class SmsInboxUiState(
    val pending: List<SmsInboxEntity> = emptyList(),
    val rejected: List<SmsInboxEntity> = emptyList(),
    val accounts: List<AccountEntity> = emptyList(),
    val loaded: Boolean = false
)

@HiltViewModel
class SmsInboxViewModel @Inject constructor(
    private val repository: SmsInboxRepository,
    finance: FinanceRepository
) : ViewModel() {

    val state: StateFlow<SmsInboxUiState> =
        combine(repository.observePending(), repository.observeRejected(), finance.observeAccounts()) { pending, rejected, accounts ->
            SmsInboxUiState(pending, rejected, accounts, true)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SmsInboxUiState())

    /** Items with an action in flight; protects against double taps. Only touched on the main thread. */
    private val busy = HashSet<Long>()

    init {
        safeLaunch { repository.purgeOld() }
    }

    fun confirm(item: SmsInboxEntity, amount: Long, isIncome: Boolean, category: String?, accountId: Long?, note: String) {
        if (amount <= 0L || category.isNullOrBlank()) {
            UiEvents.show("مبلغ و دسته‌بندی رو مشخص کن")
            return
        }
        if (!busy.add(item.id)) return
        safeLaunch {
            try {
                val ok = repository.confirm(item.id, amount, isIncome, category, accountId, note)
                UiEvents.show(if (ok) "تراکنش ثبت شد ✅" else "این مورد قبلاً بررسی شده")
            } finally {
                busy.remove(item.id)
            }
        }
    }

    fun reject(item: SmsInboxEntity) {
        if (!busy.add(item.id)) return
        safeLaunch {
            try {
                if (repository.reject(item.id)) UiEvents.show("ثبت نشد؛ از تب «ردشده‌ها» می‌تونی برگردونی")
            } finally {
                busy.remove(item.id)
            }
        }
    }

    fun restore(item: SmsInboxEntity) {
        if (!busy.add(item.id)) return
        safeLaunch {
            try {
                if (repository.restore(item.id)) UiEvents.show("به لیست بررسی برگشت")
            } finally {
                busy.remove(item.id)
            }
        }
    }
}
