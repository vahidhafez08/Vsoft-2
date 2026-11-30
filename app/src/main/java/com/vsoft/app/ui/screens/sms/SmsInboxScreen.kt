package com.vsoft.app.ui.screens.sms

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vsoft.app.data.model.AccountEntity
import com.vsoft.app.data.model.SmsInboxEntity
import com.vsoft.app.ui.components.AccountLogo
import com.vsoft.app.ui.components.CategoryTile
import com.vsoft.app.ui.components.EmptyState
import com.vsoft.app.ui.components.ScreenHeader
import com.vsoft.app.ui.components.SegmentedTabs
import com.vsoft.app.ui.components.VCard
import com.vsoft.app.ui.components.bounceClick
import com.vsoft.app.ui.components.categoriesFor
import com.vsoft.app.ui.theme.BrandBlue
import com.vsoft.app.ui.theme.ExpenseRed
import com.vsoft.app.ui.theme.IncomeGreen
import com.vsoft.app.ui.theme.Vsoft
import com.vsoft.app.util.formatJalali
import com.vsoft.app.util.formatTime
import com.vsoft.app.util.toLatinDigits
import com.vsoft.app.util.toMoney
import com.vsoft.app.util.toPersianDigits
import com.vsoft.app.util.toPersianText

@Composable
fun SmsInboxScreen(onBack: () -> Unit, viewModel: SmsInboxViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Vsoft.colors.bg),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "header") {
            ScreenHeader(
                title = "پیامک‌های بانکی",
                subtitle = "مشخص کن هر پیامک چی بوده؛ بعد از تأیید وارد تراکنش‌ها می‌شه",
                onBack = onBack
            )
        }
        item(key = "capture") { SmsCaptureCard(showWhenActive = false) }
        item(key = "tabs") {
            SegmentedTabs(
                items = listOf(
                    "در انتظار (" + state.pending.size.toPersianText() + ")",
                    "ردشده‌ها"
                ),
                selected = tab,
                onSelect = { tab = it }
            )
        }
        if (tab == 0) {
            if (state.pending.isEmpty()) {
                item(key = "empty_pending") {
                    EmptyState(
                        Icons.Filled.Sms,
                        if (state.loaded) "پیامکی برای بررسی نیست" else "در حال بارگذاری...",
                        "وقتی پیامک تراکنش بانکی برسه اینجا نشون داده می‌شه"
                    )
                }
            } else {
                items(items = state.pending, key = { it.id }) { item ->
                    PendingCard(
                        item = item,
                        accounts = state.accounts,
                        onConfirm = { amount, isIncome, category, accountId, note ->
                            viewModel.confirm(item, amount, isIncome, category, accountId, note)
                        },
                        onReject = { viewModel.reject(item) }
                    )
                }
            }
        } else {
            if (state.rejected.isEmpty()) {
                item(key = "empty_rejected") {
                    EmptyState(Icons.Filled.Inbox, "مورد ردشده‌ای نیست", "پیامک‌هایی که «تراکنش نیست» بزنی اینجا می‌مونن")
                }
            } else {
                items(items = state.rejected, key = { it.id }) { item ->
                    RejectedCard(item = item, onRestore = { viewModel.restore(item) })
                }
            }
        }
    }
}

@Composable
private fun PendingCard(
    item: SmsInboxEntity,
    accounts: List<AccountEntity>,
    onConfirm: (Long, Boolean, String?, Long?, String) -> Unit,
    onReject: () -> Unit
) {
    var isIncome by rememberSaveable(item.id) { mutableStateOf(item.isIncome) }
    var amountText by rememberSaveable(item.id) { mutableStateOf(item.amount.toString()) }
    var category by rememberSaveable(item.id) {
        mutableStateOf<String?>(item.suggestedCategory?.takeIf { it in categoriesFor(item.isIncome) })
    }
    var accountId by rememberSaveable(item.id) { mutableStateOf<Long?>(item.accountId) }
    var note by rememberSaveable(item.id) { mutableStateOf("") }
    var expanded by rememberSaveable(item.id) { mutableStateOf(false) }

    val amount = amountText.toLongOrNull() ?: 0L
    val canConfirm = amount > 0L && category != null
    val categories = categoriesFor(isIncome)
    val amountColor = if (isIncome) IncomeGreen else ExpenseRed

    VCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    item.bankName ?: "پیامک بانکی",
                    color = Vsoft.colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1
                )
                Text(
                    formatJalali(item.receivedAtMillis) + " • " + formatTime(item.receivedAtMillis),
                    color = Vsoft.colors.textSecondary, fontSize = 11.sp
                )
                item.balanceAfter?.let {
                    Text("مانده بعد از تراکنش: " + it.toMoney() + " تومان", color = Vsoft.colors.textSecondary, fontSize = 11.sp)
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    (if (isIncome) "+" else "−") + amount.toMoney(),
                    color = amountColor, fontSize = 18.sp, fontWeight = FontWeight.Bold
                )
                Text("تومان", color = Vsoft.colors.textSecondary, fontSize = 11.sp)
            }
        }

        Spacer(Modifier.height(10.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Vsoft.colors.surfaceHigh)
                .clickable { expanded = !expanded }
                .padding(10.dp)
        ) {
            Text(
                item.body,
                color = Vsoft.colors.textSecondary,
                fontSize = 12.sp,
                maxLines = if (expanded) Int.MAX_VALUE else 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(Modifier.height(12.dp))
        SegmentedTabs(
            items = listOf("هزینه", "درآمد"),
            selected = if (isIncome) 1 else 0,
            onSelect = { index ->
                val newIncome = index == 1
                if (newIncome != isIncome) {
                    isIncome = newIncome
                    category = if (newIncome == item.isIncome) {
                        item.suggestedCategory?.takeIf { it in categoriesFor(newIncome) }
                    } else {
                        null
                    }
                }
            }
        )

        Spacer(Modifier.height(12.dp))
        Text("چی بوده؟ (دسته‌بندی)", color = Vsoft.colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(6.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(items = categories) { name ->
                CategoryTile(name = name, selected = name == category, onClick = { category = name })
            }
        }

        if (accounts.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text("از کدوم حساب؟", color = Vsoft.colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item(key = "none") {
                    ChoiceChip(label = "بدون حساب", selected = accountId == null, onClick = { accountId = null })
                }
                items(items = accounts, key = { it.id }) { account ->
                    ChoiceChip(
                        label = account.name,
                        selected = accountId == account.id,
                        onClick = { accountId = account.id },
                        leading = { AccountLogo(account.colorKey, 24.dp) }
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = amountText.toPersianDigits(),
            onValueChange = { input -> amountText = input.toLatinDigits().filter { it.isDigit() }.take(13) },
            label = { Text("مبلغ (تومان) — اگه اشتباه خونده شده اصلاحش کن") },
            singleLine = true,
            isError = amount <= 0L,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = note,
            onValueChange = { note = it.take(250) },
            label = { Text("توضیح (اختیاری)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                Modifier
                    .weight(1f)
                    .alpha(if (canConfirm) 1f else 0.4f)
                    .then(
                        if (canConfirm) Modifier.bounceClick { onConfirm(amount, isIncome, category, accountId, note) }
                        else Modifier
                    )
                    .clip(RoundedCornerShape(14.dp))
                    .background(BrandBlue)
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("تأیید و ثبت", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            Box(
                Modifier
                    .weight(1f)
                    .bounceClick(onReject)
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, ExpenseRed, RoundedCornerShape(14.dp))
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("تراکنش نیست", color = ExpenseRed, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        }
        if (category == null) {
            Spacer(Modifier.height(6.dp))
            Text("برای تأیید، یک دسته‌بندی انتخاب کن", color = Vsoft.colors.textSecondary, fontSize = 11.sp)
        }
    }
}

@Composable
private fun RejectedCard(item: SmsInboxEntity, onRestore: () -> Unit) {
    VCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    (if (item.isIncome) "درآمد " else "هزینه ") + item.amount.toMoney() + " تومان",
                    color = Vsoft.colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold
                )
                Text(
                    formatJalali(item.receivedAtMillis) + " • " + formatTime(item.receivedAtMillis),
                    color = Vsoft.colors.textSecondary, fontSize = 11.sp
                )
            }
            Box(
                Modifier
                    .bounceClick(onRestore)
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, BrandBlue, RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("بازگردانی", color = BrandBlue, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(item.body, color = Vsoft.colors.textSecondary, fontSize = 12.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    leading: (@Composable () -> Unit)? = null
) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        Modifier
            .clip(shape)
            .background(if (selected) BrandBlue else Vsoft.colors.surfaceHigh)
            .border(1.dp, if (selected) BrandBlue else Vsoft.colors.outline, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (leading != null) {
                leading()
                Spacer(Modifier.width(6.dp))
            }
            Text(
                label,
                color = if (selected) Color.White else Vsoft.colors.textPrimary,
                fontSize = 12.sp,
                maxLines = 1
            )
        }
    }
}
