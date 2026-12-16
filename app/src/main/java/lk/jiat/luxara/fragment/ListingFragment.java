package lk.jiat.luxara.fragment;

import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;

import com.google.android.gms.tasks.OnFailureListener;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import lk.jiat.luxara.R;
import lk.jiat.luxara.activity.MainActivity;
import lk.jiat.luxara.adapter.ProductAdapter;
import lk.jiat.luxara.databinding.FragmentListingBinding;
import lk.jiat.luxara.model.Product;
import lk.jiat.luxara.util.AnimUtils;
import lk.jiat.luxara.util.Format;
import lk.jiat.luxara.util.Nav;
import lk.jiat.luxara.util.ProductActions;
import lk.jiat.luxara.util.SystemInsets;


public class ListingFragment extends Fragment {

    private FragmentListingBinding binding;
    private ProductAdapter adapter;
    private String categoryId;
    private String categoryName;
    private final List<Product> original = new ArrayList<>();

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            categoryId = getArguments().getString("categoryId");
            categoryName = getArguments().getString("categoryName");
        }
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        binding = FragmentListingBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        SystemInsets.padTop(binding.listingRoot);
        SystemInsets.padBottom(binding.recyclerViewLkistening);

        binding.listingHeader.headerTitle.setText(categoryName == null ? getString(R.string.lx_collection) : categoryName);
        binding.listingHeader.headerBack.setOnClickListener(v -> Nav.back(this));
        binding.listingHeader.headerAction.setVisibility(View.VISIBLE);
        binding.listingHeader.headerAction.setImageResource(R.drawable.lx_ic_search);
        binding.listingHeader.headerAction.setContentDescription(getString(R.string.lx_cd_search));
        binding.listingHeader.headerAction.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) ((MainActivity) getActivity()).openSearch();
        });

        adapter = new ProductAdapter(null, 0, ProductActions.forFragment(this));
        binding.recyclerViewLkistening.setLayoutManager(new GridLayoutManager(getContext(), 2));
        binding.recyclerViewLkistening.setAdapter(adapter);
        AnimUtils.pulse(binding.listingSkeleton.getRoot());

        binding.listingSort.setOnCheckedStateChangeListener((group, ids) -> applySort());

        FirebaseFirestore db = FirebaseFirestore.getInstance();
        db.collection("products")
                .whereEqualTo("categoryId", categoryId)
                .orderBy("title", Query.Direction.ASCENDING)
                .get()
                .addOnSuccessListener(ds -> {
                    if (binding == null) return;
                    hideSkeleton();
                    List<Product> products = ds.toObjects(Product.class);
                    original.clear();
                    original.addAll(products);
                    binding.listingHeader.headerSubtitle.setVisibility(View.VISIBLE);
                    binding.listingHeader.headerSubtitle.setText(Format.items(products.size()));
                    if (products.isEmpty()) {
                        showEmpty();
                    } else {
                        applySort();
                    }
                }).addOnFailureListener(new OnFailureListener() {
                    @Override
                    public void onFailure(@NonNull Exception e) {
                        Log.e("Firestore", "Error:" + e.getMessage());
                        if (binding == null) return;
                        hideSkeleton();
                        showEmpty();
                    }
                });
    }

    private void applySort() {
        if (binding == null) return;
        List<Product> list = new ArrayList<>(original);
        int checked = binding.listingSort.getCheckedChipId();
        if (checked == R.id.sort_price_low) {
            Collections.sort(list, (a, b) -> Double.compare(a.getPrice(), b.getPrice()));
        } else if (checked == R.id.sort_price_high) {
            Collections.sort(list, (a, b) -> Double.compare(b.getPrice(), a.getPrice()));
        } else if (checked == R.id.sort_rating) {
            Collections.sort(list, (a, b) -> Double.compare(b.getRating(), a.getRating()));
        }
        adapter.submit(list);
    }

    private void showEmpty() {
        binding.listingEmptyScroll.setVisibility(View.VISIBLE);
        binding.listingSortScroll.setVisibility(View.GONE);
        binding.listingEmpty.emptyIcon.setImageResource(R.drawable.lx_ic_sparkle);
        binding.listingEmpty.emptyTitle.setText(R.string.lx_no_products_title);
        binding.listingEmpty.emptyBody.setText(R.string.lx_no_products_body);
        binding.listingEmpty.emptyAction.setVisibility(View.VISIBLE);
        binding.listingEmpty.emptyAction.setText(R.string.lx_back_to_categories);
        binding.listingEmpty.emptyAction.setOnClickListener(v -> Nav.back(this));
        AnimUtils.reveal(binding.listingEmpty.getRoot(), 0);
    }

    private void hideSkeleton() {
        AnimUtils.stopPulse(binding.listingSkeleton.getRoot());
        binding.listingSkeleton.getRoot().setVisibility(View.GONE);
    }

    @Override
    public void onResume() {
        super.onResume();
        ProductActions.chrome(this, false, false);
        if (adapter != null) adapter.notifyDataSetChanged();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
