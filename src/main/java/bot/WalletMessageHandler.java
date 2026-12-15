package bot;

import model.Currency;
import service.*;

import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class WalletMessageHandler {

    private static final Set<String> REPORT = Set.of(
            "кошелек",
            "портфель",
            "прогноз",
            "💰 кошелек"
    );

    private final WalletRepository repository;
    private final WalletService service;
    private final ConversionFormatter formatter =
            new ConversionFormatter();

    public WalletMessageHandler(
            WalletRepository repository,
            WalletService service
    ) {
        this.repository = repository;
        this.service = service;
    }

    // null — сообщение относится к другой функции бота.
    public String handle(long chatId, String input) {
        String command = input
                .toLowerCase(Locale.ROOT)
                .replace('ё', 'е');

        if (WalletRequest.matches(input)) {
            try {
                var request = WalletRequest.parse(input);
                repository.replace(chatId, request.balances());

                return "✅ Запомнил состав портфеля.\n\n"
                        + report(chatId);

            } catch (IllegalArgumentException e) {
                return "❌ " + e.getMessage()
                        + "\nПример: у меня 100 USD, 20 EUR, 5000 RUB";

            } catch (UncheckedIOException e) {
                return "❌ Не удалось сохранить кошелёк. "
                        + "Прежние суммы не изменены.";
            }
        }

        if (REPORT.contains(command) || "/wallet".equals(command)) {
            return report(chatId);
        }

        if ("очистить кошелек".equals(command)) {
            try {
                repository.replace(chatId, Map.of());
                return "🗑 Кошелёк очищен.";

            } catch (UncheckedIOException e) {
                return "❌ Не удалось очистить кошелёк.";
            }
        }

        return null;
    }

    private String report(long chatId) {
        var balances = repository.get(chatId);

        if (balances.isEmpty()) {
            return "Пока портфель пуст. Запиши его сообщением, например:\n"
                    + "у меня 100 USD, 20 EUR, 5000 RUB";
        }

        try {
            var analysis = service.analyze(balances);

            var out = new StringBuilder("💰 Твой портфель — ")
                    .append(formatter.money(analysis.totalRub()))
                    .append(" RUB\n");

            out.append("\nСейчас (по курсам ЦБ на ")
                    .append(formatter.date(analysis.rateDate()))
                    .append("):\n");

            for (var position : analysis.positions()) {
                out.append("• ")
                        .append(formatter.amount(position.amount()))
                        .append(" ")
                        .append(position.currency())
                        .append(" — ")
                        .append(formatter.money(position.valueRub()))
                        .append(" RUB\n");
            }

            out.append(
                    "\nЕсли курсы будут меняться примерно так же, "
                            + "как за последний месяц:\n"
            );

            for (var scenario : analysis.scenarios()) {
                String horizon = switch (scenario.days()) {
                    case 1 -> "завтра";
                    case 7 -> "через неделю";
                    default -> "через месяц";
                };

                out.append("• ")
                        .append(horizon)
                        .append(" — ")
                        .append(formatter.money(scenario.valueRub()))
                        .append(" RUB (")
                        .append(signed(scenario.changePercent()))
                        .append(")\n");
            }

            out.append("\nПо валютам:\n");

            for (var position : analysis.positions()) {
                out.append("• ")
                        .append(position.currency())
                        .append(": за месяц ")
                        .append(signed(position.monthChange()))
                        .append(", за неделю ")
                        .append(signed(position.weekChange()))
                        .append(". ");

                if (position.currency() == Currency.RUB) {
                    out.append(
                            "Рублёвый резерв полезен для расходов в RUB."
                    );

                } else if (
                        position.monthChange().signum() > 0
                                && position.weekChange().signum() < 0
                                || position.monthChange().signum() < 0
                                && position.weekChange().signum() > 0
                ) {
                    out.append(
                            "Динамика за неделю и месяц разная, "
                                    + "поэтому с обменом лучше не спешить."
                    );

                } else if (position.monthChange().signum() < 0) {
                    out.append(
                            "Можно пересмотреть долю, если эта валюта "
                                    + "не нужна для ближайших расходов."
                    );

                } else {
                    out.append(
                            "По этой динамике срочного повода менять "
                                    + "валюту не видно."
                    );
                }

                out.append('\n');
            }

            out.append("\nДля сравнения модель выделяет ")
                    .append(analysis.strongest())
                    .append(" (")
                    .append(signed(analysis.strongestChange()))
                    .append(" за месяц). Это только сравнение прошлой "
                            + "динамики, а не обещание роста.");

            var weaker = analysis.positions()
                    .stream()
                    .filter(position ->
                            position.currency() != analysis.strongest()
                                    && position.currency() != Currency.RUB
                                    && position.monthChange().signum() < 0
                                    && position.weekChange().signum() <= 0
                    )
                    .min(
                            java.util.Comparator.comparing(
                                    WalletService.Position::monthChange
                            )
                    );

            weaker.ifPresent(position ->
                    out.append(
                                    "\nЕсли думаешь об обмене, сравни "
                                            + "комиссии и курсы для "
                                            + "частичного обмена "
                            )
                            .append(position.currency())
                            .append(" на ")
                            .append(analysis.strongest())
                            .append(
                                    ". Оставить валюту тоже разумно, "
                                            + "если она понадобится для расходов."
                            )
            );

            if (!analysis.unavailable().isEmpty()) {
                out.append("\nДля сравнения не хватило данных по: ")
                        .append(analysis.unavailable());
            }

            out.append(
                    "\n\nРасчёт условный: он продолжает недавнюю "
                            + "динамику курса и не предсказывает рынок "
                            + "наверняка. Учти свои планы и комиссии."
            );

            return out.toString().trim();

        } catch (CurrencyException e) {
            var out = new StringBuilder("💰 Твой портфель:\n");

            new java.util.TreeMap<>(balances).forEach(
                    (currency, amount) ->
                            out.append("• ")
                                    .append(formatter.amount(amount))
                                    .append(" ")
                                    .append(currency)
                                    .append('\n')
            );

            out.append(
                    "\nПока не удалось получить курсы для расчёта. "
                            + "Суммы сохранены; попробуй ещё раз позже."
            );

            return out.toString().trim();
        }
    }

    private String signed(BigDecimal value) {
        return (value.signum() > 0 ? "+" : "")
                + formatter.money(value)
                + "%";
    }
}