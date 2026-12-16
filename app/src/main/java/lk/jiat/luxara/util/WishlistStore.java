package lk.jiat.luxara.util;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

// Lightweight on-device wishlist (product IDs), shared across screens.
public final class WishlistStore {

    public interface Listener {
        void onWishlistChanged();
    }

    private static final String PREFS = "luxara_wishlist";
    private static final String KEY = "ids";
    private static final List<Listener> LISTENERS = new CopyOnWriteArrayList<>();

    private WishlistStore() {
    }

    private static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static List<String> ids(Context c) {
        String raw = prefs(c).getString(KEY, "");
        List<String> out = new ArrayList<>();
        if (raw == null || raw.isEmpty()) return out;
        for (String s : raw.split(",")) if (!s.isEmpty()) out.add(s);
        return out;
    }

    public static boolean contains(Context c, String productId) {
        return productId != null && ids(c).contains(productId);
    }

    public static int count(Context c) {
        return ids(c).size();
    }

    // Returns the new state (true = saved).
    public static boolean toggle(Context c, String productId) {
        if (productId == null) return false;
        Set<String> set = new LinkedHashSet<>(ids(c));
        boolean saved;
        if (set.contains(productId)) {
            set.remove(productId);
            saved = false;
        } else {
            set.add(productId);
            saved = true;
        }
        prefs(c).edit().putString(KEY, String.join(",", set)).apply();
        for (Listener l : LISTENERS) l.onWishlistChanged();
        return saved;
    }

    public static void clear(Context c) {
        prefs(c).edit().remove(KEY).apply();
        for (Listener l : LISTENERS) l.onWishlistChanged();
    }

    public static void addListener(Listener l) {
        if (!LISTENERS.contains(l)) LISTENERS.add(l);
    }

    public static void removeListener(Listener l) {
        LISTENERS.remove(l);
    }
}
