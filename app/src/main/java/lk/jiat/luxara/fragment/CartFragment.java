package lk.jiat.luxara.fragment;

import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import lk.jiat.luxara.R;
import lk.jiat.luxara.activity.MainActivity;
import lk.jiat.luxara.activity.SignInActivity;
import lk.jiat.luxara.adapter.CartAdapter;
import lk.jiat.luxara.databinding.FragmentCartBinding;
import lk.jiat.luxara.model.CartItem;
import lk.jiat.luxara.model.Product;
import lk.jiat.luxara.util.AnimUtils;
import lk.jiat.luxara.util.Format;
import lk.jiat.luxara.util.Nav;
import lk.jiat.luxara.util.ProductActions;

public class CartFragment extends Fragment {

    private FragmentCartBinding binding;
    private ListenerRegistration registration;
    private CollectionReference cartRef;
    private CartAdapter adapter;
    private final Map<String, Product> productCache = new HashMap<>();
    private double shownTotal = 0;
    private double shownSubtotal = 0;
    private boolean firstRender = true;

    public CartFragment() {
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentCartBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            binding.cartLoading.setVisibility(View.GONE);
            showEmpty(true);
            return;
        }

        String uid = FirebaseAuth.getInstance().getCurrentUser().getUid();
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        cartRef = db.collection("users").document(uid).collection("cart");

        adapter = new CartAdapter(new CartAdapter.OnCartActionListener() {
            @Override
            public void onRemove(CartAdapter.Row row) {
                removeWithUndo(row);
            }

            @Override
            public void onQuantityChange(CartAdapter.Row row, int newQuantity) {
                cartRef.document(row.item.getProductId()).update("quantity", newQuantity);
            }

            @Override
            public void onOpen(CartAdapter.Row row) {
                Nav.openProduct(CartFragment.this, row.item.getProductId());
            }
        });
        binding.cartRecycler.setLayoutManager(new LinearLayoutManager(getContext()));
        binding.cartRecycler.setAdapter(adapter);
        attachSwipeToDelete();

        binding.cartDelivery.setText(Format.lkr(CheckoutFragment.SHIPPING_COST));

        registration = cartRef.addSnapshotListener((snap, e) -> {
            if (binding == null || snap == null) return;
            List<CartItem> items = snap.toObjects(CartItem.class);
            loadProductsThenRender(db, items);
        });

        binding.cartBtnProceed.setOnClickListener(v -> {
            AnimUtils.bounce(v);
            CheckoutFragment checkoutFragment = new CheckoutFragment();
            Nav.push(this, checkoutFragment);
        });
    }

    private void removeWithUndo(CartAdapter.Row row) {
        CartItem removed = row.item;
        cartRef.document(removed.getProductId()).delete();
        if (binding == null) return;
        Snackbar sb = Snackbar.make(binding.getRoot(),
                getString(R.string.lx_removed_named, row.product.getTitle()), Snackbar.LENGTH_LONG)
                .setAction(R.string.lx_undo, v -> cartRef.document(removed.getProductId()).set(removed));
        if (getActivity() instanceof MainActivity) {
            View anchor = ((MainActivity) getActivity()).getSnackbarAnchor();
            if (anchor != null) sb.setAnchorView(anchor);
        }
        sb.show();
    }

    // Swipe left to remove, with a red "Remove" reveal behind the card.
    private void attachSwipeToDelete() {
        final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setColor(ContextCompat.getColor(requireContext(), R.color.lx_danger));
        final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
        text.setColor(ContextCompat.getColor(requireContext(), R.color.lx_white));
        text.setTextSize(13 * getResources().getDisplayMetrics().scaledDensity);
        text.setTypeface(androidx.core.content.res.ResourcesCompat.getFont(requireContext(), R.font.jakarta_bold));
        final Drawable icon = ContextCompat.getDrawable(requireContext(), R.drawable.lx_ic_trash);
        if (icon != null) {
            icon.mutate().setTint(ContextCompat.getColor(requireContext(), R.color.lx_white));
        }
        final float density = getResources().getDisplayMetrics().density;
        final String label = getString(R.string.lx_remove);

        new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT) {
            @Override
            public boolean onMove(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder vh, @NonNull RecyclerView.ViewHolder t) {
                return false;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder vh, int direction) {
                CartAdapter.Row row = adapter.getRow(vh.getBindingAdapterPosition());
                if (row != null) removeWithUndo(row);
                else adapter.notifyDataSetChanged();
            }

            @Override
            public void onChildDraw(@NonNull Canvas c, @NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder vh,
                                    float dX, float dY, int actionState, boolean active) {
                View card = vh.itemView.findViewById(R.id.cart_card);
                if (dX < 0 && card != null) {
                    float left = vh.itemView.getLeft() + card.getLeft();
                    float top = vh.itemView.getTop() + card.getTop();
                    float right = vh.itemView.getLeft() + card.getRight();
                    float bottom = vh.itemView.getTop() + card.getBottom();
                    RectF r = new RectF(Math.max(left, right + dX), top, right, bottom);
                    c.drawRoundRect(r, 18 * density, 18 * density, bg);
                    float cy = (top + bottom) / 2f;
                    float textW = text.measureText(label);
                    float x = right - 20 * density - textW;
                    if (r.width() > textW + 60 * density) {
                        c.drawText(label, x, cy + text.getTextSize() / 3f, text);
                        if (icon != null) {
                            int s = (int) (18 * density);
                            int il = (int) (x - 8 * density - s);
                            icon.setBounds(il, (int) (cy - s / 2f), il + s, (int) (cy + s / 2f));
                            icon.draw(c);
                        }
                    }
                }
                super.onChildDraw(c, rv, vh, dX, dY, actionState, active);
            }
        }).attachToRecyclerView(binding.cartRecycler);
    }

    private void loadProductsThenRender(FirebaseFirestore db, List<CartItem> items) {
        Set<String> missing = new HashSet<>();
        for (CartItem i : items) {
            if (i.getProductId() != null && !productCache.containsKey(i.getProductId()))
                missing.add(i.getProductId());
        }

        if (missing.isEmpty()) {
            render(items);
            return;
        }

        int[] remaining = {missing.size()};
        for (String id : missing) {
            db.collection("products").whereEqualTo("productId", id).get()
                    .addOnCompleteListener(task -> {
                        if (task.isSuccessful() && !task.getResult().isEmpty()) {
                            Product p = task.getResult().getDocuments().get(0).toObject(Product.class);
                            if (p != null) productCache.put(id, p);
                        }
                        if (--remaining[0] == 0) render(items);
                    });
        }
    }

    private void render(List<CartItem> items) {
        if (binding == null) return;
        binding.cartLoading.setVisibility(View.GONE);

        List<CartAdapter.Row> rows = new ArrayList<>();
        double total = 0;
        int count = 0;
        for (CartItem i : items) {
            Product p = productCache.get(i.getProductId());
            if (p == null) continue;
            rows.add(new CartAdapter.Row(i, p));
            total += p.getPrice() * i.getQuantity();
            count += i.getQuantity();
        }

        adapter.setRows(rows);

        boolean empty = rows.isEmpty();
        if (empty) {
            showEmpty(false);
        } else {
            binding.cartEmpty.setVisibility(View.GONE);
            if (binding.cartCartItems.getVisibility() != View.VISIBLE) {
                binding.cartCartItems.setVisibility(View.VISIBLE);
                AnimUtils.reveal(binding.cartHeader, 0);
                AnimUtils.reveal(binding.cartSummary, 120);
            }
        }
        binding.cartCount.setText(Format.items(count));

        double grand = total + CheckoutFragment.SHIPPING_COST;
        if (firstRender) {
            binding.cartSubtotal.setText(Format.lkr(total));
            binding.cartTextTotal.setText(Format.lkr(grand));
            firstRender = false;
        } else {
            AnimUtils.countTo(binding.cartSubtotal, shownSubtotal, total);
            AnimUtils.countTo(binding.cartTextTotal, shownTotal, grand);
        }
        shownSubtotal = total;
        shownTotal = grand;
    }

    private void showEmpty(boolean guest) {
        binding.cartCartItems.setVisibility(View.GONE);
        binding.cartEmpty.setVisibility(View.VISIBLE);
        binding.cartEmptyState.emptyIcon.setImageResource(guest ? R.drawable.lx_ic_user : R.drawable.lx_ic_bag);
        binding.cartEmptyState.emptyTitle.setText(guest ? R.string.lx_bag_guest_title : R.string.lx_bag_empty_title);
        binding.cartEmptyState.emptyBody.setText(guest ? R.string.lx_bag_guest_body : R.string.lx_bag_empty_body);
        binding.cartEmptyState.emptyAction.setVisibility(View.VISIBLE);
        binding.cartEmptyState.emptyAction.setText(guest ? R.string.lx_sign_in : R.string.lx_start_shopping);
        binding.cartEmptyState.emptyAction.setOnClickListener(v -> {
            if (guest) {
                startActivity(new Intent(requireContext(), SignInActivity.class));
            } else if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).selectTab(R.id.bottom_nav_categories);
            }
        });
        AnimUtils.reveal(binding.cartEmptyState.getRoot(), 0);
    }

    @Override
    public void onResume() {
        super.onResume();
        ProductActions.chrome(this, true, true);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (registration != null) registration.remove();
        binding = null;
    }
}
