package lk.jiat.luxara.util;

import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import lk.jiat.luxara.model.Category;
import lk.jiat.luxara.model.Product;

// Small in-memory cache over the existing Firestore "products" / "categories" collections.
public final class ProductRepository {

    public interface Callback<T> {
        void onResult(T data);

        default void onError(Exception e) {
        }
    }

    private static final long TTL_MS = 5 * 60 * 1000;
    private static List<Product> productCache;
    private static long productTime;
    private static List<Category> categoryCache;
    private static long categoryTime;

    private ProductRepository() {
    }

    public static void allProducts(boolean forceRefresh, Callback<List<Product>> cb) {
        if (!forceRefresh && productCache != null && System.currentTimeMillis() - productTime < TTL_MS) {
            cb.onResult(new ArrayList<>(productCache));
            return;
        }
        FirebaseFirestore.getInstance().collection("products").get()
                .addOnSuccessListener(qs -> {
                    List<Product> list = new ArrayList<>();
                    for (Product p : qs.toObjects(Product.class)) {
                        if (p != null && p.getProductId() != null) list.add(p);
                    }
                    productCache = list;
                    productTime = System.currentTimeMillis();
                    cb.onResult(new ArrayList<>(list));
                })
                .addOnFailureListener(cb::onError);
    }

    public static void categories(Callback<List<Category>> cb) {
        if (categoryCache != null && System.currentTimeMillis() - categoryTime < TTL_MS) {
            cb.onResult(new ArrayList<>(categoryCache));
            return;
        }
        FirebaseFirestore.getInstance().collection("categories").get()
                .addOnSuccessListener(qs -> {
                    List<Category> list = qs.toObjects(Category.class);
                    categoryCache = list;
                    categoryTime = System.currentTimeMillis();
                    cb.onResult(new ArrayList<>(list));
                })
                .addOnFailureListener(cb::onError);
    }

    // Resolves products by id (keeps the order of ids), using the cache when possible.
    public static void byIds(List<String> ids, Callback<Map<String, Product>> cb) {
        Map<String, Product> out = new HashMap<>();
        if (ids == null || ids.isEmpty()) {
            cb.onResult(out);
            return;
        }
        allProducts(false, new Callback<List<Product>>() {
            @Override
            public void onResult(List<Product> data) {
                for (Product p : data) {
                    if (ids.contains(p.getProductId())) out.put(p.getProductId(), p);
                }
                cb.onResult(out);
            }

            @Override
            public void onError(Exception e) {
                cb.onError(e);
            }
        });
    }

    public static Product cached(String productId) {
        if (productCache == null || productId == null) return null;
        for (Product p : productCache) if (productId.equals(p.getProductId())) return p;
        return null;
    }

    public static String firstImage(Product p) {
        if (p == null || p.getImages() == null || p.getImages().isEmpty()) return null;
        return p.getImages().get(0);
    }

    public static List<Product> sortedByRating(List<Product> in) {
        List<Product> list = new ArrayList<>(in);
        Collections.sort(list, (a, b) -> Double.compare(b.getRating(), a.getRating()));
        return list;
    }
}
