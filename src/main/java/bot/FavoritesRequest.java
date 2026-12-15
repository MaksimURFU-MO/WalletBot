package bot;

import model.Currency;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

public record FavoritesRequest(Action action, List<Currency> currencies) {

    public enum Action {
        ADD,
        REMOVE,
        CLEAR
    }

    private static final List<String> ADD_PREFIXES = List.of(
            "следи за",
            "отслеживай",
            "запомни",
            "добавь в избранное",
            "избранное"
    );

    private static final List<String> REMOVE_PREFIXES = List.of(
            "не следи за",
            "перестань следить за",
            "убери из избранного",
            "удали из избранного",
            "убери",
            "удали"
    );

    private static final Set<String> CLEAR_COMMANDS = Set.of(
            "очисти избранное",
            "сбрось избранное",
            "очистить избранное",
            "удали избранное",
            "удалить избранное"
    );

    private static final Set<String> STOP_WORDS = Set.of(
            "и", "а", "также", "из", "избранного", "валюту", "валюты", "валютами", "курсом"
    );

    public static Optional<FavoritesRequest> parse(String text) {
        if (text == null || text.isBlank()) {
            return Optional.empty();
        }
        String lower = text.trim().toLowerCase(Locale.ROOT);

        if (CLEAR_COMMANDS.contains(lower)) {
            return Optional.of(new FavoritesRequest(Action.CLEAR, List.of()));
        }

        for (String prefix : REMOVE_PREFIXES) {
            if (lower.startsWith(prefix)) {
                return Optional.of(new FavoritesRequest(Action.REMOVE, extractCurrencies(lower.substring(prefix.length()))));
            }
        }

        for (String prefix : ADD_PREFIXES) {
            if (lower.startsWith(prefix)) {
                return Optional.of(new FavoritesRequest(Action.ADD, extractCurrencies(lower.substring(prefix.length()))));
            }
        }

        return Optional.empty();
    }

    private static List<Currency> extractCurrencies(String tail) {
        String trimmed = tail.trim();
        if (trimmed.isEmpty()) {
            return List.of();
        }
        String[] tokens = trimmed.split("[\\s,;:.!?]+");
        List<Currency> result = new ArrayList<>();
        for (String token : tokens) {
            if (token.isEmpty() || STOP_WORDS.contains(token)) {
                continue;
            }
            CurrencyAliases.resolve(token).ifPresent(currency -> {
                if (currency != Currency.RUB && !result.contains(currency)) {
                    result.add(currency);
                }
            });
        }
        return result;
    }
}