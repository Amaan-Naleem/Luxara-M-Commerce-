package lk.jiat.luxara.util;

import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.WriteBatch;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import lk.jiat.luxara.R;
import lk.jiat.luxara.activity.SignInActivity;
import lk.jiat.luxara.model.CartItem;
import lk.jiat.luxara.model.Product;

public class CartHelper {

    public interface AddListener {
        void onAdded();

        void onFailed(String message);
    }

    public interface SelectionListener {
        void onSelectionChanged();
    }

    private static List<Product.Attribute> defaultAttributes() {
        List<Product.Attribute> list = new ArrayList<>();
        list.add(new Product.Attribute("Size", "text", Arrays.asList("Small", "Medium", "Large")));
        list.add(new Product.Attribute("Color", "color", Arrays.asList("#000000", "#FFFFFF", "#C9A24D", "#8B0000")));
        return list;
    }

    public static List<Product.Attribute> attributesOf(Product product) {
        List<Product.Attribute> attrs = product == null ? null : product.getAttributes();
        if (attrs == null || attrs.isEmpty()) attrs = defaultAttributes();
        return attrs;
    }

    private static int dp(Context c, float v) {
        return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    // Call ONCE (e.g. MainActivity.onCreate), then remove the call.
    public static void seedProductAttributes(Runnable onDone) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        db.collection("products").get().addOnSuccessListener(qs -> {
            WriteBatch batch = db.batch();
            for (DocumentSnapshot doc : qs.getDocuments()) {
                List<Map<String, Object>> attrs = new ArrayList<>();

                Map<String, Object> size = new HashMap<>();
                size.put("name", "Size");
                size.put("type", "text");
                size.put("values", Arrays.asList("Small", "Medium", "Large"));
                attrs.add(size);

                Map<String, Object> color = new HashMap<>();
                color.put("name", "Color");
                color.put("type", "color");
                color.put("values", Arrays.asList("#000000", "#FFFFFF", "#C9A24D", "#8B0000"));
                attrs.add(color);

                batch.update(doc.getReference(), "attributes", attrs);
            }
            batch.commit().addOnSuccessListener(u -> { if (onDone != null) onDone.run(); });
        });
    }

    // Human-friendly names for the swatch values used by the store.
    public static String colorName(String hex) {
        if (hex == null) return "";
        switch (hex.trim().toUpperCase(Locale.US)) {
            case "#000000": return "Noir";
            case "#FFFFFF": return "Ivory";
            case "#C9A24D": return "Gold";
            case "#8B0000": return "Burgundy";
            case "#1A1A1A": return "Onyx";
            case "#808080": return "Grey";
            case "#000080": return "Navy";
            case "#F5F5DC": return "Beige";
            case "#A52A2A": return "Brown";
            default: return hex;
        }
    }

    public static boolean isColorAttr(String name, String value) {
        return "color".equalsIgnoreCase(name) || (value != null && value.startsWith("#"));
    }

    /**
     * Builds premium Size / Color selectors (labels, pill chips, colour swatches).
     * First value of each attribute is pre-selected. Returns groups for {@link #getSelected}.
     */
    public static Map<String, ChipGroup> renderSelectors(Context context, ViewGroup container, Product product,
                                                         SelectionListener listener) {
        container.removeAllViews();
        Map<String, ChipGroup> groups = new LinkedHashMap<>();

        for (Product.Attribute attr : attributesOf(product)) {
            if (attr.getValues() == null || attr.getValues().isEmpty()) continue;
            boolean isColor = "color".equalsIgnoreCase(attr.getType());

            LinearLayout block = new LinearLayout(context);
            block.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            blp.bottomMargin = dp(context, 18);
            block.setLayoutParams(blp);

            LinearLayout header = new LinearLayout(context);
            header.setOrientation(LinearLayout.HORIZONTAL);
            TextView label = new TextView(context);
            label.setText(attr.getName());
            label.setTextSize(14f);
            label.setTextColor(ContextCompat.getColor(context, R.color.lx_ink));
            label.setTypeface(ResourcesCompat.getFont(context, R.font.jakarta_bold));
            header.addView(label);

            TextView valueLabel = new TextView(context);
            valueLabel.setTextSize(14f);
            valueLabel.setTextColor(ContextCompat.getColor(context, R.color.lx_muted));
            valueLabel.setPadding(dp(context, 6), 0, 0, 0);
            header.addView(valueLabel);
            block.addView(header);

            ChipGroup group = new ChipGroup(context);
            group.setSingleSelection(true);
            group.setSelectionRequired(true);
            group.setChipSpacingHorizontal(dp(context, isColor ? 12 : 8));
            group.setChipSpacingVertical(dp(context, 8));
            LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            glp.topMargin = dp(context, 10);
            group.setLayoutParams(glp);

            boolean first = true;
            for (String value : attr.getValues()) {
                Chip chip = new Chip(context);
                chip.setId(View.generateViewId());
                chip.setCheckable(true);
                chip.setTag(value);
                chip.setEnsureMinTouchTargetSize(false);

                if (isColor) {
                    int color;
                    try {
                        color = Color.parseColor(value);
                    } catch (Exception e) {
                        color = Color.LTGRAY;
                    }
                    chip.setText("");
                    chip.setContentDescription(colorName(value));
                    chip.setChipBackgroundColor(ColorStateList.valueOf(color));
                    chip.setChipStrokeColor(ContextCompat.getColorStateList(context, R.color.lx_sel_swatch_stroke));
                    chip.setChipStrokeWidth(dp(context, 1));
                    chip.setChipMinHeight(dp(context, 36));
                    chip.setMinWidth(dp(context, 36));
                    chip.setMinimumWidth(dp(context, 36));
                    chip.setChipCornerRadius(dp(context, 18));
                    chip.setChipStartPadding(0);
                    chip.setChipEndPadding(0);
                    chip.setTextStartPadding(0);
                    chip.setTextEndPadding(0);
                    chip.setOnCheckedChangeListener((b, checked) ->
                            chip.setChipStrokeWidth(dp(context, checked ? 3 : 1)));
                } else {
                    chip.setText(value);
                    chip.setMinWidth(dp(context, 64));
                    chip.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
                }

                group.addView(chip);
                if (first) {
                    group.check(chip.getId());
                    if (isColor) chip.setChipStrokeWidth(dp(context, 3));
                    first = false;
                }
            }

            Runnable updateLabel = () -> {
                Chip c = group.findViewById(group.getCheckedChipId());
                if (c != null) {
                    String v = String.valueOf(c.getTag());
                    valueLabel.setText("· " + (isColor ? colorName(v) : v));
                }
            };
            updateLabel.run();
            group.setOnCheckedStateChangeListener((g, ids) -> {
                updateLabel.run();
                if (listener != null) listener.onSelectionChanged();
            });

            block.addView(group);
            container.addView(block);
            groups.put(attr.getName(), group);
        }
        return groups;
    }

    // Legacy compact selector (kept for compatibility with older screens).
    public static Map<String, ChipGroup> bindAttributes(Context context, ViewGroup container, Product product) {
        return renderSelectors(context, container, product, null);
    }

    public static List<CartItem.Attribute> getSelected(Map<String, ChipGroup> groups) {
        List<CartItem.Attribute> selected = new ArrayList<>();
        if (groups == null) return selected;
        for (Map.Entry<String, ChipGroup> e : groups.entrySet()) {
            int id = e.getValue().getCheckedChipId();
            if (id != View.NO_ID) {
                Chip chip = e.getValue().findViewById(id);
                if (chip != null) {
                    selected.add(new CartItem.Attribute(e.getKey(), String.valueOf(chip.getTag())));
                }
            }
        }
        return selected;
    }

    // First value of every attribute, used for one-tap adds.
    public static List<CartItem.Attribute> defaultSelection(Product product) {
        List<CartItem.Attribute> list = new ArrayList<>();
        for (Product.Attribute a : attributesOf(product)) {
            if (a.getValues() != null && !a.getValues().isEmpty()) {
                list.add(new CartItem.Attribute(a.getName(), a.getValues().get(0)));
            }
        }
        return list;
    }

    public static boolean requireLogin(Context context) {
        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            context.startActivity(new Intent(context, SignInActivity.class));
            return true;
        }
        return false;
    }

    public static void addToCart(Context context, Product product, List<CartItem.Attribute> attributes) {
        addToCart(context, product, attributes, 1, new AddListener() {
            @Override
            public void onAdded() {
                Toast.makeText(context, "Item added to cart!", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onFailed(String message) {
                Toast.makeText(context, "Failed: " + message, Toast.LENGTH_LONG).show();
            }
        });
    }

    public static void addToCart(Context context, Product product, List<CartItem.Attribute> attributes,
                                 int quantity, AddListener listener) {
        FirebaseAuth auth = FirebaseAuth.getInstance();
        if (auth.getCurrentUser() == null) {
            context.startActivity(new Intent(context, SignInActivity.class));
            return;
        }

        CartItem cartItem = new CartItem(product.getProductId(), Math.max(1, quantity), attributes);
        String uid = auth.getCurrentUser().getUid();
        FirebaseFirestore.getInstance()
                .collection("users").document(uid)
                .collection("cart").document(product.getProductId())
                .set(cartItem)
                .addOnSuccessListener(unused -> {
                    if (listener != null) listener.onAdded();
                })
                .addOnFailureListener(err -> {
                    if (listener != null) listener.onFailed(err.getMessage());
                });
    }
}
