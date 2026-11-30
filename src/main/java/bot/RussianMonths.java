package bot;

import java.time.Month;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

final class RussianMonths {

    private static final Map<String, Month> MONTHS = Map.ofEntries(
            Map.entry("января", Month.JANUARY), Map.entry("январь", Month.JANUARY),
            Map.entry("февраля", Month.FEBRUARY), Map.entry("февраль", Month.FEBRUARY),
            Map.entry("марта", Month.MARCH), Map.entry("март", Month.MARCH),
            Map.entry("апреля", Month.APRIL), Map.entry("апрель", Month.APRIL),
            Map.entry("мая", Month.MAY), Map.entry("май", Month.MAY),
            Map.entry("июня", Month.JUNE), Map.entry("июнь", Month.JUNE),
            Map.entry("июля", Month.JULY), Map.entry("июль", Month.JULY),
            Map.entry("августа", Month.AUGUST), Map.entry("август", Month.AUGUST),
            Map.entry("сентября", Month.SEPTEMBER), Map.entry("сентябрь", Month.SEPTEMBER),
            Map.entry("октября", Month.OCTOBER), Map.entry("октябрь", Month.OCTOBER),
            Map.entry("ноября", Month.NOVEMBER), Map.entry("ноябрь", Month.NOVEMBER),
            Map.entry("декабря", Month.DECEMBER), Map.entry("декабрь", Month.DECEMBER)
    );

    private RussianMonths() {
    }

    static Optional<Month> find(String name) {
        if (name == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(MONTHS.get(name.trim().toLowerCase(Locale.ROOT)));
    }
}