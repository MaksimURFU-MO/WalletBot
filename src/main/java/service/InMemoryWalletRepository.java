package service;

import model.Currency;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

public class InMemoryWalletRepository implements WalletRepository {
    private final Map<Long, Map<Currency, BigDecimal>> wallets = new HashMap<>();

    @Override
    public synchronized Map<Currency, BigDecimal> get(long chatId) {
        return wallets.getOrDefault(chatId, Map.of());
    }

    @Override
    public synchronized void replace(long chatId, Map<Currency, BigDecimal> balances) {
        if (balances.isEmpty()) wallets.remove(chatId);
        else wallets.put(chatId, Map.copyOf(balances));
    }
}
