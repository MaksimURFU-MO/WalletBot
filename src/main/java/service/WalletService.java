package service;

import model.Currency;
import model.Rate;
import java.math.BigDecimal;
import java.math.MathContext;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.*;

public class WalletService {
    private static final MathContext MC = MathContext.DECIMAL64;
    private static final ZoneId MOSCOW = ZoneId.of("Europe/Moscow");
    private static final List<Integer> HORIZONS = List.of(1, 7, 30);
    private static final Set<Currency> ALTERNATIVES = Set.of(Currency.RUB, Currency.USD, Currency.EUR, Currency.CNY);
    private final CurrencyService rates;

    public record Position(Currency currency, BigDecimal amount, BigDecimal valueRub,
                           BigDecimal monthChange, BigDecimal weekChange) {}
    public record Scenario(int days, BigDecimal valueRub, BigDecimal changePercent) {}
    public record Analysis(LocalDate rateDate, BigDecimal totalRub, List<Position> positions,
                           List<Scenario> scenarios, Currency strongest,
                           BigDecimal strongestChange, List<Currency> unavailable) {}
    private record Trend(BigDecimal price, LocalDate date, double dailyLog, BigDecimal weekChange) {
        BigDecimal factor(int days) {
            return BigDecimal.valueOf(Math.exp(dailyLog * days));
        }
        BigDecimal change(int days) {
            return percent(factor(days));
        }
    }

    public WalletService(CurrencyService rates) {
        this.rates = rates;
    }

    public Analysis analyze(Map<Currency, BigDecimal> balances) throws CurrencyException {
        if (balances.isEmpty()) throw new IllegalArgumentException("Кошелёк пуст");
        LocalDate today = LocalDate.now();
        var candidates = EnumSet.copyOf(ALTERNATIVES);
        candidates.addAll(balances.keySet());
        var trends = new EnumMap<Currency, Trend>(Currency.class);
        var unavailable = new ArrayList<Currency>();
        LocalDate rateDate = null;
        for (Currency currency : candidates) {
            try {
                Trend trend = trend(currency, today);
                if (rateDate == null) rateDate = trend.date();
                if (!rateDate.equals(trend.date())) {
                    throw new CurrencyException(CurrencyException.Reason.BAD_DATA, "Даты текущих курсов различаются");
                }
                trends.put(currency, trend);
            } catch (CurrencyException e) {
                if (balances.containsKey(currency)) throw e;
                unavailable.add(currency);
            }
        }

        var positions = new ArrayList<Position>();
        BigDecimal total = BigDecimal.ZERO;
        var ordered = new TreeMap<>(balances);
        for (var entry : ordered.entrySet()) {
            Trend trend = trends.get(entry.getKey());
            BigDecimal value = entry.getValue().multiply(trend.price(), MC);
            total = total.add(value, MC);
            positions.add(new Position(entry.getKey(), entry.getValue(), value, trend.change(30), trend.weekChange()));
        }

        var scenarios = new ArrayList<Scenario>();
        for (int days : HORIZONS) {
            BigDecimal value = BigDecimal.ZERO;
            for (Position position : positions) {
                value = value.add(position.valueRub().multiply(trends.get(position.currency()).factor(days), MC), MC);
            }
            scenarios.add(new Scenario(days, value, percent(value.divide(total, MC))));
        }

        // Сравниваем только валюты, по которым есть данные. RUB — нейтральный сценарий.
        var strongest = trends.entrySet().stream()
                .max(Comparator.<Map.Entry<Currency, Trend>>comparingDouble(e -> e.getValue().dailyLog())
                        .thenComparing(e -> e.getKey() == Currency.RUB))
                .orElseThrow();
        return new Analysis(rateDate, total, List.copyOf(positions), List.copyOf(scenarios),
                strongest.getKey(), strongest.getValue().change(30), List.copyOf(unavailable));
    }

    private Trend trend(Currency currency, LocalDate today) throws CurrencyException {
        Rate current = rates.getRate(currency, today);
        LocalDate currentDate = date(current);
        BigDecimal price = unitPrice(current);
        if (currency == Currency.RUB) return new Trend(price, currentDate, 0, BigDecimal.ZERO);
        Rate month = rates.getRate(currency, today.minusDays(30));
        Rate week = rates.getRate(currency, today.minusDays(7));
        long days = ChronoUnit.DAYS.between(date(month), currentDate);
        long weekDays = ChronoUnit.DAYS.between(date(week), currentDate);
        if (days < 20 || days > 45 || weekDays < 1 || weekDays > 15) {
            throw new CurrencyException(CurrencyException.Reason.BAD_DATA,
                    "Недостаточно исторических данных для " + currency);
        }
        double ratio = price.divide(unitPrice(month), MC).doubleValue();
        double dailyLog = Math.log(ratio) / days;
        if (!Double.isFinite(dailyLog) || !Double.isFinite(Math.exp(dailyLog * 30))) {
            throw new CurrencyException(CurrencyException.Reason.BAD_DATA, "Некорректная динамика " + currency);
        }
        return new Trend(price, currentDate, dailyLog, percent(price.divide(unitPrice(week), MC)));
    }

    private static BigDecimal unitPrice(Rate rate) {
        return rate.value().divide(BigDecimal.valueOf(rate.nominal()), MC);
    }

    private static LocalDate date(Rate rate) throws CurrencyException {
        if (rate.date() == null) throw new CurrencyException(CurrencyException.Reason.BAD_DATA, "Нет даты курса");
        return rate.date().atZone(MOSCOW).toLocalDate();
    }

    private static BigDecimal percent(BigDecimal factor) {
        return factor.subtract(BigDecimal.ONE).multiply(BigDecimal.valueOf(100), MC);
    }
}
