package service;

import model.Currency;
import java.math.BigDecimal;
import java.util.Map;

public interface WalletRepository {
    Map<Currency, BigDecimal> get(long chatId);
    void replace(long chatId, Map<Currency, BigDecimal> balances);
}
