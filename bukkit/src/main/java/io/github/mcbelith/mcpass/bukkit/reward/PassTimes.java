package io.github.mcbelith.mcpass.bukkit.reward;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads and writes when a pass starts and ends, in the time zone of the server. */
final class PassTimes {

    private static final Pattern LENGTH = Pattern.compile("(?:(\\d{1,5})d)?(?:(\\d{1,5})h)?(?:(\\d{1,5})m)?");
    private static final DateTimeFormatter SHOWN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm z", Locale.ROOT);

    private PassTimes() {
    }

    /**
     * Reads a time.
     * @param text {@code now}, {@code none}, a time from now such as {@code 30d} or {@code 1d12h}, a date such as
     *             {@code 2027-02-01}, or a date and time such as {@code 2027-02-01T18:00}.
     * @param now The time now.
     * @param zone The zone of a date.
     * @return The time, null for none.
     * @throws IllegalArgumentException When it is none of them, with a message for the person who wrote it.
     */
    static Instant parse(String text, Instant now, ZoneId zone) {
        String normal = text.trim();
        if (normal.equalsIgnoreCase("none") || normal.equalsIgnoreCase("never")) {
            return null;
        }
        if (normal.equalsIgnoreCase("now")) {
            return now;
        }
        Matcher length = LENGTH.matcher(normal.toLowerCase(Locale.ROOT));
        if (!normal.isEmpty() && length.matches()) {
            return now.plus(Duration.ofDays(part(length, 1)).plusHours(part(length, 2)).plusMinutes(part(length, 3)));
        }
        try {
            if (normal.length() == 10) {
                return LocalDate.parse(normal).atStartOfDay(zone).toInstant();
            }
            return normal.endsWith("Z") ? Instant.parse(normal)
                : LocalDateTime.parse(normal.replace(' ', 'T')).atZone(zone).toInstant();
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("'" + text + "' is no time. Write now, none, a time from now such as 30d or "
                + "1d12h, a date such as 2027-02-01, or 2027-02-01T18:00.");
        }
    }

    private static long part(Matcher length, int group) {
        return length.group(group) == null ? 0 : Long.parseLong(length.group(group));
    }

    /** {@return a time for people, {@code otherwise} when there is none} */
    static String show(Instant at, String otherwise) {
        return at == null ? otherwise : SHOWN.format(at.atZone(ZoneId.systemDefault()));
    }
}
