package bot;

import model.Currency;
import model.Rate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import service.*;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class WalletTest {
    @TempDir Path temp;

    static CurrencyService fakeRates() {
        return new CurrencyService() {
            @Override public Rate getRate(Currency currency, LocalDate date) {
                int days = (int) java.time.temporal.ChronoUnit.DAYS.between(date, LocalDate.now());
                BigDecimal price = switch (currency) {
                    case USD -> BigDecimal.valueOf(days == 0 ? 100 : days <= 7 ? 98 : 90);
                    case EUR -> BigDecimal.valueOf(days == 0 ? 110 : days <= 7 ? 115 : 120);
                    case CNY -> BigDecimal.valueOf(days == 0 ? 130 : days <= 7 ? 130 : 130);
                    default -> BigDecimal.ONE;
                };
                return new Rate(currency.name(), currency.name(), price, currency == Currency.CNY ? 10 : 1,
                        date.atStartOfDay().toInstant(ZoneOffset.UTC));
            }
            @Override public BigDecimal convert(BigDecimal amount, Currency from, Currency to) {
                throw new UnsupportedOperationException();
            }
        };
    }

    @Test void parsesAndMerges() {
        var request = WalletRequest.parse("У меня 100 USD, 20,5 EUR, 5000 RUB, 5 USD");
        assertEquals(new BigDecimal("105"), request.balances().get(Currency.USD));
        assertEquals(new BigDecimal("20.5"), request.balances().get(Currency.EUR));
        assertThrows(IllegalArgumentException.class, () -> WalletRequest.parse("у меня 100 USD, -2 EUR"));
        assertThrows(IllegalArgumentException.class, () -> WalletRequest.parse("у меня 100 XYZ"));
        assertThrows(IllegalArgumentException.class, () -> WalletRequest.parse("у меня 100 USD,"));
    }

    @Test void forecastAndNominal() throws Exception {
        var analysis = new WalletService(fakeRates()).analyze(Map.of(
                Currency.USD, new BigDecimal("100"), Currency.EUR, new BigDecimal("20"),
                Currency.RUB, new BigDecimal("5000"), Currency.CNY, new BigDecimal("10")));
        assertEquals(0, new BigDecimal("17330").compareTo(analysis.totalRub()));
        assertEquals(Currency.USD, analysis.strongest());
        assertEquals(3, analysis.scenarios().size());
        assertEquals(30, analysis.scenarios().get(2).days());
        assertTrue(analysis.scenarios().get(2).valueRub().compareTo(analysis.totalRub()) > 0);
    }

    @Test void persistsAndSeparatesChats() {
        Path path = temp.resolve("wallets.txt");
        var repo = new FileWalletRepository(path);
        repo.replace(1, Map.of(Currency.USD, BigDecimal.TEN));
        repo.replace(2, Map.of(Currency.EUR, BigDecimal.ONE));
        var restored = new FileWalletRepository(path);
        assertEquals(Map.of(Currency.USD, BigDecimal.TEN), restored.get(1));
        assertEquals(Map.of(Currency.EUR, BigDecimal.ONE), restored.get(2));
        restored.replace(1, Map.of());
        assertTrue(new FileWalletRepository(path).get(1).isEmpty());
    }

    @Test void handlesCommandsWithoutChangingOldFunctions() {
        var handler = new RateMessageHandler(fakeRates());
        assertTrue(handler.handle(1, "у меня 100 USD, 20 EUR, 5000 RUB").contains("17 200,00"));
        assertTrue(handler.handle(2, "кошелёк").contains("пуст"));
        assertTrue(handler.handle(1, "кошелёк").contains("через неделю"));
        assertTrue(handler.handle(1, "у меня 2 XYZ").contains("❌"));
        assertTrue(handler.handle(1, "кошелёк").contains("100 USD"));
        assertTrue(handler.handle(1, "USD").contains("Курс USD"));
        assertTrue(handler.handle(1, "очистить кошелек").contains("очищен"));
        assertTrue(handler.handle(1, "кошелёк").contains("пуст"));
    }
}
