package bot;

import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.ReplyKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.KeyboardRow;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

public class CurrencyBot extends TelegramLongPollingBot {

    private final RateMessageHandler handler;

    public CurrencyBot(RateMessageHandler handler) {
        this.handler = handler;
    }

    @Override
    public void onUpdateReceived(Update update) {
        if (update.hasMessage() && update.getMessage().hasText()) {
            String messageText = update.getMessage().getText().trim();
            long chatId = update.getMessage().getChatId();

            if (messageText.equalsIgnoreCase("/start")) {
                sendStartMessage(chatId);
            } else {
                sendMessage(chatId, handler.handle(chatId, messageText));
            }
        }
    }

    private void sendStartMessage(long chatId) {
        SendMessage message = new SendMessage();
        message.setChatId(String.valueOf(chatId));
        message.setText("""
                Привет! Я WalletBot, бот для курсов валют и валютного кошелька. Выбери валюту ниже или напиши запрос, например:
                • 100 USD RUB
                • курс евро на 1 января 2026
                • следи за долларом и юанем — а затем нажми «⭐ Избранные курсы»
                • у меня 100 USD, 20 EUR, 5000 RUB — сохранить и проанализировать кошелёк
                • кошелёк — посмотреть прогноз; очистить кошелёк — удалить суммы""");

        ReplyKeyboardMarkup keyboardMarkup = new ReplyKeyboardMarkup();
        keyboardMarkup.setResizeKeyboard(true);
        List<KeyboardRow> keyboard = new ArrayList<>();

        KeyboardRow favoritesRow = new KeyboardRow();
        favoritesRow.add("⭐ Избранные курсы");
        keyboard.add(favoritesRow);

        KeyboardRow walletRow = new KeyboardRow();
        walletRow.add("💰 Кошелёк");
        keyboard.add(walletRow);

        // Первый ряд валют
        KeyboardRow row1 = new KeyboardRow();
        row1.add("USD");
        row1.add("EUR");
        row1.add("CNY");
        keyboard.add(row1);

        // Второй ряд валют
        KeyboardRow row2 = new KeyboardRow();
        row2.add("GBP");
        row2.add("JPY");
        row2.add("CHF");
        keyboard.add(row2);

        // Третий ряд валют
        KeyboardRow row3 = new KeyboardRow();
        row3.add("KZT");
        row3.add("TRY");
        row3.add("CAD");
        keyboard.add(row3);

        keyboardMarkup.setKeyboard(keyboard);
        message.setReplyMarkup(keyboardMarkup);

        try {
            execute(message);
        } catch (TelegramApiException e) {
            e.printStackTrace();
        }
    }

    private void sendMessage(long chatId, String text) {
        SendMessage message = new SendMessage();
        message.setChatId(String.valueOf(chatId));
        for (int start = 0; start < text.length();) {
            int end = Math.min(start + 4000, text.length());
            if (end < text.length()) {
                int newline = text.lastIndexOf('\n', end);
                if (newline > start) end = newline + 1;
                else if (Character.isHighSurrogate(text.charAt(end - 1))) end--;
            }
            message.setText(text.substring(start, end));
            try {
                execute(message);
            } catch (TelegramApiException e) {
                e.printStackTrace();
                return;
            }
            start = end;
        }
    }

    private String getConfigValue(String key) {
        Properties properties = new Properties();
        try (InputStream input = getClass().getClassLoader().getResourceAsStream("Token.properties")) {
            if (input == null) {
                System.err.println("Ошибка: файл Token.properties не найден в папке resources!");
                return "";
            }
            properties.load(input);
            return properties.getProperty(key);
        } catch (Exception ex) {
            System.err.println("Ошибка при чтении Token.properties: " + ex.getMessage());
            return "";
        }
    }

    @Override
    public String getBotUsername() {
        return getConfigValue("bot.username");
    }

    @Override
    public String getBotToken() {
        return getConfigValue("bot.token");
    }
}