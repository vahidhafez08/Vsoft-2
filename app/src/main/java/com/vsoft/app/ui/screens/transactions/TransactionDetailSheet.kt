package com.vsoft.app.ui.screens.transactions

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vsoft.app.data.model.TransactionEntity
import com.vsoft.app.data.repository.BalanceSnapshot
import com.vsoft.app.ui.theme.ExpenseRed
import com.vsoft.app.ui.theme.IncomeGreen
import com.vsoft.app.ui.theme.Vsoft
import com.vsoft.app.util.formatJalali
import com.vsoft.app.util.formatTime
import com.vsoft.app.util.toMoney
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionDetailSheet(tx: TransactionEntity, accountName: String?, snapshot: BalanceSnapshot?,
    onEdit: () -> Unit, onDismiss: () -> Unit) {
    val c = Vsoft.colors
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = c.surface) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(tx.title, color = c.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text((if (tx.isIncome) "+" else "−") + tx.amount.toMoney() + " تومان",
                color = if (tx.isIncome) IncomeGreen else ExpenseRed, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            DetailRow("دسته‌بندی", tx.category)
            DetailRow("تاریخ و ساعت", formatJalali(tx.dateMillis) + " · " + formatTime(tx.dateMillis))
            DetailRow("کارت / حساب", accountName ?: "—")
            HorizontalDivider(color = c.outline)
            if (snapshot != null) {
                DetailRow("موجودی کارت قبل از تراکنش", moneyText(snapshot.before))
                DetailRow("موجودی کارت بعد از تراکنش", moneyText(snapshot.after), bold = true)
                Text("بر اساس تراکنش‌ها و انتقال‌های ثبت‌شده در اپ محاسبه شده است.", color = c.textSecondary, fontSize = 11.sp)
            } else Text("این تراکنش به هیچ کارتی وصل نیست، پس موجودی قابل محاسبه نیست.", color = c.textSecondary, fontSize = 12.sp)
            Button(onClick = onEdit, modifier = Modifier.fillMaxWidth()) { Text("ویرایش تراکنش") }
        }
    }
}

private fun moneyText(v: Long) = (if (v < 0) "−" else "") + abs(v).toMoney() + " تومان"

@Composable
private fun DetailRow(label: String, value: String, bold: Boolean = false) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Vsoft.colors.textSecondary, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Text(value, color = Vsoft.colors.textPrimary, fontSize = 13.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
    }
}
