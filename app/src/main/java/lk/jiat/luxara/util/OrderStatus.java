package lk.jiat.luxara.util;

import java.util.Locale;

import lk.jiat.luxara.R;

// Maps the Firestore order "status" string onto a 4-step delivery journey.
public final class OrderStatus {

    public static final int CANCELLED = -1;
    public static final int PLACED = 0;
    public static final int CONFIRMED = 1;
    public static final int SHIPPED = 2;
    public static final int DELIVERED = 3;

    private OrderStatus() {
    }

    public static int stage(String status) {
        String s = status == null ? "" : status.trim().toUpperCase(Locale.US);
        switch (s) {
            case "PAID":
            case "CONFIRMED":
            case "PROCESSING":
            case "PACKED":
                return CONFIRMED;
            case "SHIPPED":
            case "DISPATCHED":
            case "IN_TRANSIT":
            case "OUT_FOR_DELIVERY":
                return SHIPPED;
            case "DELIVERED":
            case "COMPLETED":
                return DELIVERED;
            case "CANCELLED":
            case "CANCELED":
            case "FAILED":
            case "REFUNDED":
                return CANCELLED;
            default:
                return PLACED;
        }
    }

    public static int label(String status) {
        switch (stage(status)) {
            case CONFIRMED: return R.string.lx_status_confirmed;
            case SHIPPED: return R.string.lx_status_shipped;
            case DELIVERED: return R.string.lx_status_delivered;
            case CANCELLED: return R.string.lx_status_cancelled;
            default: return R.string.lx_status_placed;
        }
    }

    public static int description(String status) {
        switch (stage(status)) {
            case CONFIRMED: return R.string.lx_stage_confirmed;
            case SHIPPED: return R.string.lx_stage_shipped;
            case DELIVERED: return R.string.lx_stage_delivered;
            case CANCELLED: return R.string.lx_stage_cancelled;
            default: return R.string.lx_stage_placed;
        }
    }

    public static int pillBackground(String status) {
        switch (stage(status)) {
            case DELIVERED: return R.drawable.bg_lx_pill_success;
            case SHIPPED: return R.drawable.bg_lx_pill_info;
            case CANCELLED: return R.drawable.bg_lx_pill_danger;
            case CONFIRMED: return R.drawable.bg_lx_pill_gold_soft;
            default: return R.drawable.bg_lx_pill_warning;
        }
    }

    public static int pillText(String status) {
        switch (stage(status)) {
            case DELIVERED: return R.color.lx_success;
            case SHIPPED: return R.color.lx_info;
            case CANCELLED: return R.color.lx_danger;
            case CONFIRMED: return R.color.lx_gold_dark;
            default: return R.color.lx_warning;
        }
    }

    public static boolean isActive(String status) {
        int s = stage(status);
        return s >= PLACED && s < DELIVERED;
    }
}
