package timeeval.engine;

import java.time.LocalDate;
import java.util.Collections;
import java.util.SortedMap;
import java.util.TreeMap;

/** The values one rule produced: minutes per period, keyed by the first day of the period. */
public record Series(Period period, SortedMap<LocalDate, Long> minutes) {

    public Series {
        minutes = Collections.unmodifiableSortedMap(new TreeMap<>(minutes));
    }
}
