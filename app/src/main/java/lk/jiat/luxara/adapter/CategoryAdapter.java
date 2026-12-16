package lk.jiat.luxara.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions;

import java.util.List;
import java.util.Locale;

import lk.jiat.luxara.R;
import lk.jiat.luxara.model.Category;
import lk.jiat.luxara.util.AnimUtils;

public class CategoryAdapter extends RecyclerView.Adapter<CategoryAdapter.ViewHolder> {

    public static final int STYLE_GRID = 0;
    public static final int STYLE_CHIP = 1;

    // Editorial artwork used when a category has no image yet.
    private static final int[] FALLBACKS = {
            R.drawable.cover_winter_edit, R.drawable.cover_new_arrivals,
            R.drawable.cover_accessories, R.drawable.cover_promo, R.drawable.cover_auth
    };

    private final List<Category> categories;
    private final OnCategoryClickListener listener;
    private final int style;
    private int lastAnimated = -1;

    public CategoryAdapter(List<Category> categories, OnCategoryClickListener listener) {
        this(categories, STYLE_GRID, listener);
    }

    public CategoryAdapter(List<Category> categories, int style, OnCategoryClickListener listener) {
        this.categories = categories;
        this.listener = listener;
        this.style = style;
    }

    @NonNull
    @Override
    public CategoryAdapter.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        int layout = style == STYLE_CHIP ? R.layout.item_category_chip : R.layout.item_category;
        View view = LayoutInflater.from(parent.getContext()).inflate(layout, parent, false);
        return new ViewHolder(view, style);
    }

    @Override
    public void onBindViewHolder(@NonNull CategoryAdapter.ViewHolder holder, int position) {
        Category category = categories.get(position);
        String name = category.getName() == null ? "" : category.getName();
        holder.categoryName.setText(name);

        boolean animate = position > lastAnimated;
        if (animate) lastAnimated = position;
        AnimUtils.enter(holder.itemView, position, animate);

        int fallback = FALLBACKS[position % FALLBACKS.length];
        String url = category.getImageUrl();
        boolean hasImage = url != null && !url.trim().isEmpty();
        Glide.with(holder.itemView.getContext())
                .load(hasImage ? url : fallback)
                .error(fallback)
                .centerCrop()
                .transition(DrawableTransitionOptions.withCrossFade(250))
                .into(holder.categoryImage);

        if (holder.initial != null) {
            holder.initial.setVisibility(hasImage ? View.GONE : View.VISIBLE);
            holder.initial.setText(name.isEmpty() ? "" : name.substring(0, 1).toUpperCase(Locale.US));
        }
        if (holder.index != null) {
            holder.index.setText(String.format(Locale.US, "%02d", position + 1));
        }

        AnimUtils.pressEffect(holder.itemView);
        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onCategoryClick(category);
            }
        });
    }

    @Override
    public int getItemCount() {
        return categories.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        ImageView categoryImage;
        TextView categoryName;
        TextView initial;
        TextView index;

        public ViewHolder(@NonNull View itemView, int style) {
            super(itemView);
            if (style == STYLE_CHIP) {
                categoryImage = itemView.findViewById(R.id.category_chip_image);
                categoryName = itemView.findViewById(R.id.category_chip_name);
                initial = itemView.findViewById(R.id.category_chip_initial);
            } else {
                categoryImage = itemView.findViewById(R.id.category_image);
                categoryName = itemView.findViewById(R.id.categoy_name);
                index = itemView.findViewById(R.id.category_index);
            }
        }
    }

    public interface OnCategoryClickListener {
        void onCategoryClick(Category category);
    }
}
