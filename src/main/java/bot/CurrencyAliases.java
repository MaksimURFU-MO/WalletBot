package bot;

import model.Currency;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;

final class CurrencyAliases {

    private static final Map<String, Currency> ALIASES = Map.ofEntries(
            Map.entry("доллар", Currency.USD),
            Map.entry("доллара", Currency.USD),
            Map.entry("доллары", Currency.USD),
            Map.entry("долларом", Currency.USD),
            Map.entry("евро", Currency.EUR),
            Map.entry("юань", Currency.CNY),
            Map.entry("юаня", Currency.CNY),
            Map.entry("юанем", Currency.CNY),
            Map.entry("фунт", Currency.GBP),
            Map.entry("фунта", Currency.GBP),
            Map.entry("фунтом", Currency.GBP),
            Map.entry("иена", Currency.JPY),
            Map.entry("иены", Currency.JPY),
            Map.entry("иеной", Currency.JPY),
            Map.entry("йена", Currency.JPY),
            Map.entry("йены", Currency.JPY),
            Map.entry("йеной", Currency.JPY),
            Map.entry("франк", Currency.CHF),
            Map.entry("франка", Currency.CHF),
            Map.entry("франком", Currency.CHF),
            Map.entry("лира", Currency.TRY),
            Map.entry("лиры", Currency.TRY),
            Map.entry("лирой", Currency.TRY),
            Map.entry("тенге", Currency.KZT),
            Map.entry("рубль", Currency.RUB),
            Map.entry("рубля", Currency.RUB),
            Map.entry("рублем", Currency.RUB),
            Map.entry("рублём", Currency.RUB)
    );

    private CurrencyAliases() {
    }

    static Optional<Currency> resolve(String word) {
        if (word == null) {
            return Optional.empty();
        }
        Optional<Currency> byCode = Currency.fromCode(word);
        if (byCode.isPresent()) {
            return byCode;
        }
        return Optional.ofNullable(ALIASES.get(word.trim().toLowerCase(Locale.ROOT)));
    }
}