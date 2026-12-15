package bot;

import model.Currency;
import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.Map;
import java.util.regex.Pattern;

/** Разбирает полную замену состава кошелька. */
public record WalletRequest(Map<Currency, BigDecimal> balances) {
    private static final Pattern PREFIX =
            Pattern.compile("^у\\s+меня(?:\\s+есть)?(?:\\s*:\\s*|\\s+|$)",
                    Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern ITEM =
            Pattern.compile("(\\d{1,15}(?:[.,]\\d{1,4})?)\\s+([\\p{L}]+)",
                    Pattern.UNICODE_CHARACTER_CLASS);

    public WalletRequest {
        balances = Map.copyOf(balances);
    }

    public static boolean matches(String input) {
        return PREFIX.matcher(input).find();
    }

    public static WalletRequest parse(String input) {
        var prefix = PREFIX.matcher(input);
        if (!prefix.find()) throw new IllegalArgumentException("Укажи: у меня 100 USD, 20 EUR, 5000 RUB");
        String rest = input.substring(prefix.end()).trim();

        var result = new EnumMap<Currency, BigDecimal>(Currency.class);
        // Запятая между цифрами — дробная часть, после кода валюты , разделитель.
        for (String part : rest.split("[;]|(?<=[\\p{L}])\\s*,", -1)) {
            var item = ITEM.matcher(part.trim());

            if (!item.matches()) throw new IllegalArgumentException("Неверная сумма или валюта: " + part);
            Currency currency = CurrencyAliases.resolve(item.group(2))
                    .orElseThrow(() -> new IllegalArgumentException("Неизвестная валюта: " + item.group(2)));
            BigDecimal amount = new BigDecimal(item.group(1).replace(',', '.'));
            if (amount.signum() <= 0) throw new IllegalArgumentException("Сумма должна быть больше нуля");
            result.merge(currency, amount, BigDecimal::add);
        }
        return new WalletRequest(result);
    }
}
