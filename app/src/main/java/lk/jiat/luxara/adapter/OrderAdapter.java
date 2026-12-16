package lk.jiat.luxara.adapter;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.google.android.material.imageview.ShapeableImageView;
import com.google.android.material.shape.ShapeAppearanceModel;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import lk.jiat.luxara.R;
import lk.jiat.luxara.model.Order;
import lk.jiat.luxara.model.Product;
import lk.jiat.luxara.util.AnimUtils;
import lk.jiat.luxara.util.Format;
import lk.jiat.luxara.util.OrderStatus;
import lk.jiat.luxara.util.ProductRepository;

public class OrderAdapter extends RecyclerView.Adapter<OrderAdapter.VH> {

    public interface OnOrderClick {
        void onOrderClick(Order order);
    }

    private final List<Order> orders = new ArrayList<>();
    private final Map<String, Product> products = new HashMap<>();
    private final OnOrderClick listener;
    private int lastAnimated = -1;

    public OrderAdapter(OnOrderClick listener) {
        this.listener = listener;
    }

    public void submit(List<Order> list, Map<String, Product> productMap) {
        orders.clear();
        orders.addAll(list);
        products.clear();
        if (productMap != null) products.putAll(productMap);
        lastAnimated = -1;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_order, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Order o = orders.get(position);
        Context ctx = h.itemView.getContext();
        boolean animate = position > lastAnimated;
        if (animate) lastAnimated = position;
        AnimUtils.enter(h.itemView, position, animate);

        h.number.setText(ctx.getString(R.string.lx_order_hash, Format.orderNumber(o.getOrderId())));
        h.date.setText(o.getOrderDate() == null ? "" : Format.dateTime(o.getOrderDate().toDate()));
        h.status.setText(OrderStatus.label(o.getStatus()));
        h.status.setBackgroundResource(OrderStatus.pillBackground(o.getStatus()));
        h.status.setTextColor(ContextCompat.getColor(ctx, OrderStatus.pillText(o.getStatus())));
        h.stage.setText(OrderStatus.description(o.getStatus()));

        int stage = OrderStatus.stage(o.getStatus());
        int fill = ContextCompat.getColor(ctx, stage == OrderStatus.CANCELLED ? R.color.lx_danger : R.color.lx_gold);
        for (int i = 0; i < h.progress.length; i++) {
            h.progress[i].setBackgroundResource(R.drawable.bg_lx_progress_track);
            boolean on = stage == OrderStatus.CANCELLED ? i == 0 : i <= stage;
            if (on) h.progress[i].getBackground().mutate().setTint(fill);
        }

        int count = 0;
        h.thumbs.removeAllViews();
        float d = ctx.getResources().getDisplayMetrics().density;
        List<Order.OrderItem> items = o.getOrderItems() == null ? new ArrayList<>() : o.getOrderItems();
        for (int i = 0; i < items.size(); i++) {
            Order.OrderItem it = items.get(i);
            count += it.getQuantity();
            if (i < 4) {
                ShapeableImageView img = new ShapeableImageView(ctx);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams((int) (52 * d), (int) (64 * d));
                lp.setMarginEnd((int) (8 * d));
                img.setLayoutParams(lp);
                img.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
                img.setBackgroundColor(ContextCompat.getColor(ctx, R.color.lx_surface_2));
                img.setShapeAppearanceModel(ShapeAppearanceModel.builder().setAllCornerSizes(10 * d).build());
                Glide.with(ctx).load(ProductRepository.firstImage(products.get(it.getProductId())))
                        .placeholder(R.drawable.lx_placeholder).error(R.drawable.lx_placeholder)
                        .centerCrop().into(img);
                h.thumbs.addView(img);
            } else if (i == 4) {
                TextView more = new TextView(ctx);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams((int) (52 * d), (int) (64 * d));
                more.setLayoutParams(lp);
                more.setGravity(android.view.Gravity.CENTER);
                more.setBackgroundResource(R.drawable.bg_lx_field_sand);
                more.setText("+" + (items.size() - 4));
                more.setTextColor(ContextCompat.getColor(ctx, R.color.lx_ink));
                h.thumbs.addView(more);
            }
        }
        h.items.setText(Format.items(count));
        h.total.setText(Format.lkr(o.getTotalAmount()));

        AnimUtils.pressEffect(h.card);
        h.card.setOnClickListener(v -> {
            if (listener != null) listener.onOrderClick(o);
        });
    }

    @Override
    public int getItemCount() {
        return orders.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final View card;
        final TextView number, date, status, stage, items, total;
        final LinearLayout thumbs;
        final View[] progress;

        VH(@NonNull View v) {
            super(v);
            card = v.findViewById(R.id.order_card);
            number = v.findViewById(R.id.order_number);
            date = v.findViewById(R.id.order_date);
            status = v.findViewById(R.id.order_status);
            stage = v.findViewById(R.id.order_stage);
            items = v.findViewById(R.id.order_items);
            total = v.findViewById(R.id.order_total);
            thumbs = v.findViewById(R.id.order_thumbs);
            progress = new View[]{v.findViewById(R.id.order_progress_1), v.findViewById(R.id.order_progress_2),
                    v.findViewById(R.id.order_progress_3), v.findViewById(R.id.order_progress_4)};
        }
    }
}
