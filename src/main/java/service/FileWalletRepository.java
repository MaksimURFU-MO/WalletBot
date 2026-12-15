package service;

import model.Currency;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.file.*;
import java.util.*;

/** Один кошелёк на чат; запись через временный файл. */
public class FileWalletRepository implements WalletRepository {
    private final Path file;
    private Map<Long, Map<Currency, BigDecimal>> wallets = new HashMap<>();

    public FileWalletRepository(Path file) {
        this.file = file;
        if (!Files.exists(file)) return;
        try {
            for (String line : Files.readAllLines(file)) {
                if (line.isBlank()) continue;
                String[] fields = line.split("=", 2);
                long id = Long.parseLong(fields[0]);
                var balances = new EnumMap<Currency, BigDecimal>(Currency.class);
                for (String pair : fields[1].split(",")) {
                    String[] item = pair.split(":", 2);
                    BigDecimal amount = new BigDecimal(item[1]);
                    if (amount.signum() <= 0) throw new IllegalArgumentException("Неверный баланс");
                    balances.put(Currency.valueOf(item[0]), amount);
                }
                wallets.put(id, Map.copyOf(balances));
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Не удалось прочитать кошельки", e);
        } catch (RuntimeException e) {
            throw new IllegalStateException("Некорректный файл кошельков", e);
        }
    }

    @Override
    public synchronized Map<Currency, BigDecimal> get(long chatId) {
        return wallets.getOrDefault(chatId, Map.of());
    }

    @Override
    public synchronized void replace(long chatId, Map<Currency, BigDecimal> balances) {
        var updated = new HashMap<>(wallets);
        if (balances.isEmpty()) updated.remove(chatId);
        else updated.put(chatId, Map.copyOf(balances));
        var text = new StringBuilder();
        updated.forEach((id, amounts) -> {
            var items = new StringJoiner(",");
            amounts.forEach((currency, amount) -> items.add(currency + ":" + amount.toPlainString()));
            text.append(id).append('=').append(items).append('\n');
        });
        try {
            Path target = file.toAbsolutePath();
            Files.createDirectories(target.getParent());
            Path tmp = Files.createTempFile(target.getParent(), "wallet-", ".tmp");
            try {
                Files.writeString(tmp, text);
                try {
                    Files.move(tmp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } catch (AtomicMoveNotSupportedException e) {
                    Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
                }
            } finally {
                Files.deleteIfExists(tmp);
            }
            wallets = updated;
        } catch (IOException e) {
            throw new UncheckedIOException("Не удалось сохранить кошельки", e);
        }
    }
}
