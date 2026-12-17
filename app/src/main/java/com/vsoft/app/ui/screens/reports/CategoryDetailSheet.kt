package com.vsoft.app.ui.screens.reports

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vsoft.app.data.model.TransactionEntity
import com.vsoft.app.ui.theme.ExpenseRed
import com.vsoft.app.ui.theme.IncomeGreen
import com.vsoft.app.ui.theme.Vsoft
import com.vsoft.app.util.formatJalali
import com.vsoft.app.util.formatTime
import com.vsoft.app.util.toMoney
import com.vsoft.app.util.toPersianText

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryDetailSheet(slice: CatSlice, isIncome: Boolean, periodTxs: List<TransactionEntity>,
    periodTotal: Long, periodLabel: String, onDismiss: () -> Unit) {
    val c = Vsoft.colors
    val color = if (isIncome) IncomeGreen else ExpenseRed
    val txs = periodTxs.filter { it.isIncome == isIncome && it.category.ifBlank { "سایر" } in slice.members }
        .sortedByDescending { it.dateMillis }
    val total = txs.sumOf { it.amount }
    val pct = if (periodTotal > 0L) (total * 100.0 / periodTotal).toInt() else 0
    val biggest = txs.maxByOrNull { it.amount }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = c.surface) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(slice.name, color = c.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(periodLabel, color = c.textSecondary, fontSize = 12.sp)
            Text(total.toMoney() + " تومان", color = color, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(txs.size.toPersianText() + " تراکنش · " + pct.toPersianText() + "٪ از کل " +
                (if (isIncome) "درآمدها" else "هزینه‌ها") +
                (if (txs.isNotEmpty()) " · میانگین " + (total / txs.size).toMoney() else ""),
                color = c.textSecondary, fontSize = 12.sp)
            if (biggest != null) Text("بزرگ‌ترین: " + biggest.title + " (" + biggest.amount.toMoney() + ")",
                color = c.textSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (slice.members.size > 1) Text("شامل: " + slice.members.joinToString("، "), color = c.textSecondary, fontSize = 11.sp)
            HorizontalDivider(color = c.outline)
            LazyColumn(Modifier.heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(txs, key = { it.id }) { t ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(t.title, color = c.textPrimary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(formatJalali(t.dateMillis) + " · " + formatTime(t.dateMillis) +
                                (if (slice.members.size > 1) " · " + t.category else ""),
                                color = c.textSecondary, fontSize = 11.sp)
                        }
                        Text(t.amount.toMoney(), color = color, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
