package client;

import model.Currency;
import model.Rate;
import service.CurrencyException;
import service.CurrencyException.Reason;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.Optional;

public class CbrApiClient implements RateSource {

    public static final URI DEFAULT_URI = URI.create("https://www.cbr-xml-daily.ru/daily_json.js");
    private static final String ARCHIVE_TEMPLATE = "https://www.cbr-xml-daily.ru/archive/%s/daily_json.js";
    private static final DateTimeFormatter ARCHIVE_FORMAT = DateTimeFormatter.ofPattern("yyyy/MM/dd");
    private static final Duration TIMEOUT = Duration.ofSeconds(10);
    private static final int MAX_FALLBACK_DAYS = 7;

    private final HttpClient httpClient;
    private final URI uri;
    private final RatesParser parser;

    public CbrApiClient() {
        this(
                HttpClient.newBuilder().connectTimeout(TIMEOUT).build(),
                DEFAULT_URI,
                new CbrJsonParser()
        );
    }

    public CbrApiClient(HttpClient httpClient, URI uri) {
        this(httpClient, uri, new CbrJsonParser());
    }

    public CbrApiClient(HttpClient httpClient, URI uri, RatesParser parser) {
        this.httpClient = httpClient;
        this.uri = uri;
        this.parser = parser;
    }

    @Override
    public Map<Currency, Rate> fetch(LocalDate date) throws CurrencyException {
        if (date == null || !date.isBefore(LocalDate.now())) {
            return load(uri).orElseThrow(() ->
                    new CurrencyException(Reason.SOURCE_UNAVAILABLE, "ЦБ вернул статус 404"));
        }

        // В выходные и праздники архив ЦБ может не иметь файла за этот день (404):
        // берём ближайший предыдущий день, за который файл есть.
        for (int i = 0; i <= MAX_FALLBACK_DAYS; i++) {
            Optional<Map<Currency, Rate>> rates = load(archiveUri(date.minusDays(i)));
            if (rates.isPresent()) {
                return rates.get();
            }
        }
        throw new CurrencyException(Reason.SOURCE_UNAVAILABLE, "Архив курсов на дату " + date + " не найден");
    }

    private static URI archiveUri(LocalDate date) {
        return URI.create(String.format(ARCHIVE_TEMPLATE, date.format(ARCHIVE_FORMAT)));
    }

    /**
     * Пустой Optional значит «по этому адресу данных нет» (404). Любой другой сбой это исключение.
     */
    private Optional<Map<Currency, Rate>> load(URI target) throws CurrencyException {
        HttpResponse<String> response = send(target);
        int status = response.statusCode();
        if (status == 404) {
            return Optional.empty();
        }
        if (status != 200) {
            throw new CurrencyException(Reason.SOURCE_UNAVAILABLE, "ЦБ вернул статус " + status);
        }
        return Optional.of(parser.parse(response.body()));
    }

    private HttpResponse<String> send(URI target) throws CurrencyException {
        HttpRequest request = HttpRequest.newBuilder(target)
                .timeout(TIMEOUT)
                .GET()
                .build();
        try {
            return httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new CurrencyException(Reason.SOURCE_UNAVAILABLE, "Ошибка сети при обращении к ЦБ", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new CurrencyException(Reason.SOURCE_UNAVAILABLE, "Запрос к ЦБ прерван", e);
        }
    }
}