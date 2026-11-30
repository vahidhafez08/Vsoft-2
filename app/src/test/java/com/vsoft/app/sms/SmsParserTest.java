package com.vsoft.app.sms;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Realistic Iranian bank SMS samples. Anything that is not clearly a transaction must be ignored (null). */
public class SmsParserTest {

    private static void check(String name, String sms, boolean rial, Long amount, Boolean income, String last4, String cat, Long balance) {
        SmsParser.Parsed p = SmsParser.parse(sms, rial);
        if (amount == null) {
            assertNull(name + " should be ignored", p);
            return;
        }
        assertNotNull(name + " should parse", p);
        assertEquals(name + " amount", amount.longValue(), p.amount);
        if (income != null) assertEquals(name + " direction", income.booleanValue(), p.isIncome);
        if (last4 != null) assertEquals(name + " card", last4, p.cardLast4);
        if (cat != null) assertEquals(name + " category", cat, p.suggestedCategory);
        if (balance != null) assertEquals(name + " balance", balance, p.balance);
    }

    private static void t(String name, String sms, Long amount, Boolean income, String last4, String cat) {
        check(name, sms, true, amount, income, last4, cat, null);
    }

    private static void t(String name, String sms, boolean rial, Long amount, Boolean income, String last4, String cat, Long balance) {
        check(name, sms, rial, amount, income, last4, cat, balance);
    }

    private static boolean rial() { return true; }
    @Test public void case00_mellat_withdraw() { t("mellat withdraw", "بانک ملت\nبرداشت:1,250,000\nمانده:8,570,000\n1403/05/12_14:32", rial(), 125000L, false, null, null, 857000L); }
    @Test public void case01_purchase_card() { t("purchase+card", "خرید از فروشگاه X\nمبلغ 1,250,000 ریال\nکارت 5784", 125000L, false, "5784", null); }
    @Test public void case02_deposit_plus() { t("deposit plus", "واریز 20,000,000+\nمانده: 25,000,000\n1403/05/12", 2000000L, true, null, null); }
    @Test public void case03_persian_digits() { t("persian digits", "برداشت ۵۰۰٬۰۰۰ ریال از کارت ****۷۲۱۹ مانده ۱٬۰۰۰٬۰۰۰ ریال", true, 50000L, false, "7219", null, 100000L); }
    @Test public void case04_to_your_account() { t("to your account", "مبلغ 500,000 ریال به حساب شما واریز شد", 50000L, true, null, null); }
    @Test public void case05_otp_ignored() { t("otp ignored", "رمز پویا: 123456 مبلغ 500,000 ریال", null, null, null, null); }
    @Test public void case06_otp2_ignored() { t("otp2 ignored", "کد تایید 55555 برای پرداخت 1,200,000 ریال", null, null, null, null); }
    @Test public void case07_balance_only() { t("balance only", "مانده حساب شما 5,000,000 ریال است", null, null, null, null); }
    @Test public void case08_promo() { t("promo", "تخفیف ویژه تا 50,000 تومان برای خرید شما", null, null, null, null); }
    @Test public void case09_chat() { t("chat", "سلام فردا ساعت 5 میام دم در", null, null, null, null); }
    @Test public void case10_chat_with_number() { t("chat with number", "امروز 3 تا کار دارم برای خرید نون", null, null, null, null); }
    @Test public void case11_toman_explicit() { t("toman explicit", "خرید 150,000 تومان از دیجی‌کالا", 150000L, false, null, "خرید آنلاین"); }
    @Test public void case12_hezar_toman() { t("hezar toman", "100 هزار تومان از حساب شما برداشت شد", 100000L, false, null, null); }
    @Test public void case13_million_toman() { t("million toman", "واریز 2 میلیون تومان", 2000000L, true, null, null); }
    @Test public void case14_minus_line() { t("minus line", "1403/05/12 14:32\n-1,000,000\nمانده:5,000,000", 100000L, false, null, null); }
    @Test public void case15_minus_after() { t("minus after", "بانک سپه\nانتقال 3,000,000-\nمانده 9,000,000", 300000L, false, null, null); }
    @Test public void case16_fee_only() { t("fee only", "کسر کارمزد 1,200 ریال", 120L, false, null, "کارمزد بانکی"); }
    @Test public void case17_bill() { t("bill", "پرداخت قبض\nشناسه قبض: 1234567890123\nشناسه پرداخت: 12345678\nمبلغ: 580,000 ریال", 58000L, false, null, "قبض\u200cها"); }
    @Test public void case18_card16() { t("card16", "از کارت 6037991234561234 مبلغ 200,000 ریال کسر شد", 20000L, false, "1234", null); }
    @Test public void case19_time_and_date() { t("time and date", "برداشت: 70,000 ریال 14:32 1403/05/12", 7000L, false, null, null); }
    @Test public void case20_salary() { t("salary", "واریز حقوق 180,000,000 ریال", 18000000L, true, null, "حقوق"); }
    @Test public void case21_acct_no() { t("acct no", "مبلغ 1,000,000 ریال از حساب 123456789 شما برداشت شد", 100000L, false, null, null); }
    @Test public void case22_amount_first() { t("amount first", "500,000 ریال برداشت شد", 50000L, false, null, null); }
    @Test public void case23_balance_first() { t("balance first", "مانده 5,000,000 برداشت 1,000,000", 100000L, false, null, null); }
    @Test public void case24_decimals() { t("decimals", "برداشت 1,250,000.00 ریال", 125000L, false, null, null); }
    @Test public void case25_order_sms() { t("order sms", "سفارش شما به مبلغ 500,000 تومان ثبت شد", null, null, null, null); }
    @Test public void case26_refund() { t("refund", "بازگشت وجه خرید 300,000 ریال به کارت شما", 30000L, true, null, "بازگشت وجه"); }
    @Test public void case27_outgoing_transfer() { t("outgoing transfer", "مبلغ 5,000,000 ریال از حساب شما به حساب 6037991234567890 انتقال یافت", 500000L, false, null, null); }
    @Test public void case28_mellat_purchase() { t("mellat purchase", "بانک ملت\nخرید\nمبلغ:1,000,000\nمانده:10,000,000\n1403/05/01-10:11", 100000L, false, null, null); }
    @Test public void case29_bank_detect() { t("bank detect", "بانک سامان\nبرداشت 2,000,000 ریال\nکارت *7219", 200000L, false, "7219", null); }
    @Test public void case30_link_ignored() { t("link ignored", "واریز 5,000,000 ریال به حساب شما https://x.ir/abc", null, null, null, null); }
    @Test public void case31_reminder_ignored() { t("reminder ignored", "قسط وام شما به مبلغ 3,000,000 ریال سررسید شد", null, null, null, null); }
    @Test public void case32_snapp() { t("snapp", "پرداخت 450,000 ریال به اسنپ", 45000L, false, null, "تاکسی اینترنتی"); }
    @Test public void case33_snappfood() { t("snappfood", "پرداخت 1,450,000 ریال به اسنپ فود", 145000L, false, null, "خوراک و آشامیدنی"); }
    @Test public void case34_gas() { t("gas", "خرید 2,000,000 ریال از جایگاه سوخت", 200000L, false, null, "بنزین"); }
    @Test public void case35_interest() { t("interest", "واریز سود سپرده 120,500 ریال", 12050L, true, null, "سود بانکی"); }
    @Test public void case36_toman_setting() { t("toman setting", "برداشت 50,000", false, 50000L, false, null, null, null); }
    @Test public void case37_rial_setting() { t("rial setting", "برداشت 50,000", true, 5000L, false, null, null, null); }
    @Test public void case38_tiny_rial() { t("tiny rial", "برداشت 5 ریال", null, null, null, null); }
    @Test public void case39_zero() { t("zero", "برداشت 0 ریال", null, null, null, null); }
    @Test public void case40_huge() { t("huge", "برداشت 99999999999999999999 ریال", null, null, null, null); }
    @Test public void case41_empty() { t("empty", "", null, null, null, null); }
    @Test public void case42_whatsapp() { t("whatsapp", "Hi how are you? call me at 09121234567", null, null, null, null); }
    @Test public void case43_phone_not_amount() { t("phone not amount", "برداشت اینترنتی انجام شد تماس 09121234567", null, null, null, null); }
    @Test public void case44_debit_with_zwnj() { t("debit with zwnj", "پرداخت\u200cکارت به کارت مبلغ 5,000,000 ریال", 500000L, false, null, null); }
    @Test public void case45_sign_vs_dash_sep() { t("sign vs dash sep", "برداشت 800,000 ریال - 1403/05/12", 80000L, false, null, null); }
    @Test public void case46_mellat_b() { t("mellat b", "بانک ملت\nانتقال از 5784\nمبلغ: 2,500,000+\nمانده: 12,000,000", 250000L, true, null, null); }
    @Test public void case47_support_phone() { t("support phone", "واریز 1,000,000 ریال انجام شد پشتیبانی 02112345678", 100000L, true, null, null); }
    @Test public void case48_tiny_rial_b() { t("tiny rial b", "برداشت 9 ریال", null, null, null, null); }
    @Test public void case49_dashed_card() { t("dashed card", "برداشت 100,000 ریال کارت 6037-9912-3456-7890", 10000L, false, "7890", null); }
    @Test public void case50_only_date_number() { t("only date number", "تاریخ 1403/05/12 ساعت 12:30", null, null, null, null); }
    @Test public void case51_arabic_digits() { t("arabic digits", "برداشت ٥٠٠٬٠٠٠ ريال", 50000L, false, null, null); }
    @Test public void case52_newline_label() { t("newline label", "مبلغ\n1,000,000 ریال\nبرداشت", 100000L, false, null, null); }

    @Test public void case53_second_password_tashdid() { t("rame dovom tashdid", "رمز دوّم پویا 4567890 برای خرید 1,200,000 ریال", null, null, null, null); }
    @Test public void case54_second_password_no_space() { t("ramzdovom", "رمزدوم: 123456 مبلغ 500,000 ریال", null, null, null, null); }
    @Test public void case55_pin2() { t("pin2", "pin2: 123456 مبلغ 500,000 ریال", null, null, null, null); }
    @Test public void case56_dynamic_code() { t("kode pooya", "کد پویا 123456 جهت خرید 2,000,000 ریال", null, null, null, null); }
    @Test public void case57_validation_code() { t("kode e'tebarsanji", "کد اعتبارسنجی 123456 خرید 1,000,000 ریال", null, null, null, null); }
    @Test public void case58_enter_code() { t("enter code", "مبلغ 1,000,000 ریال کد 123456 را وارد کنید", null, null, null, null); }
    @Test public void case59_security_warning() { t("security warning", "خرید اینترنتی 1,000,000 ریال. این کد را در اختیار دیگران قرار ندهید 123456", null, null, null, null); }
    @Test public void case60_normal_purchase_still_parses() { t("normal purchase", "خرید 1,000,000 ریال از فروشگاه X کارت 5784", 100000L, false, "5784", null); }

    @Test public void sameSmsDeliveredTwiceHasSameFingerprint() {
        String a = SmsParser.fingerprint("BMI", "برداشت ۱,۰۰۰", 1700000000123L);
        String b = SmsParser.fingerprint("BMI ", "برداشت 1,000", 1700000000999L);
        String c = SmsParser.fingerprint("BMI", "برداشت 1,000", 1700000001000L);
        assertEquals(a, b);
        assertFalse(a.equals(c));
        assertEquals(64, a.length());
    }

    @Test public void bankNameMatchesAccountName() {
        assertTrue(SmsParser.accountNameMatchesBank("بانک ملت من", "بانک ملت"));
        assertTrue(SmsParser.accountNameMatchesBank("ملت", "بانک ملت"));
        assertFalse(SmsParser.accountNameMatchesBank("بانک سامان", "بانک ملت"));
    }
}
