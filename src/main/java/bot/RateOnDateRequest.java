package bot;

import model.Currency;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.Month;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.Optional;

public record RateOnDateRequest(Currency currency, LocalDate date) {

    public static Optional<RateOnDateRequest> parse(String input) {
        if (input == null || input.isBlank()) {
            return Optional.empty();
        }

        String normalized = input.trim().toLowerCase(Locale.ROOT);
        if (!normalized.startsWith("курс ")) {
            return Optional.empty();
        }

        String rest = normalized.substring("курс ".length()).trim();
        String[] parts = rest.split("\\s+");
        if (parts.length < 2) {
            return Optional.empty();
        }

        Optional<Currency> currency = CurrencyAliases.resolve(parts[0]);
        if (currency.isEmpty()) {
            return Optional.empty();
        }

        int dateStartIdx = (parts.length > 2 && parts[1].equals("на")) ? 2 : 1;
        Optional<LocalDate> date = parseDate(parts, dateStartIdx);
        if (date.isEmpty()) {
            return Optional.empty();
        }

        return Optional.of(new RateOnDateRequest(currency.get(), date.get()));
    }

    private static Optional<LocalDate> parseDate(String[] parts, int startIdx) {
        int remaining = parts.length - startIdx;
        if (remaining == 1) {
            String single = parts[startIdx];
            try {
                return Optional.of(LocalDate.parse(single, DateFormats.INPUT_DOT));
            } catch (DateTimeParseException ignored) {
            }
            try {
                return Optional.of(LocalDate.parse(single, DateTimeFormatter.ISO_LOCAL_DATE));
            } catch (DateTimeParseException ignored) {
            }
            return Optional.empty();
        }

        if (remaining >= 3) {
            try {
                int day = Integer.parseInt(parts[startIdx]);
                Optional<Month> month = RussianMonths.find(parts[startIdx + 1]);
                String yearToken = parts[startIdx + 2].replaceAll("[^0-9]", "");
                if (month.isEmpty() || yearToken.length() != 4) {
                    return Optional.empty();
                }
                int year = Integer.parseInt(yearToken);
                return Optional.of(LocalDate.of(year, month.get(), day));
            } catch (NumberFormatException | DateTimeException e) {
                return Optional.empty();
            }
        }

        return Optional.empty();
    }
}