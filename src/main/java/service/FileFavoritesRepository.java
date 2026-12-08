package service;

import model.Currency;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Set;

/**
 * Избранное в памяти, которое после каждого изменения сохраняется в файл.
 * Формат файла: одна строка на чат, например "123456789=USD,CNY".
 */
public class FileFavoritesRepository implements FavoritesRepository {

    private final InMemoryFavoritesRepository memory = new InMemoryFavoritesRepository();
    private final Path file;

    public FileFavoritesRepository(Path file) {
        this.file = file;
        load();
    }

    @Override
    public synchronized boolean add(long chatId, Currency currency) {
        boolean changed = memory.add(chatId, currency);
        if (changed) {
            save();
        }
        return changed;
    }

    @Override
    public synchronized boolean remove(long chatId, Currency currency) {
        boolean changed = memory.remove(chatId, currency);
        if (changed) {
            save();
        }
        return changed;
    }

    @Override
    public Set<Currency> get(long chatId) {
        return memory.get(chatId);
    }

    @Override
    public synchronized void clear(long chatId) {
        memory.clear(chatId);
        save();
    }

    private void load() {
        if (!Files.exists(file)) {
            return;
        }
        try {
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                parseLine(line);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Не удалось прочитать файл избранного: " + file, e);
        }
    }

    private void parseLine(String line) {
        int eq = line.indexOf('=');
        if (eq <= 0) {
            return;
        }
        long chatId;
        try {
            chatId = Long.parseLong(line.substring(0, eq).trim());
        } catch (NumberFormatException e) {
            return;
        }
        for (String name : line.substring(eq + 1).split(",")) {
            try {
                memory.add(chatId, Currency.valueOf(name.trim()));
            } catch (IllegalArgumentException ignored) {
                // неизвестная валюта в файле пропускается
            }
        }
    }

    private void save() {
        StringBuilder text = new StringBuilder();
        memory.snapshot().forEach((chatId, set) -> {
            text.append(chatId).append('=');
            text.append(String.join(",", set.stream().map(Enum::name).toList()));
            text.append('\n');
        });
        try {
            if (file.getParent() != null) {
                Files.createDirectories(file.getParent());
            }
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.writeString(tmp, text.toString(), StandardCharsets.UTF_8);
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new UncheckedIOException("Не удалось сохранить избранное: " + file, e);
        }
    }
}