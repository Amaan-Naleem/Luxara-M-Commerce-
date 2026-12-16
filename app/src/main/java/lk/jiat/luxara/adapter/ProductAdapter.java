package lk.jiat.luxara.adapter;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions;

import java.util.ArrayList;
import java.util.List;

import lk.jiat.luxara.R;
import lk.jiat.luxara.model.Product;
import lk.jiat.luxara.util.AnimUtils;
import lk.jiat.luxara.util.Format;
import lk.jiat.luxara.util.ProductRepository;
import lk.jiat.luxara.util.WishlistStore;

// Single product card used across Home, Listing, Search, Wishlist and Details.
public class ProductAdapter extends RecyclerView.Adapter<ProductAdapter.ViewHolder> {

    public interface Listener {
        void onProductClick(Product product, View card);

        void onQuickAdd(Product product, View imageView);

        default void onWishlistChanged(Product product, boolean saved) {
        }
    }

    private final List<Product> products = new ArrayList<>();
    private final Listener listener;
    private final int fixedWidthPx;
    private int lastAnimated = -1;

    // fixedWidthPx > 0 for horizontal carousels, 0 for grids.
    public ProductAdapter(List<Product> initial, int fixedWidthPx, Listener listener) {
        if (initial != null) products.addAll(initial);
        this.fixedWidthPx = fixedWidthPx;
        this.listener = listener;
    }

    public void submit(List<Product> list) {
        products.clear();
        if (list != null) products.addAll(list);
        lastAnimated = -1;
        notifyDataSetChanged();
    }

    public List<Product> getItems() {
        return products;
    }

    public void remove(Product p) {
        int idx = products.indexOf(p);
        if (idx >= 0) {
            products.remove(idx);
            notifyItemRemoved(idx);
        }
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_product_card, parent, false);
        if (fixedWidthPx > 0) {
            ViewGroup.LayoutParams lp = v.getLayoutParams();
            lp.width = fixedWidthPx;
            v.setLayoutParams(lp);
        }
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder h, int position) {
        Product p = products.get(position);
        Context ctx = h.itemView.getContext();

        boolean animate = position > lastAnimated;
        if (animate) lastAnimated = position;
        AnimUtils.enter(h.itemView, position, animate);

        h.title.setText(p.getTitle());
        h.price.setText(Format.lkr(p.getPrice()));

        boolean hasRating = p.getRating() > 0;
        h.star.setVisibility(hasRating ? View.VISIBLE : View.GONE);
        h.rating.setVisibility(hasRating ? View.VISIBLE : View.GONE);
        h.rating.setText(Format.rating(p.getRating()));

        int stock = p.getStockCount();
        boolean lowStock = stock > 0 && stock <= 5;
        h.stock.setVisibility(lowStock ? View.VISIBLE : View.GONE);
        if (lowStock) h.stock.setText(ctx.getString(R.string.lx_only_left, stock));
        h.ratingRow.setVisibility(hasRating || lowStock ? View.VISIBLE : View.GONE);

        if (p.getRating() >= 4.7) {
            h.badge.setVisibility(View.VISIBLE);
            h.badge.setText(R.string.lx_badge_top_rated);
            h.badge.setBackgroundResource(R.drawable.bg_lx_badge_gold);
        } else if (lowStock) {
            h.badge.setVisibility(View.VISIBLE);
            h.badge.setText(R.string.lx_badge_low_stock);
            h.badge.setBackgroundResource(R.drawable.bg_lx_badge);
        } else {
            h.badge.setVisibility(View.GONE);
        }

        Glide.with(ctx)
                .load(ProductRepository.firstImage(p))
                .placeholder(R.drawable.lx_placeholder)
                .error(R.drawable.lx_placeholder)
                .centerCrop()
                .transition(DrawableTransitionOptions.withCrossFade(250))
                .into(h.image);

        bindWish(h, WishlistStore.contains(ctx, p.getProductId()));

        AnimUtils.pressEffect(h.itemView);
        h.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onProductClick(p, v);
        });
        h.add.setOnClickListener(v -> {
            AnimUtils.bounce(v);
            if (listener != null) listener.onQuickAdd(p, h.image);
        });
        h.wish.setOnClickListener(v -> {
            boolean saved = WishlistStore.toggle(ctx, p.getProductId());
            bindWish(h, saved);
            AnimUtils.heartPop(h.wishIcon);
            if (listener != null) listener.onWishlistChanged(p, saved);
        });
    }

    private void bindWish(ViewHolder h, boolean saved) {
        Context ctx = h.itemView.getContext();
        h.wishIcon.setImageResource(saved ? R.drawable.lx_ic_heart_filled : R.drawable.lx_ic_heart);
        ImageViewCompat.setImageTintList(h.wishIcon, ContextCompat.getColorStateList(ctx, saved ? R.color.lx_danger : R.color.lx_ink));
        h.wish.setContentDescription(ctx.getString(saved ? R.string.wishlist_added_desc : R.string.wishlist_desc));
    }

    @Override
    public int getItemCount() {
        return products.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        final ImageView image, star, wishIcon;
        final TextView title, price, rating, stock, badge;
        final View wish, add, ratingRow;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            image = itemView.findViewById(R.id.product_card_image);
            star = itemView.findViewById(R.id.product_card_star);
            wishIcon = itemView.findViewById(R.id.product_card_wish_icon);
            title = itemView.findViewById(R.id.product_card_title);
            price = itemView.findViewById(R.id.product_card_price);
            rating = itemView.findViewById(R.id.product_card_rating);
            stock = itemView.findViewById(R.id.product_card_stock);
            badge = itemView.findViewById(R.id.product_card_badge);
            wish = itemView.findViewById(R.id.product_card_wish);
            add = itemView.findViewById(R.id.product_card_add);
            ratingRow = itemView.findViewById(R.id.product_card_rating_row);
        }
    }
}
