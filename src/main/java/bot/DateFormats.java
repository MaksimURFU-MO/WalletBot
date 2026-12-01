package bot;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;


final class DateFormats {

    static final ZoneId MOSCOW = ZoneId.of("Europe/Moscow");

    static final DateTimeFormatter DISPLAY = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    static final DateTimeFormatter DISPLAY_MOSCOW = DISPLAY.withZone(MOSCOW);

    static final DateTimeFormatter INPUT_DOT =
            DateTimeFormatter.ofPattern("d.M.uuuu").withResolverStyle(ResolverStyle.STRICT);

    private DateFormats() {
    }
}