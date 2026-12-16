package lk.jiat.luxara.fragment;

import android.animation.ValueAnimator;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.fragment.app.Fragment;

import com.bumptech.glide.Glide;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;

import lk.jiat.luxara.R;
import lk.jiat.luxara.databinding.FragmentOrderDetailsBinding;
import lk.jiat.luxara.databinding.ItemCheckoutLineBinding;
import lk.jiat.luxara.databinding.ItemTimelineBinding;
import lk.jiat.luxara.model.Order;
import lk.jiat.luxara.model.Product;
import lk.jiat.luxara.util.AnimUtils;
import lk.jiat.luxara.util.CartHelper;
import lk.jiat.luxara.util.Format;
import lk.jiat.luxara.util.Nav;
import lk.jiat.luxara.util.OrderStatus;
import lk.jiat.luxara.util.ProductActions;
import lk.jiat.luxara.util.ProductRepository;
import lk.jiat.luxara.util.SystemInsets;

// Order tracking: status hero, step tracker, timeline, items, address and payment summary.
public class OrderDetailsFragment extends Fragment {

    public static final String ARG_ORDER_ID = "orderId";

    private FragmentOrderDetailsBinding binding;
    private String orderId;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) orderId = getArguments().getString(ARG_ORDER_ID);
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentOrderDetailsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        SystemInsets.padTop(binding.odRoot);
        SystemInsets.padBottom(binding.odContent);

        binding.odHeader.headerTitle.setText(getString(R.string.lx_order_hash, Format.orderNumber(orderId)));
        binding.odHeader.headerBack.setOnClickListener(v -> Nav.back(this));
        binding.odHelp.setOnClickListener(v -> new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.lx_help)
                .setMessage(R.string.lx_help_body)
                .setPositiveButton(R.string.lx_ok, null)
                .show());

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null || orderId == null) {
            showNotFound();
            return;
        }
        FirebaseFirestore.getInstance().collection("orders")
                .whereEqualTo("userId", user.getUid())
                .whereEqualTo("orderId", orderId)
                .limit(1)
                .get()
                .addOnSuccessListener(qs -> {
                    if (binding == null) return;
                    if (qs.isEmpty()) {
                        showNotFound();
                        return;
                    }
                    Order order = qs.getDocuments().get(0).toObject(Order.class);
                    if (order == null) {
                        showNotFound();
                        return;
                    }
                    List<String> ids = new ArrayList<>();
                    if (order.getOrderItems() != null) {
                        for (Order.OrderItem it : order.getOrderItems()) ids.add(it.getProductId());
                    }
                    ProductRepository.byIds(ids, new ProductRepository.Callback<Map<String, Product>>() {
                        @Override
                        public void onResult(Map<String, Product> data) {
                            if (binding != null) bind(order, data);
                        }

                        @Override
                        public void onError(Exception e) {
                            if (binding != null) bind(order, new java.util.HashMap<>());
                        }
                    });
                })
                .addOnFailureListener(e -> {
                    if (binding != null) showNotFound();
                });
    }

    private void bind(Order order, Map<String, Product> products) {
        binding.odLoading.setVisibility(View.GONE);
        binding.odScroll.setVisibility(View.VISIBLE);
        AnimUtils.revealChildren(binding.odContent, 0, 70);

        Date placed = order.getOrderDate() == null ? null : order.getOrderDate().toDate();
        binding.odHeader.headerSubtitle.setVisibility(View.VISIBLE);
        binding.odHeader.headerSubtitle.setText(getString(R.string.lx_placed_on, Format.dateTime(placed)));

        int stage = OrderStatus.stage(order.getStatus());
        binding.odStatusOverline.setText(OrderStatus.label(order.getStatus()));
        binding.odStatusTitle.setText(OrderStatus.description(order.getStatus()));
        if (stage == OrderStatus.DELIVERED || stage == OrderStatus.CANCELLED) {
            binding.odEta.setVisibility(View.GONE);
        } else {
            binding.odEta.setText(getString(R.string.lx_eta_by, Format.deliveryWindow(placed, 3, 6)));
        }
        bindTracker(stage);
        bindTimeline(stage, placed);

        // Items
        binding.odItems.removeAllViews();
        double subtotal = 0;
        if (order.getOrderItems() != null) {
            for (Order.OrderItem it : order.getOrderItems()) {
                Product p = products.get(it.getProductId());
                ItemCheckoutLineBinding line = ItemCheckoutLineBinding.inflate(getLayoutInflater(), binding.odItems, false);
                line.lineTitle.setText(p == null ? getString(R.string.lx_collection) : p.getTitle());
                StringBuilder meta = new StringBuilder(getString(R.string.lx_qty_x, it.getQuantity()));
                if (it.getAttributes() != null) {
                    for (Order.OrderItem.Attribute a : it.getAttributes()) {
                        if (a.getValue() == null) continue;
                        meta.append("  ·  ").append(CartHelper.isColorAttr(a.getName(), a.getValue())
                                ? CartHelper.colorName(a.getValue()) : a.getValue());
                    }
                }
                line.lineMeta.setText(meta.toString());
                double unit = it.getUnitPrice() > 0 ? it.getUnitPrice() : (p == null ? 0 : p.getPrice());
                subtotal += unit * it.getQuantity();
                line.linePrice.setText(Format.lkr(unit * it.getQuantity()));
                Glide.with(this).load(ProductRepository.firstImage(p)).placeholder(R.drawable.lx_placeholder)
                        .error(R.drawable.lx_placeholder).centerCrop().into(line.lineImage);
                if (p != null) line.getRoot().setOnClickListener(v -> Nav.openProduct(this, p.getProductId()));
                binding.odItems.addView(line.getRoot());
            }
        }

        // Address
        Order.Address a = order.getShippingAddress();
        if (a != null) {
            binding.odAddressName.setText(a.getName());
            StringBuilder lines = new StringBuilder();
            appendLine(lines, a.getAddress1());
            appendLine(lines, a.getAddress2());
            String cityLine = (a.getCity() == null ? "" : a.getCity()) +
                    (a.getPostcode() == null || a.getPostcode().isEmpty() ? "" : " " + a.getPostcode());
            appendLine(lines, cityLine.trim());
            binding.odAddressLines.setText(lines.toString());
            binding.odAddressContact.setText(joinNonEmpty(a.getContact(), a.getEmail()));
        } else {
            binding.odAddressCard.setVisibility(View.GONE);
        }

        // Payment
        double total = order.getTotalAmount() > 0 ? order.getTotalAmount() : subtotal + CheckoutFragment.SHIPPING_COST;
        double delivery = Math.max(0, total - subtotal);
        binding.odSubtotal.setText(Format.lkrExact(subtotal));
        binding.odDelivery.setText(Format.lkrExact(delivery));
        binding.odTotal.setText(Format.lkrExact(total));
        binding.odPaidVia.setText(stage >= OrderStatus.CONFIRMED ? R.string.lx_paid_via : R.string.lx_awaiting_payment);
    }

    private void bindTracker(int stage) {
        ImageView[] dots = {binding.trackDot0, binding.trackDot1, binding.trackDot2, binding.trackDot3};
        TextView[] labels = {binding.trackLabel0, binding.trackLabel1, binding.trackLabel2, binding.trackLabel3};
        int reached = stage == OrderStatus.CANCELLED ? 0 : stage;
        for (int i = 0; i < dots.length; i++) {
            boolean done = i < reached || (i == reached && stage == OrderStatus.DELIVERED);
            boolean current = i == reached && !done;
            dots[i].setBackgroundResource(done ? R.drawable.bg_lx_circle_gold
                    : current ? R.drawable.bg_lx_timeline_current : R.drawable.bg_lx_timeline_pending);
            dots[i].setImageResource(done ? R.drawable.lx_ic_check : 0);
            ImageViewCompat.setImageTintList(dots[i], ContextCompat.getColorStateList(requireContext(), R.color.lx_noir));
            labels[i].setTextColor(ContextCompat.getColor(requireContext(),
                    i <= reached ? R.color.lx_on_noir : R.color.lx_on_noir_muted));
            if (current) pulseDot(dots[i]);
        }
        // Animate the gold progress line to the current step.
        binding.odTrackSteps.post(() -> {
            if (binding == null) return;
            // Align the rail with the centre of the first and last dots.
            int w = binding.odTrackSteps.getWidth();
            int inset = w / 8;
            android.widget.FrameLayout.LayoutParams bg =
                    (android.widget.FrameLayout.LayoutParams) binding.odTrackLineBg.getLayoutParams();
            bg.setMarginStart(inset);
            bg.setMarginEnd(inset);
            binding.odTrackLineBg.setLayoutParams(bg);
            android.widget.FrameLayout.LayoutParams fillLp =
                    (android.widget.FrameLayout.LayoutParams) binding.odTrackLineFill.getLayoutParams();
            fillLp.setMarginStart(inset);
            binding.odTrackLineFill.setLayoutParams(fillLp);
            int full = w - 2 * inset;
            int target = (int) (full * (reached / 3f));
            ValueAnimator va = ValueAnimator.ofInt(0, target);
            va.setDuration(900);
            va.setStartDelay(300);
            va.setInterpolator(AnimUtils.EASE);
            va.addUpdateListener(an -> {
                if (binding == null) return;
                binding.odTrackLineFill.getLayoutParams().width = (int) an.getAnimatedValue();
                binding.odTrackLineFill.requestLayout();
            });
            va.start();
        });
    }

    private void pulseDot(View dot) {
        ValueAnimator a = ValueAnimator.ofFloat(1f, 1.18f);
        a.setDuration(900);
        a.setRepeatMode(ValueAnimator.REVERSE);
        a.setRepeatCount(ValueAnimator.INFINITE);
        a.addUpdateListener(an -> {
            float s = (float) an.getAnimatedValue();
            dot.setScaleX(s);
            dot.setScaleY(s);
        });
        dot.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(View v) {
            }

            @Override
            public void onViewDetachedFromWindow(View v) {
                a.cancel();
            }
        });
        a.start();
    }

    private void bindTimeline(int stage, Date placed) {
        binding.odTimeline.removeAllViews();
        int[] titles = {R.string.lx_tl_placed, R.string.lx_tl_confirmed, R.string.lx_tl_shipped, R.string.lx_tl_delivered};
        int[] bodies = {R.string.lx_tl_placed_body, R.string.lx_tl_confirmed_body, R.string.lx_tl_shipped_body, R.string.lx_tl_delivered_body};
        int reached = stage == OrderStatus.CANCELLED ? 0 : stage;
        for (int i = 0; i < titles.length; i++) {
            ItemTimelineBinding row = ItemTimelineBinding.inflate(getLayoutInflater(), binding.odTimeline, false);
            boolean done = i <= reached;
            row.timelineDot.setBackgroundResource(i == reached && stage != OrderStatus.DELIVERED
                    ? R.drawable.bg_lx_timeline_current
                    : done ? R.drawable.bg_lx_timeline_done : R.drawable.bg_lx_timeline_pending);
            row.timelineLine.setBackgroundColor(ContextCompat.getColor(requireContext(),
                    i < reached ? R.color.lx_ink : R.color.lx_line));
            row.timelineLine.setVisibility(i == titles.length - 1 ? View.INVISIBLE : View.VISIBLE);
            row.timelineTitle.setText(titles[i]);
            row.timelineTitle.setTextColor(ContextCompat.getColor(requireContext(), done ? R.color.lx_ink : R.color.lx_muted));
            String body = getString(bodies[i]);
            if (done && i <= 1 && placed != null) body = body + " · " + Format.dateTime(placed);
            if (!done) body = getString(R.string.lx_tl_pending);
            row.timelineBody.setText(body);
            binding.odTimeline.addView(row.getRoot());
        }
        if (stage == OrderStatus.CANCELLED) {
            ItemTimelineBinding row = ItemTimelineBinding.inflate(getLayoutInflater(), binding.odTimeline, false);
            row.timelineDot.setBackgroundResource(R.drawable.bg_lx_pill_danger);
            row.timelineLine.setVisibility(View.INVISIBLE);
            row.timelineTitle.setText(R.string.lx_status_cancelled);
            row.timelineTitle.setTextColor(ContextCompat.getColor(requireContext(), R.color.lx_danger));
            row.timelineBody.setText(R.string.lx_stage_cancelled);
            binding.odTimeline.addView(row.getRoot(), 1);
        }
    }

    private static void appendLine(StringBuilder sb, String s) {
        if (s == null || s.trim().isEmpty()) return;
        if (sb.length() > 0) sb.append("\n");
        sb.append(s.trim());
    }

    private static String joinNonEmpty(String a, String b) {
        boolean ha = a != null && !a.trim().isEmpty();
        boolean hb = b != null && !b.trim().isEmpty();
        if (ha && hb) return a.trim() + "  ·  " + b.trim();
        return ha ? a.trim() : hb ? b.trim() : "";
    }

    private void showNotFound() {
        if (binding == null) return;
        binding.odLoading.setVisibility(View.GONE);
        binding.odScroll.setVisibility(View.GONE);
        binding.odEmptyScroll.setVisibility(View.VISIBLE);
        binding.odEmpty.emptyIcon.setImageResource(R.drawable.lx_ic_box);
        binding.odEmpty.emptyTitle.setText(R.string.lx_order_not_found);
        binding.odEmpty.emptyBody.setText(R.string.lx_load_error);
        binding.odEmpty.emptyAction.setVisibility(View.VISIBLE);
        binding.odEmpty.emptyAction.setText(R.string.lx_my_orders);
        binding.odEmpty.emptyAction.setOnClickListener(v -> Nav.push(this, new OrdersFragment()));
    }

    @Override
    public void onResume() {
        super.onResume();
        ProductActions.chrome(this, false, false);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
