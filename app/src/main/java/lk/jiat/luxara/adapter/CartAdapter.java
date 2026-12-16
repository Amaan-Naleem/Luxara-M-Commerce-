package lk.jiat.luxara.adapter;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;

import java.util.ArrayList;
import java.util.List;

import lk.jiat.luxara.R;
import lk.jiat.luxara.model.CartItem;
import lk.jiat.luxara.model.Product;
import lk.jiat.luxara.util.AnimUtils;
import lk.jiat.luxara.util.CartHelper;
import lk.jiat.luxara.util.Format;
import lk.jiat.luxara.util.ProductRepository;

public class CartAdapter extends RecyclerView.Adapter<CartAdapter.ViewHolder> {

    public static class Row {
        public final CartItem item;
        public final Product product;

        public Row(CartItem item, Product product) {
            this.item = item;
            this.product = product;
        }
    }

    public interface OnCartActionListener {
        void onRemove(Row row);

        void onQuantityChange(Row row, int newQuantity);

        default void onOpen(Row row) {
        }
    }

    private final List<Row> rows = new ArrayList<>();
    private final OnCartActionListener listener;
    private int lastAnimated = -1;

    public CartAdapter(OnCartActionListener listener) {
        this.listener = listener;
    }

    public void setRows(List<Row> newRows) {
        rows.clear();
        rows.addAll(newRows);
        notifyDataSetChanged();
    }

    public Row getRow(int position) {
        return position >= 0 && position < rows.size() ? rows.get(position) : null;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_cart, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder h, int position) {
        Row row = rows.get(position);
        Product p = row.product;
        CartItem c = row.item;
        Context ctx = h.itemView.getContext();

        boolean animate = position > lastAnimated;
        if (animate) lastAnimated = position;
        AnimUtils.enter(h.itemView, position, animate);
        h.itemView.setTranslationX(0f);

        h.title.setText(p.getTitle());
        h.price.setText(Format.lkr(p.getPrice() * c.getQuantity()));
        if (c.getQuantity() > 1) {
            h.unit.setVisibility(View.VISIBLE);
            h.unit.setText(ctx.getString(R.string.lx_each, Format.lkr(p.getPrice())));
        } else {
            h.unit.setVisibility(View.GONE);
        }
        h.qty.setText(String.valueOf(c.getQuantity()));
        h.minus.setAlpha(c.getQuantity() <= 1 ? 0.35f : 1f);
        h.plus.setAlpha(c.getQuantity() >= 10 ? 0.35f : 1f);

        bindAttributes(ctx, h.attrs, c.getAttributes());

        Glide.with(ctx).load(ProductRepository.firstImage(p))
                .placeholder(R.drawable.lx_placeholder).error(R.drawable.lx_placeholder)
                .centerCrop().into(h.image);

        h.card.setOnClickListener(v -> {
            int pos = h.getBindingAdapterPosition();
            if (pos != RecyclerView.NO_POSITION && listener != null) listener.onOpen(rows.get(pos));
        });
        h.plus.setOnClickListener(v -> {
            AnimUtils.bounce(h.qty);
            int pos = h.getBindingAdapterPosition();
            if (pos == RecyclerView.NO_POSITION) return;
            Row currentRow = rows.get(pos);
            if (listener != null && currentRow.item.getQuantity() < 10)
                listener.onQuantityChange(currentRow, currentRow.item.getQuantity() + 1);
            else AnimUtils.shake(h.qty);
        });
        h.minus.setOnClickListener(v -> {
            AnimUtils.bounce(h.qty);
            int pos = h.getBindingAdapterPosition();
            if (pos == RecyclerView.NO_POSITION) return;
            Row currentRow = rows.get(pos);
            if (listener != null && currentRow.item.getQuantity() > 1)
                listener.onQuantityChange(currentRow, currentRow.item.getQuantity() - 1);
            else AnimUtils.shake(h.qty);
        });
        h.remove.setOnClickListener(v -> {
            int pos = h.getBindingAdapterPosition();
            if (pos == RecyclerView.NO_POSITION) return;
            Row currentRow = rows.get(pos);
            h.itemView.animate().alpha(0f).translationX(h.itemView.getWidth() * 0.4f).setDuration(220)
                    .withEndAction(() -> {
                        h.itemView.setAlpha(1f);
                        h.itemView.setTranslationX(0f);
                        if (listener != null) listener.onRemove(currentRow);
                    }).start();
        });
    }

    private void bindAttributes(Context ctx, LinearLayout container, List<CartItem.Attribute> attrs) {
        container.removeAllViews();
        if (attrs == null) return;
        float d = ctx.getResources().getDisplayMetrics().density;

        for (CartItem.Attribute a : attrs) {
            if (a.getValue() == null) continue;
            boolean isColor = CartHelper.isColorAttr(a.getName(), a.getValue());

            LinearLayout chip = new LinearLayout(ctx);
            chip.setOrientation(LinearLayout.HORIZONTAL);
            chip.setGravity(android.view.Gravity.CENTER_VERTICAL);
            chip.setBackgroundResource(R.drawable.bg_lx_field_sand);
            chip.setPadding((int) (8 * d), (int) (4 * d), (int) (9 * d), (int) (4 * d));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd((int) (6 * d));
            chip.setLayoutParams(lp);

            if (isColor) {
                View dot = new View(ctx);
                LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams((int) (12 * d), (int) (12 * d));
                dlp.setMarginEnd((int) (5 * d));
                dot.setLayoutParams(dlp);
                try {
                    GradientDrawable g = new GradientDrawable();
                    g.setShape(GradientDrawable.OVAL);
                    g.setColor(Color.parseColor(a.getValue()));
                    g.setStroke((int) (1 * d), ContextCompat.getColor(ctx, R.color.lx_line_strong));
                    dot.setBackground(g);
                    chip.addView(dot);
                } catch (Exception ignored) {
                }
            }
            TextView t = new TextView(ctx);
            t.setText(isColor ? CartHelper.colorName(a.getValue()) : a.getValue());
            t.setTextSize(11.5f);
            t.setTypeface(ResourcesCompat.getFont(ctx, R.font.jakarta_medium));
            t.setTextColor(ContextCompat.getColor(ctx, R.color.lx_ink_2));
            chip.addView(t);
            container.addView(chip);
        }
    }

    @Override
    public int getItemCount() {
        return rows.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        ImageView image, remove;
        TextView title, price, unit, qty, plus, minus;
        LinearLayout attrs;
        View card;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            card = itemView.findViewById(R.id.cart_card);
            image = itemView.findViewById(R.id.item_cart_remove);
            remove = itemView.findViewById(R.id.cartRemove);
            title = itemView.findViewById(R.id.cart_title);
            attrs = itemView.findViewById(R.id.cartAttrs);
            price = itemView.findViewById(R.id.item_cart_price);
            unit = itemView.findViewById(R.id.cart_unit);
            qty = itemView.findViewById(R.id.cartQty);
            plus = itemView.findViewById(R.id.cartPlus);
            minus = itemView.findViewById(R.id.cartMinus);
        }
    }
}
