package app;

import bot.RateMessageHandler;
import client.CachedRateSource;
import client.CbrApiClient;
import client.RateSource;
import service.CbrCurrencyService;
import service.CurrencyService;
import service.FavoritesRepository;
import service.FileFavoritesRepository;
import service.FileWalletRepository;

import java.nio.file.Path;
import java.time.Duration;

public final class AppFactory {

    private static final Duration CACHE_TTL = Duration.ofHours(1);
    private static final Path FAVORITES_FILE = Path.of("data", "favorites.txt");

    private AppFactory() {
    }

    public static RateMessageHandler createHandler() {
        RateSource apiClient = new CbrApiClient();
        RateSource cachedSource = new CachedRateSource(apiClient, CACHE_TTL);
        CurrencyService service = new CbrCurrencyService(cachedSource);
        FavoritesRepository favorites = new FileFavoritesRepository(FAVORITES_FILE);
        return new RateMessageHandler(service, favorites, new FileWalletRepository(Path.of("data", "wallets.txt")));
    }
}