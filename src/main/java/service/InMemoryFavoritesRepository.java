package service;

import model.Currency;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class InMemoryFavoritesRepository implements FavoritesRepository {

    private final ConcurrentHashMap<Long, Set<Currency>> storage = new ConcurrentHashMap<>();

    @Override
    public boolean add(long chatId, Currency currency) {
        if (currency == null || currency == Currency.RUB) {
            return false;
        }
        Set<Currency> set = storage.computeIfAbsent(chatId, id -> Collections.synchronizedSet(new LinkedHashSet<>()));
        return set.add(currency);
    }

    @Override
    public boolean remove(long chatId, Currency currency) {
        Set<Currency> set = storage.get(chatId);
        if (set == null) {
            return false;
        }
        boolean removed = set.remove(currency);
        if (set.isEmpty()) {
            storage.remove(chatId, set);
        }
        return removed;
    }

    @Override
    public Set<Currency> get(long chatId) {
        Set<Currency> set = storage.get(chatId);
        if (set == null) {
            return Set.of();
        }
        synchronized (set) {
            return Set.copyOf(new LinkedHashSet<>(set));
        }
    }

    @Override
    public void clear(long chatId) {
        storage.remove(chatId);
    }

    Map<Long, Set<Currency>> snapshot() {
        Map<Long, Set<Currency>> copy = new LinkedHashMap<>();
        storage.forEach((chatId, set) -> {
            synchronized (set) {
                if (!set.isEmpty()) {
                    copy.put(chatId, new LinkedHashSet<>(set));
                }
            }
        });
        return copy;
    }
}