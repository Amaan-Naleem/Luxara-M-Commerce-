package lk.jiat.luxara.fragment;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import lk.jiat.luxara.R;
import lk.jiat.luxara.activity.MainActivity;
import lk.jiat.luxara.adapter.OrderAdapter;
import lk.jiat.luxara.databinding.FragmentOrdersBinding;
import lk.jiat.luxara.model.Order;
import lk.jiat.luxara.model.Product;
import lk.jiat.luxara.util.AnimUtils;
import lk.jiat.luxara.util.Format;
import lk.jiat.luxara.util.Nav;
import lk.jiat.luxara.util.OrderStatus;
import lk.jiat.luxara.util.ProductActions;
import lk.jiat.luxara.util.ProductRepository;
import lk.jiat.luxara.util.SystemInsets;

// Order history for the signed-in shopper (reads the existing "orders" collection).
public class OrdersFragment extends Fragment {

    private FragmentOrdersBinding binding;
    private OrderAdapter adapter;
    private final List<Order> all = new ArrayList<>();
    private Map<String, Product> productMap;

    public OrdersFragment() {
        // Required empty public constructor
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        binding = FragmentOrdersBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        SystemInsets.padTop(binding.ordersRoot);
        SystemInsets.padBottom(binding.ordersRecycler);

        binding.ordersHeader.headerTitle.setText(R.string.lx_my_orders);
        binding.ordersHeader.headerBack.setOnClickListener(v -> Nav.back(this));

        adapter = new OrderAdapter(order -> {
            Bundle args = new Bundle();
            args.putString(OrderDetailsFragment.ARG_ORDER_ID, order.getOrderId());
            OrderDetailsFragment f = new OrderDetailsFragment();
            f.setArguments(args);
            Nav.push(this, f);
        });
        binding.ordersRecycler.setLayoutManager(new LinearLayoutManager(getContext()));
        binding.ordersRecycler.setAdapter(adapter);
        binding.ordersFilter.setOnCheckedStateChangeListener((g, ids) -> applyFilter());

        load();
    }

    private void load() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            binding.ordersLoading.setVisibility(View.GONE);
            showEmpty(false);
            return;
        }
        FirebaseFirestore.getInstance().collection("orders")
                .whereEqualTo("userId", user.getUid())
                .get()
                .addOnSuccessListener(qs -> {
                    if (binding == null) return;
                    all.clear();
                    all.addAll(qs.toObjects(Order.class));
                    // Newest first (sorted on device to avoid needing a composite index).
                    Collections.sort(all, (a, b) -> {
                        long ta = a.getOrderDate() == null ? 0 : a.getOrderDate().toDate().getTime();
                        long tb = b.getOrderDate() == null ? 0 : b.getOrderDate().toDate().getTime();
                        return Long.compare(tb, ta);
                    });
                    List<String> ids = new ArrayList<>();
                    for (Order o : all) {
                        if (o.getOrderItems() == null) continue;
                        for (Order.OrderItem it : o.getOrderItems()) {
                            if (it.getProductId() != null && !ids.contains(it.getProductId())) ids.add(it.getProductId());
                        }
                    }
                    ProductRepository.byIds(ids, new ProductRepository.Callback<Map<String, Product>>() {
                        @Override
                        public void onResult(Map<String, Product> data) {
                            productMap = data;
                            if (binding == null) return;
                            binding.ordersLoading.setVisibility(View.GONE);
                            applyFilter();
                        }

                        @Override
                        public void onError(Exception e) {
                            onResult(new java.util.HashMap<>());
                        }
                    });
                })
                .addOnFailureListener(e -> {
                    if (binding == null) return;
                    binding.ordersLoading.setVisibility(View.GONE);
                    showEmpty(true);
                });
    }

    private void applyFilter() {
        if (binding == null) return;
        int checked = binding.ordersFilter.getCheckedChipId();
        List<Order> list = new ArrayList<>();
        for (Order o : all) {
            if (checked == R.id.orders_filter_active && !OrderStatus.isActive(o.getStatus())) continue;
            if (checked == R.id.orders_filter_done && OrderStatus.stage(o.getStatus()) != OrderStatus.DELIVERED) continue;
            list.add(o);
        }
        binding.ordersHeader.headerSubtitle.setVisibility(View.VISIBLE);
        binding.ordersHeader.headerSubtitle.setText(all.size() == 1 ? "1 order" : all.size() + " orders");
        adapter.submit(list, productMap);
        if (all.isEmpty()) {
            showEmpty(false);
        } else {
            binding.ordersEmptyScroll.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
            if (list.isEmpty()) {
                binding.ordersEmpty.emptyIcon.setImageResource(R.drawable.lx_ic_box);
                binding.ordersEmpty.emptyTitle.setText(R.string.lx_orders_filter_empty);
                binding.ordersEmpty.emptyBody.setText("");
                binding.ordersEmpty.emptyAction.setVisibility(View.GONE);
            }
        }
    }

    private void showEmpty(boolean error) {
        binding.ordersFilterScroll.setVisibility(View.GONE);
        binding.ordersEmptyScroll.setVisibility(View.VISIBLE);
        binding.ordersEmpty.emptyIcon.setImageResource(error ? R.drawable.lx_ic_returns : R.drawable.lx_ic_box);
        binding.ordersEmpty.emptyTitle.setText(error ? R.string.lx_load_error_title : R.string.lx_orders_empty_title);
        binding.ordersEmpty.emptyBody.setText(error ? R.string.lx_load_error : R.string.lx_orders_empty_body);
        binding.ordersEmpty.emptyAction.setVisibility(View.VISIBLE);
        binding.ordersEmpty.emptyAction.setText(error ? R.string.lx_retry : R.string.lx_start_shopping);
        binding.ordersEmpty.emptyAction.setOnClickListener(v -> {
            if (error) {
                binding.ordersEmptyScroll.setVisibility(View.GONE);
                binding.ordersFilterScroll.setVisibility(View.VISIBLE);
                binding.ordersLoading.setVisibility(View.VISIBLE);
                load();
            } else if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).resetToTab(R.id.bottom_nav_categories);
            }
        });
        AnimUtils.reveal(binding.ordersEmpty.getRoot(), 0);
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
