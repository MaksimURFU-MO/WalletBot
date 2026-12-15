package service;

import model.Currency;

import java.util.Set;

public interface FavoritesRepository {

    boolean add(long chatId, Currency currency);

    boolean remove(long chatId, Currency currency);

    Set<Currency> get(long chatId);

    void clear(long chatId);
}