package bot;

import model.Currency;
import model.Rate;
import service.CurrencyException;
import service.CurrencyService;
import service.FavoritesRepository;
import service.InMemoryFavoritesRepository;
import service.WalletRepository;
import service.InMemoryWalletRepository;
import service.WalletService;
import java.util.Locale;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

public class RateMessageHandler {

    private static final long DEFAULT_CHAT_ID = 0L;

    private static final String HELP =
            "Не понял команду. Введи код валюты (например, USD), запрос на конвертацию (например, 100 USD RUB), " +
                    "курс на дату (например, курс евро на 1 января 2026) или настрой избранное (например, следи за долларом и юанем). " +
                    "Кошелёк: у меня 100 USD, 20 EUR, 5000 RUB; посмотреть — кошелёк.";

    private static final Set<String> FAVORITES_RATE_COMMANDS = Set.of(
            "курс",
            "избранные курсы",
            "⭐ избранные курсы"
    );
    private final WalletMessageHandler walletHandler;
    private final CurrencyService currencyService;
    private final FavoritesRepository favoritesRepository;
    private final ConversionFormatter formatter = new ConversionFormatter();

    public RateMessageHandler(CurrencyService currencyService) {
        this(currencyService, new InMemoryFavoritesRepository());
    }

    public RateMessageHandler(CurrencyService currencyService, FavoritesRepository favoritesRepository) {
        this(currencyService, favoritesRepository, new InMemoryWalletRepository());
    }

    public RateMessageHandler(CurrencyService currencyService, FavoritesRepository favoritesRepository,
                              WalletRepository walletRepository) {
        this.walletHandler = new WalletMessageHandler(walletRepository, new WalletService(currencyService));
        this.currencyService = currencyService;
        this.favoritesRepository = favoritesRepository;
    }

    public String handle(String text) {
        return handle(DEFAULT_CHAT_ID, text);
    }

    public String handle(long chatId, String text) {
        String input = text == null ? "" : text.trim();

        String walletAnswer = walletHandler.handle(chatId, input);
        if (walletAnswer != null) return walletAnswer;

        Optional<FavoritesRequest> favoritesRequest = FavoritesRequest.parse(input);
        if (favoritesRequest.isPresent()) {
            return handleFavoritesCommand(chatId, favoritesRequest.get());
        }

        if (FAVORITES_RATE_COMMANDS.contains(input.toLowerCase(Locale.ROOT))) {
            return handleFavoritesRates(chatId);
        }

        Optional<RateOnDateRequest> rateOnDate = RateOnDateRequest.parse(input);
        if (rateOnDate.isPresent()) {
            return handleRateOnDate(rateOnDate.get());
        }

        Optional<ConversionRequest> conversion = ConversionRequest.parse(input);
        if (conversion.isPresent()) {
            return handleConversion(conversion.get());
        }

        Optional<Currency> currency = Currency.fromCode(input);
        if (currency.isPresent()) {
            return handleSingleRate(currency.get());
        }

        return HELP;
    }

    private String handleFavoritesCommand(long chatId, FavoritesRequest req) {
        if (req.action() == FavoritesRequest.Action.CLEAR) {
            favoritesRepository.clear(chatId);
            return "🗑 Список избранных валют очищен.";
        }

        if (req.currencies().isEmpty()) {
            return "❌ Не удалось распознать валюты. Пример: следи за долларом и юанем";
        }

        if (req.action() == FavoritesRequest.Action.ADD) {
            for (Currency currency : req.currencies()) {
                favoritesRepository.add(chatId, currency);
            }
            return "✅ Избранные валюты: " + formatCurrencyList(favoritesRepository.get(chatId)) +
                    "\nТеперь отправь «курс», чтобы сразу увидеть их значения.";
        }

        for (Currency currency : req.currencies()) {
            favoritesRepository.remove(chatId, currency);
        }
        Set<Currency> remaining = favoritesRepository.get(chatId);
        if (remaining.isEmpty()) {
            return "✅ Валюты удалены. Список избранного теперь пуст.";
        }
        return "✅ Обновлённый список избранного: " + formatCurrencyList(remaining);
    }

    private String handleFavoritesRates(long chatId) {
        Set<Currency> favorites = favoritesRepository.get(chatId);
        if (favorites.isEmpty()) {
            return "Список избранных валют пуст. Напиши, например: следи за долларом и юанем";
        }

        StringBuilder sb = new StringBuilder("📊 Курсы избранных валют:\n");
        for (Currency currency : favorites) {
            try {
                Rate rate = currencyService.getRate(currency);
                sb.append(String.format("• %s (%s): %s руб. за %d ед.\n",
                        rate.code(),
                        rate.name(),
                        rate.value().toPlainString(),
                        rate.nominal()));
            } catch (CurrencyException e) {
                sb.append(String.format("• %s: ошибка получения курса (%s)\n",
                        currency.name(),
                        e.getMessage()));
            }
        }
        return sb.toString().trim();
    }

    private String formatCurrencyList(Set<Currency> currencies) {
        return currencies.stream()
                .map(Enum::name)
                .collect(Collectors.joining(", "));
    }

    private String handleRateOnDate(RateOnDateRequest req) {
        if (req.date().isAfter(LocalDate.now())) {
            return "❌ Нельзя узнать курс на будущую дату.";
        }
        try {
            Rate rate = currencyService.getRate(req.currency(), req.date());
            return String.format("Курс %s (%s) на %s (фактическая дата ЦБ: %s): %s руб. за %d ед.",
                    rate.code(),
                    rate.name(),
                    formatter.date(req.date()),
                    formatter.date(rate.date()),
                    rate.value().toPlainString(),
                    rate.nominal());
        } catch (CurrencyException e) {
            return "❌ Ошибка: " + e.getMessage();
        }
    }

    private String handleConversion(ConversionRequest req) {
        try {
            BigDecimal result = currencyService.convert(req.amount(), req.from(), req.to());
            Rate toRate = currencyService.getRate(req.to());
            return formatter.conversion(req.amount(), req.from(), req.to(), result, toRate.date());
        } catch (CurrencyException e) {
            if (e.getReason() == CurrencyException.Reason.UNKNOWN_CURRENCY) {
                return "❌ Ошибка: " + e.getMessage();
            }
            return "❌ Ошибка сервиса: " + e.getMessage();
        }
    }

    private String handleSingleRate(Currency currency) {
        try {
            Rate rate = currencyService.getRate(currency);
            return String.format("Курс %s (%s): %s руб. за %d ед.",
                    rate.code(), rate.name(), rate.value().toPlainString(), rate.nominal());
        } catch (CurrencyException e) {
            if (e.getReason() == CurrencyException.Reason.UNKNOWN_CURRENCY) {
                return "Валюта " + currency.name() + " не найдена.";
            }
            return "Ошибка получения данных из сети: " + e.getMessage();
        }
    }
}