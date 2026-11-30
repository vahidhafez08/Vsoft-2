package com.vsoft.app.sms

import com.vsoft.app.data.model.ExpenseCategories
import com.vsoft.app.data.model.IncomeCategories
import org.junit.Assert.assertTrue
import org.junit.Test

class SmsCategoryNamesTest {
    @Test fun everySuggestedCategoryExistsInTheApp() {
        SmsParser.allSuggestibleCategories(false).forEach { assertTrue("missing expense category: $it", it in ExpenseCategories) }
        SmsParser.allSuggestibleCategories(true).forEach { assertTrue("missing income category: $it", it in IncomeCategories) }
    }
}
