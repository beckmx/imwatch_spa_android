package net.sourceforge.cardme.util;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.TimeZone;
import java.util.regex.Pattern;

/* loaded from: classes.dex */
public final class ISOUtils {
    private static final Pattern ISO8601_UTC_TIME_BASIC_REGEX = Pattern.compile("\\d{8}T\\d{6}Z");
    private static final Pattern ISO8601_UTC_TIME_EXTENDED_REGEX = Pattern.compile("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}Z");
    private static final Pattern ISO8601_TIME_BASIC_REGEX = Pattern.compile("\\d{8}T\\d{6}[-\\+]\\d{4}");
    private static final Pattern ISO8601_TIME_EXTENDED_REGEX = Pattern.compile("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}[-\\+]\\d{2}:\\d{2}");
    private static final Pattern ISO8601_DATE_BASIC_REGEX = Pattern.compile("\\d{8}");
    private static final Pattern ISO8601_DATE_EXTENDED_REGEX = Pattern.compile("\\d{4}-\\d{2}-\\d{2}");

    private ISOUtils() {
    }

    public static String formatISO8601Date(Calendar calendar, ISOFormat iSOFormat) {
        String str;
        TimeZone timeZone = calendar.getTimeZone();
        switch (iSOFormat) {
            case ISO8601_BASIC:
            case ISO8601_DATE_BASIC:
                str = "yyyyMMdd";
                break;
            case ISO8601_EXTENDED:
            case ISO8601_DATE_EXTENDED:
                str = "yyyy-MM-dd";
                break;
            case ISO8601_TIME_BASIC:
                str = "yyyyMMdd'T'HHmmssZ";
                break;
            case ISO8601_TIME_EXTENDED:
                str = "yyyy-MM-dd'T'HH:mm:ssZ";
                break;
            case ISO8601_UTC_TIME_BASIC:
                str = "yyyyMMdd'T'HHmmss'Z'";
                timeZone = TimeZone.getTimeZone("UTC");
                break;
            case ISO8601_UTC_TIME_EXTENDED:
                str = "yyyy-MM-dd'T'HH:mm:ss'Z'";
                timeZone = TimeZone.getTimeZone("UTC");
                break;
            default:
                throw new IllegalArgumentException("The given ISOFormat is not supported: " + iSOFormat);
        }
        SimpleDateFormat simpleDateFormat = new SimpleDateFormat(str);
        simpleDateFormat.setTimeZone(timeZone);
        String format = simpleDateFormat.format(calendar.getTime());
        switch (iSOFormat) {
            case ISO8601_TIME_EXTENDED:
                return format.replaceAll("([-\\+]\\d{2})(\\d{2})$", "$1:$2");
            default:
                return format;
        }
    }

    public static String formatISO8601TimeZone(TimeZone timeZone, boolean z) {
        StringBuilder sb = new StringBuilder();
        boolean z2 = timeZone.getRawOffset() >= 0;
        int abs = Math.abs(((timeZone.getRawOffset() / 1000) / 60) / 60);
        int abs2 = Math.abs((timeZone.getRawOffset() / 1000) / 60) % 60;
        sb.append(z2 ? '+' : '-');
        if (abs < 10) {
            sb.append('0');
        }
        sb.append(abs);
        if (z) {
            sb.append(':');
        }
        if (abs2 < 10) {
            sb.append('0');
        }
        sb.append(abs2);
        return sb.toString();
    }

    public static Calendar parseISO8601Date(String str) throws ParseException {
        String str2;
        if (ISO8601_DATE_BASIC_REGEX.matcher(str).matches()) {
            str2 = "yyyyMMdd";
        } else if (ISO8601_DATE_EXTENDED_REGEX.matcher(str).matches()) {
            str2 = "yyyy-MM-dd";
        } else if (ISO8601_TIME_BASIC_REGEX.matcher(str).matches()) {
            str2 = "yyyyMMdd'T'HHmmssZ";
        } else if (ISO8601_TIME_EXTENDED_REGEX.matcher(str).matches()) {
            str = str.replaceAll("([-\\+]\\d{2}):(\\d{2})$", "$1$2");
            str2 = "yyyy-MM-dd'T'HH:mm:ssZ";
        } else if (ISO8601_UTC_TIME_BASIC_REGEX.matcher(str).matches()) {
            str = str.replace("Z", "+0000");
            str2 = "yyyyMMdd'T'HHmmssZ";
        } else {
            if (!ISO8601_UTC_TIME_EXTENDED_REGEX.matcher(str).matches()) {
                throw new IllegalArgumentException("Date string is not in a valid ISO-8601 format.");
            }
            str = str.replace("Z", "+0000");
            str2 = "yyyy-MM-dd'T'HH:mm:ssZ";
        }
        Date parse = new SimpleDateFormat(str2).parse(str);
        Calendar calendar = Calendar.getInstance();
        calendar.setTime(parse);
        return calendar;
    }
}
