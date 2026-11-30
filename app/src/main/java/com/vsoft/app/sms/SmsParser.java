package com.vsoft.app.sms;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure (Android-free) parser for Iranian bank SMS messages.
 *
 * It only answers one question: "does this text look like a bank transaction, and if so what are the
 * amount / direction / card / category hints?". Anything that does not clearly look like a transaction
 * (OTP codes, promotions, balance-only notices, chat messages ...) yields {@code null} and is never stored.
 *
 * Kept in Java on purpose: it has no Android dependencies, so it is compiled and unit-tested on the JVM.
 */
public final class SmsParser {
    private SmsParser() { }

    /** Result of a successful parse. Amount is already converted to the app unit (Toman). */
    public static final class Parsed {
        public final long amount;
        public final boolean isIncome;
        public final String cardLast4;          // nullable
        public final String bankName;           // nullable, e.g. "بانک ملت"
        public final Long balance;              // nullable, in app unit
        public final String suggestedCategory;  // nullable, always one of the built-in category names

        Parsed(long amount, boolean isIncome, String cardLast4, String bankName, Long balance, String suggestedCategory) {
            this.amount = amount;
            this.isIncome = isIncome;
            this.cardLast4 = cardLast4;
            this.bankName = bankName;
            this.balance = balance;
            this.suggestedCategory = suggestedCategory;
        }
    }

    private static final long MAX_AMOUNT = 9_999_999_999_999L;
    private static final int MIN_TEXT = 8;
    private static final int MAX_TEXT = 800;

    // ---- label / keyword tables (all normalized: lowercase, ZWNJ -> space, Latin digits) ----
    private static final String[] OTP_MARKERS = {
            "رمز پویا", "رمز یکبار", "رمز یک بار", "رمز دوم", "رمز ورود", "رمز عبور", "رمز پرداخت", "رمز اینترنتی",
            "کد تایید", "کد تأیید", "کد فعال", "کد امنیتی", "کد ورود", "کد یکبار", "otp", "cvv2", "cvv"
    };
    /**
     * Wider net for one-time-password / second-password texts (spelling variants, "pin2", security warnings).
     * Runs on normalized text. A real transaction notice never asks the reader to type a code or to keep it secret.
     */
    private static final Pattern OTP_RE = Pattern.compile(
            "(?<!کا)رمز(?!ارز)|پسورد|کلمه عبور|گذرواژه|کد پویا"
                    + "|کد (?:اعتبار ?سنجی|احراز|امنیتی|تایید|تأیید|فعال ?سازی|ورود|یک ?بار)"
                    + "|وارد (?:کنید|نمایید|نمائید|کن)"
                    + "|در اختیار (?:دیگران|کسی|هیچ)|افشا"
                    + "|(?<![a-z])(?:otp|pin ?2?|password|passcode|cvv2?)(?![a-z])");
    private static final String[] NOISE_MARKERS = {
            "سررسید", "یادآوری", "مهلت", "قرعه", "برنده", "تخفیف", "معوق", "http", "www."
    };

    private static final String[] AMOUNT_LABELS = {
            "مبلغ", "برداشت", "واریز", "خرید", "پرداخت", "کسر", "دریافت", "انتقال", "بدهکار", "بستانکار",
            "هزینه", "تراکنش", "حواله"
    };
    private static final String[] BALANCE_LABELS = { "مانده", "موجودی", "باقیمانده", "باقی مانده" };
    private static final String[] FEE_LABELS = { "کارمزد", "ارزش افزوده" };
    private static final String[] OTHER_LABELS = {
            "شماره", "شبا", "پیگیری", "رهگیری", "مرجع", "سریال", "ترمینال", "پذیرنده", "شناسه", "تلفن", "موبایل",
            "کارت", "کد ", "تماس", "پشتیبانی", "شناسه پرداخت", "شناسه قبض", "شماره قبض", "کد پیگیری", "شماره پیگیری", "شماره کارت",
            "شماره حساب"
    };

    private static final String[] T1_INCOME = {
            "واریز", "بستانکار", "سپرده گذاری", "به حساب شما", "به کارت شما",
            "بازگشت", "برگشت", "استرداد", "عودت"
    };
    private static final String[] T1_EXPENSE = {
            "برداشت", "بدهکار", "کسر", "خرید", "از حساب شما", "از کارت شما"
    };
    private static final String[] T2_INCOME = { "دریافت", "سود", "حقوق", "وصول", "افزایش" };
    private static final String[] T2_EXPENSE = {
            "پرداخت", "انتقال", "کارت به کارت", "پایا", "ساتنا", "قبض", "قسط", "حواله", "خروج"
    };

    private static final String[][] BANKS = {
            { "بانک ملی" }, { "بانک ملت" }, { "بانک سپه" }, { "بانک تجارت" }, { "بانک صادرات" },
            { "بانک رفاه" }, { "بانک کشاورزی" }, { "بانک مسکن" }, { "بانک سامان" }, { "بانک پاسارگاد" },
            { "بانک پارسیان" }, { "بانک اقتصاد نوین" }, { "بانک سینا" }, { "بانک شهر" }, { "بانک دی" },
            { "بانک آینده" }, { "بانک ایران زمین" }, { "بانک قوامین" }, { "بانک کارآفرین" },
            { "بانک گردشگری" }, { "بانک حکمت" }, { "بانک انصار" }, { "بانک مهر" }, { "بانک توسعه تعاون" },
            { "بانک توسعه صادرات" }, { "بانک صنعت و معدن" }, { "بانک سرمایه" }, { "بانک ملل" },
            { "پست بانک" }, { "بلو بانک" }
    };

    private static final Pattern NUMBER_RE =
            Pattern.compile("(?<![A-Za-z0-9,.])(\\d{1,3}(?:,\\d{3})+|\\d+)(\\.\\d+)?(?!\\d)");
    private static final Pattern DATE_RE =
            Pattern.compile("(?<![\\d,])\\d{2,4}[/\\-.]\\d{1,2}[/\\-.]\\d{1,4}(?!\\d)");
    private static final Pattern TIME_RE =
            Pattern.compile("(?<![\\d,])\\d{1,2}:\\d{2}(?::\\d{2})?(?!\\d)");
    private static final Pattern UNIT_RE =
            Pattern.compile("^\\s{0,2}(هزار|میلیون|میلیارد)?\\s{0,2}(ریال|تومان|تومن|irr|irt|rial|toman)(?![\\p{L}])");
    private static final Pattern MULT_ONLY_RE =
            Pattern.compile("^\\s{0,2}(هزار|میلیون|میلیارد)(?![\\p{L}])");

    private static final Pattern LAST4_MASKED = Pattern.compile("[*•●]+\\s?(\\d{4})(?!\\d)");
    private static final Pattern LAST4_DASHED =
            Pattern.compile("(?<!\\d)\\d{4}[- ]\\d{4}[- ]\\d{4}[- ](\\d{4})(?!\\d)");
    private static final Pattern LAST4_FULL = Pattern.compile("(?<![\\d,.])\\d{12}(\\d{4})(?!\\d)");
    private static final Pattern LAST4_LABEL =
            Pattern.compile("(?:کارت|حساب|شماره|card)\\s*:?\\s*[*•●.\\-]*\\s*(\\d{4})(?!\\d)(?!,\\d)");

    private static final int LABEL_NONE = 0, LABEL_AMOUNT = 1, LABEL_BALANCE = 2, LABEL_FEE = 3, LABEL_OTHER = 4;
    private static final int UNIT_NONE = 0, UNIT_RIAL = 1, UNIT_TOMAN = 2;

    private static final class Num {
        int start, end;
        String intDigits;
        String decimals = "";
        boolean hasComma;
        boolean excluded;
        int label = LABEL_NONE;
        String window = "";
        int unit = UNIT_NONE;
        long multiplier = 1L;
        int sign = 0;
    }

    // ------------------------------------------------------------------------------------------
    // Public API
    // ------------------------------------------------------------------------------------------

    /** Lowercases, converts Persian/Arabic digits & punctuation, removes invisible marks. */
    public static String normalize(String input) {
        if (input == null) return "";
        StringBuilder sb = new StringBuilder(input.length());
        int n = input.length();
        for (int i = 0; i < n; i++) {
            char ch = input.charAt(i);
            if (ch >= '\u06F0' && ch <= '\u06F9') {
                sb.append((char) ('0' + (ch - '\u06F0')));
            } else if (ch >= '\u0660' && ch <= '\u0669') {
                sb.append((char) ('0' + (ch - '\u0660')));
            } else if (ch == '\u066C' || ch == '\u060C') {
                sb.append(',');
            } else if (ch == '\u066B') {
                sb.append('.');
            } else if (ch == '\u064A' || ch == '\u0649') {
                sb.append('\u06CC');
            } else if (ch == '\u0643') {
                sb.append('\u06A9');
            } else if (ch == '\u200C' || ch == '\u00A0') {
                sb.append(' ');
            } else if ((ch >= '\u064B' && ch <= '\u065F') || ch == '\u0670') {
                // Arabic diacritics (tashdid, fatha ...): dropped so "دوّم" matches "دوم"
            } else if (ch == '\u200D' || ch == '\u200E' || ch == '\u200F' || (ch >= '\u202A' && ch <= '\u202E')
                    || (ch >= '\u2066' && ch <= '\u2069') || ch == '\u0640' || ch == '\uFEFF') {
                // invisible / decorative: dropped
            } else if (ch == '\r') {
                if (i + 1 < n && input.charAt(i + 1) == '\n') continue;
                sb.append('\n');
            } else if (ch == '\u2212' || ch == '\u2013' || ch == '\u2014') {
                sb.append('-');
            } else {
                sb.append(ch);
            }
        }
        String s = sb.toString().toLowerCase(Locale.ROOT);
        return s.replaceAll("[ \\t]*\\n[ \\t\\n]*", "\n");
    }

    /**
     * @param rawBody       SMS text
     * @param amountsInRial how to read amounts that carry no explicit unit (Iranian banks use Rial)
     * @return parsed transaction or {@code null} when the text is not clearly a bank transaction
     */
    public static Parsed parse(String rawBody, boolean amountsInRial) {
        if (rawBody == null) return null;
        String text = normalize(rawBody).trim();
        if (text.length() < MIN_TEXT || text.length() > MAX_TEXT) return null;
        if (containsAny(text, OTP_MARKERS) || OTP_RE.matcher(text).find() || containsAny(text, NOISE_MARKERS)) return null;

        List<Num> nums = findNumbers(text);
        if (nums.isEmpty()) return null;
        List<int[]> excludedRanges = findExcludedRanges(text);

        for (int i = 0; i < nums.size(); i++) {
            Num n = nums.get(i);
            int prevEnd = i > 0 ? nums.get(i - 1).end : 0;
            n.excluded = overlapsAny(n, excludedRanges) || nextToMask(text, n) || isZero(n);
            n.window = windowBefore(text, n.start, prevEnd);
            n.label = classifyWindow(n.window);
            readUnit(text, n);
            n.sign = signOf(text, n.start, n.end);
        }

        Num chosen = chooseAmount(nums);
        if (chosen == null) chosen = chooseFeeOnly(nums);
        if (chosen == null) return null;
        Long amount = toAppAmount(chosen, amountsInRial);
        if (amount == null) return null;

        Boolean income;
        if (chosen.sign > 0) income = Boolean.TRUE;
        else if (chosen.sign < 0) income = Boolean.FALSE;
        else income = keywordDirection(text);
        if (income == null) return null;

        Long balance = null;
        for (Num n : nums) {
            if (!n.excluded && n.label == LABEL_BALANCE && validLength(n, true)) {
                balance = toAppAmount(n, amountsInRial);
                break;
            }
        }

        String flat = text.replaceAll("\\s+", " ");
        String category = suggestCategory(flat, income.booleanValue(), chosen.window);
        return new Parsed(amount.longValue(), income.booleanValue(), findLast4(text), findBank(flat), balance, category);
    }

    /** Stable id used to ignore the same SMS delivered twice. */
    public static String fingerprint(String sender, String body, long timestampMillis) {
        String basis = (sender == null ? "" : sender.trim()) + "|" + normalize(body).trim() + "|" + (timestampMillis / 1000L);
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(basis.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                hex.append(Character.forDigit((b >> 4) & 0xF, 16)).append(Character.forDigit(b & 0xF, 16));
            }
            return hex.toString();
        } catch (Exception e) {
            return Integer.toHexString(basis.hashCode()) + "-" + basis.length();
        }
    }

    /** True when an account display name plausibly belongs to the bank found in an SMS ("بانک ملت"). */
    public static boolean accountNameMatchesBank(String accountName, String bankName) {
        if (accountName == null || bankName == null) return false;
        String name = normalize(accountName).replaceAll("\\s+", " ");
        String bank = normalize(bankName).replaceAll("\\s+", " ");
        if (name.contains(bank)) return true;
        String shortName = bank.startsWith("بانک ") ? bank.substring(5) : bank;
        return shortName.length() >= 3 && name.contains(shortName);
    }

    // ------------------------------------------------------------------------------------------
    // Numbers
    // ------------------------------------------------------------------------------------------

    private static List<Num> findNumbers(String text) {
        List<Num> out = new ArrayList<>();
        Matcher m = NUMBER_RE.matcher(text);
        while (m.find()) {
            Num n = new Num();
            n.start = m.start();
            n.end = m.end();
            String whole = m.group(1);
            n.hasComma = whole.indexOf(',') >= 0;
            n.intDigits = whole.replace(",", "");
            String dec = m.group(2);
            if (dec != null && dec.length() > 1) n.decimals = dec.substring(1);
            out.add(n);
        }
        return out;
    }

    private static List<int[]> findExcludedRanges(String text) {
        List<int[]> ranges = new ArrayList<>();
        Matcher d = DATE_RE.matcher(text);
        while (d.find()) ranges.add(new int[] { d.start(), d.end() });
        Matcher t = TIME_RE.matcher(text);
        while (t.find()) ranges.add(new int[] { t.start(), t.end() });
        return ranges;
    }

    private static boolean overlapsAny(Num n, List<int[]> ranges) {
        for (int[] r : ranges) {
            if (n.start < r[1] && n.end > r[0]) return true;
        }
        return false;
    }

    private static boolean nextToMask(String text, Num n) {
        char before = n.start > 0 ? text.charAt(n.start - 1) : ' ';
        char after = n.end < text.length() ? text.charAt(n.end) : ' ';
        return before == '*' || before == '•' || before == '●' || after == '*' || after == '•' || after == '●';
    }

    private static boolean isZero(Num n) {
        for (int i = 0; i < n.intDigits.length(); i++) {
            if (n.intDigits.charAt(i) != '0') return false;
        }
        return true;
    }

    private static boolean validLength(Num n, boolean labeledAsAmount) {
        int digits = n.intDigits.length();
        if (digits > 13) return false;
        // Phone numbers, codes and card prefixes start with 0; real amounts never do.
        if (digits > 1 && n.intDigits.charAt(0) == '0') return false;
        if (!n.hasComma) {
            if (digits >= 12) return false;
            if (digits >= 10 && !labeledAsAmount) return false;
        }
        return true;
    }

    /** Text that precedes the number on the same line (or the previous line when this one starts with the number). */
    private static String windowBefore(String text, int start, int prevEnd) {
        int lineStart = text.lastIndexOf('\n', start - 1) + 1;
        int from = Math.max(lineStart, prevEnd);
        String window = from < start ? text.substring(from, start) : "";
        if (window.trim().isEmpty() && lineStart > 1) {
            int prevLineStart = text.lastIndexOf('\n', lineStart - 2) + 1;
            int from2 = Math.max(prevLineStart, prevEnd);
            int to2 = lineStart - 1;
            if (from2 < to2) window = text.substring(from2, to2);
        }
        if (window.length() > 30) window = window.substring(window.length() - 30);
        return window;
    }

    private static int classifyWindow(String window) {
        int endAmount = bestEnd(window, AMOUNT_LABELS);
        int endBalance = bestEnd(window, BALANCE_LABELS);
        int endFee = bestEnd(window, FEE_LABELS);
        int endOther = bestEnd(window, OTHER_LABELS);
        int best = Math.max(Math.max(endAmount, endBalance), Math.max(endFee, endOther));
        if (best < 0) return LABEL_NONE;
        // On ties the more specific / more "dangerous" label wins: other > balance > fee > amount.
        if (endOther == best) return LABEL_OTHER;
        if (endBalance == best) return LABEL_BALANCE;
        if (endFee == best) return LABEL_FEE;
        return LABEL_AMOUNT;
    }

    private static int bestEnd(String window, String[] labels) {
        int best = -1;
        for (String label : labels) {
            int idx = window.lastIndexOf(label);
            if (idx >= 0) best = Math.max(best, idx + label.length());
        }
        return best;
    }

    private static void readUnit(String text, Num n) {
        int to = Math.min(text.length(), n.end + 30);
        String after = text.substring(n.end, to);
        int nl = after.indexOf('\n');
        if (nl >= 0) after = after.substring(0, nl);
        Matcher u = UNIT_RE.matcher(after);
        if (u.find()) {
            n.multiplier = multiplierOf(u.group(1));
            String unit = u.group(2);
            n.unit = (unit.equals("ریال") || unit.equals("irr") || unit.equals("rial")) ? UNIT_RIAL : UNIT_TOMAN;
            return;
        }
        Matcher mo = MULT_ONLY_RE.matcher(after);
        if (mo.find()) n.multiplier = multiplierOf(mo.group(1));
    }

    private static long multiplierOf(String word) {
        if (word == null) return 1L;
        switch (word) {
            case "هزار": return 1_000L;
            case "میلیون": return 1_000_000L;
            case "میلیارد": return 1_000_000_000L;
            default: return 1L;
        }
    }

    /** +1 when the amount is glued to a plus sign, -1 for a minus sign, 0 otherwise. */
    private static int signOf(String text, int start, int end) {
        char after = end < text.length() ? text.charAt(end) : ' ';
        if (after == '+') return 1;
        if (after == '-' && (end + 1 >= text.length() || Character.isWhitespace(text.charAt(end + 1)))) return -1;
        char before = start > 0 ? text.charAt(start - 1) : ' ';
        if (before == '+') return 1;
        if (before == '-' && (start - 1 == 0 || Character.isWhitespace(text.charAt(start - 2)) || text.charAt(start - 2) == ':')) {
            return -1;
        }
        return 0;
    }

    private static Num chooseAmount(List<Num> nums) {
        // 1) number sitting right after an "amount" word (مبلغ، برداشت، واریز ...).
        //    Prefer one written with thousands separators, then one followed by a currency, then a plain one
        //    (so "انتقال از 5784 / مبلغ 2,500,000" picks the real amount, not the card tail).
        Num withUnit = null;
        Num plain = null;
        for (Num n : nums) {
            if (n.excluded || n.label != LABEL_AMOUNT || !validLength(n, true)) continue;
            if (n.hasComma) return n;
            if (withUnit == null && n.unit != UNIT_NONE) withUnit = n;
            if (plain == null) plain = n;
        }
        if (withUnit != null) return withUnit;
        if (plain != null) return plain;
        // 2) number followed by an explicit currency (ریال / تومان)
        for (Num n : nums) {
            if (usable(n) && n.unit != UNIT_NONE) return n;
        }
        // 3) number written with thousands separators
        for (Num n : nums) {
            if (usable(n) && n.hasComma) return n;
        }
        // 4) number glued to a + / - sign
        for (Num n : nums) {
            if (usable(n) && n.sign != 0) return n;
        }
        return null;
    }

    /** Last resort for fee-only notices ("کسر کارمزد 1,200 ریال"): the fee itself is the transaction. */
    private static Num chooseFeeOnly(List<Num> nums) {
        for (Num n : nums) {
            if (!n.excluded && n.label == LABEL_FEE && validLength(n, false) && (n.unit != UNIT_NONE || n.hasComma)) return n;
        }
        return null;
    }

    private static boolean usable(Num n) {
        if (n.excluded || !validLength(n, false)) return false;
        if (n.label == LABEL_BALANCE || n.label == LABEL_FEE) return false;
        if (n.label == LABEL_OTHER && !n.hasComma) return false;
        return true;
    }

    private static Long toAppAmount(Num n, boolean amountsInRial) {
        try {
            BigDecimal value = new BigDecimal(n.intDigits);
            if (n.multiplier > 1L) {
                if (!n.decimals.isEmpty()) value = new BigDecimal(n.intDigits + "." + n.decimals);
                value = value.multiply(BigDecimal.valueOf(n.multiplier));
            }
            boolean rial = n.unit == UNIT_RIAL || (n.unit == UNIT_NONE && amountsInRial);
            if (rial && value.compareTo(BigDecimal.TEN) < 0) return null;
            value = rial ? value.divide(BigDecimal.TEN, 0, RoundingMode.HALF_UP) : value.setScale(0, RoundingMode.DOWN);
            if (value.signum() <= 0 || value.compareTo(BigDecimal.valueOf(MAX_AMOUNT)) > 0) return null;
            return Long.valueOf(value.longValueExact());
        } catch (ArithmeticException | NumberFormatException e) {
            return null;
        }
    }

    // ------------------------------------------------------------------------------------------
    // Direction
    // ------------------------------------------------------------------------------------------

    private static Boolean keywordDirection(String text) {
        int income1 = firstIndex(text, T1_INCOME);
        int expense1 = firstIndex(text, T1_EXPENSE);
        if (income1 >= 0 || expense1 >= 0) {
            return Boolean.valueOf(income1 >= 0 && (expense1 < 0 || income1 < expense1));
        }
        int income2 = firstIndex(text, T2_INCOME);
        int expense2 = firstIndex(text, T2_EXPENSE);
        if (income2 >= 0 || expense2 >= 0) {
            return Boolean.valueOf(income2 >= 0 && (expense2 < 0 || income2 < expense2));
        }
        return null;
    }

    private static int firstIndex(String text, String[] words) {
        int best = -1;
        for (String w : words) {
            int idx = text.indexOf(w);
            if (idx >= 0 && (best < 0 || idx < best)) best = idx;
        }
        return best;
    }

    private static boolean containsAny(String text, String[] words) {
        for (String w : words) {
            if (text.contains(w)) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------------------------------
    // Card, bank
    // ------------------------------------------------------------------------------------------

    private static String findLast4(String text) {
        Matcher m = LAST4_MASKED.matcher(text);
        if (m.find()) return m.group(1);
        m = LAST4_DASHED.matcher(text);
        if (m.find()) return m.group(1);
        m = LAST4_FULL.matcher(text);
        if (m.find()) return m.group(1);
        m = LAST4_LABEL.matcher(text);
        if (m.find()) return m.group(1);
        return null;
    }

    private static String findBank(String flat) {
        String best = null;
        int bestIdx = -1;
        for (String[] bank : BANKS) {
            int idx = flat.indexOf(bank[0]);
            if (idx >= 0 && (bestIdx < 0 || idx < bestIdx)) {
                best = bank[0];
                bestIdx = idx;
            }
        }
        // "بانک اقتصاد نوین" must not be reported as a shorter bank that is its prefix, etc.
        return best;
    }

    // ------------------------------------------------------------------------------------------
    // Category hints (names must exist in data/model/Categories.kt; verified by a unit test)
    // ------------------------------------------------------------------------------------------

    private static final String BILLS = "قبض\u200cها";
    private static final String SUBSCRIPTIONS = "اشتراک\u200cها";
    private static final String STATIONERY = "کتاب و لوازم\u200cالتحریر";
    private static final String INVEST_PROFIT = "سود سرمایه\u200cگذاری";

    private static final String[][] EXPENSE_RULES = {
            { "خوراک و آشامیدنی", "اسنپ فود", "snappfood", "snapp food", "دلینو", "ریحون", "reyhoon" },
            { "تاکسی اینترنتی", "اسنپ", "snapp", "تپسی", "tapsi", "تاکسی", "ماکسیم" },
            { "بنزین", "بنزین", "جایگاه سوخت", "پمپ", "سوخت" },
            { "پارکینگ و عوارض", "عوارض", "پارکینگ", "آزادراه" },
            { "مالیات و جریمه", "جریمه", "راهور", "مالیات" },
            { BILLS, "قبض", "شرکت توزیع", "آبفا", "فاضلاب" },
            { "اینترنت و موبایل", "ایرانسل", "همراه اول", "رایتل", "مخابرات", "بسته اینترنت", "اینترنت",
                    "سیمکارت", "سیم کارت", "شاتل", "های وب", "irancell" },
            { "شارژ ساختمان", "شارژ ساختمان", "شارژ مجتمع" },
            { "دندانپزشکی", "دندان" },
            { "سلامت و دارو", "داروخانه", "دارو", "درمانگاه", "بیمارستان", "آزمایشگاه", "کلینیک", "پزشک", "دکتر", "مطب" },
            { "بیمه", "بیمه" },
            { "کودک و مدرسه", "مدرسه", "مهدکودک", "مهد کودک" },
            { "آموزش و دوره", "آموزشگاه", "آموزش", "دانشگاه", "کلاس", "دوره" },
            { STATIONERY, "کتاب", "انتشارات", "لوازم التحریر" },
            { SUBSCRIPTIONS, "اشتراک", "netflix", "spotify", "youtube", "فیلیمو", "نماوا" },
            { "خرید آنلاین", "دیجی کالا", "دیجیکالا", "digikala", "باسلام", "خرید اینترنتی", "درگاه", "آمازون",
                    "amazon", "aliexpress", "علی اکسپرس" },
            { "رستوران و کافه", "رستوران", "کافه", "کافی شاپ", "فست فود", "پیتزا", "برگر", "کباب", "چلو", "قنادی" },
            { "سوپرمارکت و خواربار", "سوپر", "هایپر", "فروشگاه زنجیره", "شهروند", "افق کوروش", "میوه", "نانوایی",
                    "لبنیات", "خواربار", "پروتئین", "قصابی" },
            { "تفریح و سرگرمی", "سینما", "تئاتر", "شهربازی", "کنسرت", "بولینگ" },
            { "ورزش و باشگاه", "باشگاه", "ورزش", "استخر" },
            { "آرایشگاه و زیبایی", "آرایشگاه", "سالن زیبایی", "آرایش", "زیبایی" },
            { "پوشاک", "پوشاک", "لباس", "کفش", "مانتو", "پیراهن", "بوتیک" },
            { "خیریه و کمک", "خیریه", "محک", "امداد", "نیکوکاری", "صدقه" },
            { "نگهداری خودرو", "تعمیرگاه", "مکانیکی", "لاستیک", "کارواش", "تعویض روغن", "باتری" },
            { "سفر", "هتل", "هواپیمایی", "پرواز", "علی بابا", "علیبابا", "مسافرتی", "اقامتگاه", "جاباما", "قطار" },
            { "حمل و نقل", "مترو", "اتوبوس", "بی آر تی", "brt" },
            { "اجاره و قسط", "اجاره", "قسط", "وام" }
    };

    private static final String[][] INCOME_RULES = {
            { "حقوق", "حقوق", "دستمزد" },
            { "پاداش و عیدی", "عیدی", "پاداش" },
            { "یارانه و حمایت", "یارانه", "معیشتی", "بهزیستی" },
            { INVEST_PROFIT, "سود سهام", "سود اوراق", "سود صندوق", "سود سرمایه", "سهام", "بورس" },
            { "سود بانکی", "سود" },
            { "اجاره دریافتی", "اجاره" },
            { "بازگشت وجه", "بازگشت", "برگشت", "استرداد", "عودت" },
            { "وام دریافتی", "وام", "تسهیلات" },
            { "فروش", "فروش" },
            { "کمک و هدیه", "هدیه", "کمک" }
    };

    private static String suggestCategory(String flat, boolean income, String chosenWindow) {
        if (!income && chosenWindow != null && chosenWindow.contains("کارمزد")) return "کارمزد بانکی";
        String[][] rules = income ? INCOME_RULES : EXPENSE_RULES;
        for (String[] rule : rules) {
            for (int i = 1; i < rule.length; i++) {
                if (flat.contains(rule[i])) return rule[0];
            }
        }
        return null;
    }

    /** All category names this class can ever suggest (used by tests to guarantee they exist in the app). */
    public static List<String> allSuggestibleCategories(boolean income) {
        List<String> out = new ArrayList<>();
        for (String[] rule : (income ? INCOME_RULES : EXPENSE_RULES)) out.add(rule[0]);
        if (!income) out.add("کارمزد بانکی");
        return out;
    }
}
