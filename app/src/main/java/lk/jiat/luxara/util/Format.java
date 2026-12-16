package lk.jiat.luxara.util;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

public final class Format {

    private Format() {
    }

    // "LKR 12,450" for whole amounts, "LKR 12,450.50" otherwise.
    public static String lkr(double value) {
        if (Math.abs(value - Math.rint(value)) < 0.005) {
            return String.format(Locale.US, "LKR %,.0f", value);
        }
        return String.format(Locale.US, "LKR %,.2f", value);
    }

    // Always two decimals, used for payment amounts.
    public static String lkrExact(double value) {
        return String.format(Locale.US, "LKR %,.2f", value);
    }

    public static String rating(double r) {
        return String.format(Locale.US, "%.1f", r);
    }

    public static String date(Date d) {
        if (d == null) return "";
        return new SimpleDateFormat("d MMM yyyy", Locale.US).format(d);
    }

    public static String dateTime(Date d) {
        if (d == null) return "";
        return new SimpleDateFormat("d MMM yyyy · h:mm a", Locale.US).format(d);
    }

    public static String shortDate(Date d) {
        if (d == null) return "";
        return new SimpleDateFormat("EEE, d MMM", Locale.US).format(d);
    }

    // Business-day estimate window, e.g. "Mon, 21 Dec – Thu, 24 Dec".
    public static String deliveryWindow(Date from, int minDays, int maxDays) {
        Date start = addBusinessDays(from == null ? new Date() : from, minDays);
        Date end = addBusinessDays(from == null ? new Date() : from, maxDays);
        return shortDate(start) + " – " + shortDate(end);
    }

    public static Date addBusinessDays(Date from, int days) {
        Calendar c = Calendar.getInstance();
        c.setTime(from);
        int added = 0;
        while (added < days) {
            c.add(Calendar.DAY_OF_MONTH, 1);
            int dow = c.get(Calendar.DAY_OF_WEEK);
            if (dow != Calendar.SATURDAY && dow != Calendar.SUNDAY) added++;
        }
        return c.getTime();
    }

    public static String greeting() {
        int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        if (h < 12) return "Good morning";
        if (h < 17) return "Good afternoon";
        return "Good evening";
    }

    public static String orderNumber(String orderId) {
        if (orderId == null || orderId.isEmpty()) return "#—";
        String id = orderId.length() > 8 ? orderId.substring(orderId.length() - 8) : orderId;
        return "#LX" + id;
    }

    public static String items(int n) {
        return n + (n == 1 ? " item" : " items");
    }
}
