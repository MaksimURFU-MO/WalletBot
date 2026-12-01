package bot;

import model.Currency;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Locale;

public class ConversionFormatter {

    private static final DecimalFormatSymbols SYMBOLS = new DecimalFormatSymbols(Locale.ROOT);

    static {
        SYMBOLS.setGroupingSeparator(' ');
        SYMBOLS.setDecimalSeparator(',');
    }

    private static final DecimalFormatSymbols SYMBOLS = new DecimalFormatSymbols(Locale.ROOT);

    static {
        SYMBOLS.setGroupingSeparator(' ');
        SYMBOLS.setDecimalSeparator(',');
    }

    private static DecimalFormat format(int decimals, boolean keepTrailingZeros) {
        String fraction = (keepTrailingZeros ? "0" : "#").repeat(decimals);
        DecimalFormat f = new DecimalFormat("#,##0" + (decimals > 0 ? "." + fraction : ""),SYMBOLS);
        f.setRoundingMode(RoundingMode.HALF_UP);
        return f;
    }

    public String money(BigDecimal value) {
        boolean tiny = value.signum() != 0 && value.abs().compareTo(BigDecimal.ONE) < 0;
        return format(tiny ? 4 : 2, true).format(value);
    }

    public String amount(BigDecimal value) {
        return format(4, false).format(value);
    }

    public String rate(BigDecimal value) {
        return format(4, true).format(value);
    }

    public String date(Instant instant) {
        return DateFormats.DISPLAY_MOSCOW.format(instant);
    }

    public String date(LocalDate date) {
        return DateFormats.DISPLAY.format(date);
    }

    public String conversion(BigDecimal amount, Currency from, Currency to, BigDecimal result, Instant date) {
        return "💱 " + amount(amount) + " " + from + " = " + money(result) + " " + to
                + "\n\nКурсы ЦБ РФ на " + date(date);
    }
}