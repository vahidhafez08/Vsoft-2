package com.vsoft.app.data.repository

import com.vsoft.app.data.model.AccountEntity
import com.vsoft.app.data.model.TransactionEntity
import com.vsoft.app.data.model.TransferEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BalanceSnapshotTest {
    @Test fun computesBeforeAndAfterWithSameTimestampOrderingAndTransfer() {
        val account = AccountEntity(id = 1, name = "A", last4 = "0001", balance = 1000, colorKey = "blue")
        val first = TransactionEntity(id = 1, title = "first", amount = 100, isIncome = true, category = "x", dateMillis = 500, accountId = 1)
        val second = TransactionEntity(id = 2, title = "second", amount = 50, isIncome = false, category = "x", dateMillis = 500, accountId = 1)
        val transfer = TransferEntity(id = 1, fromAccountId = 1, toAccountId = 2, amount = 200, dateMillis = 400)
        val snapshot = balanceSnapshotFor(second, listOf(account), listOf(first, second), listOf(transfer))
        assertEquals(900L, snapshot?.before)
        assertEquals(850L, snapshot?.after)
    }

    @Test fun transactionWithoutAccountHasNoSnapshot() {
        val tx = TransactionEntity(title = "cash", amount = 10, isIncome = false, category = "x", dateMillis = 1)
        assertNull(balanceSnapshotFor(tx, emptyList(), listOf(tx), emptyList()))
    }
}
