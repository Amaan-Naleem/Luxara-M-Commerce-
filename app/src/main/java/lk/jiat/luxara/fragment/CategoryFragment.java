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

import java.util.List;
import java.util.Locale;

import lk.jiat.luxara.R;
import lk.jiat.luxara.adapter.CategoryAdapter;
import lk.jiat.luxara.databinding.FragmentCategoryBinding;
import lk.jiat.luxara.model.Category;
import lk.jiat.luxara.util.AnimUtils;
import lk.jiat.luxara.util.Nav;
import lk.jiat.luxara.util.ProductActions;
import lk.jiat.luxara.util.ProductRepository;

public class CategoryFragment extends Fragment {
    private FragmentCategoryBinding binding;
    private CategoryAdapter adapter;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        binding = FragmentCategoryBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        binding.recyclerViewCategories.setLayoutManager(new GridLayoutManager(getContext(), 2));
        AnimUtils.reveal(binding.categoryHeader, 40);
        AnimUtils.pulse(binding.categorySkeleton.getRoot());
        load();
    }

    private void load() {
        binding.categoryEmpty.getRoot().setVisibility(View.GONE);
        ProductRepository.categories(new ProductRepository.Callback<List<Category>>() {
            @Override
            public void onResult(List<Category> categories) {
                if (binding == null) return;
                hideSkeleton();
                binding.categoryCount.setText(String.format(Locale.US, "%d %s", categories.size(),
                        getString(R.string.lx_departments)));
                adapter = new CategoryAdapter(categories, category ->
                        Nav.openCategory(CategoryFragment.this, category.getCategoryId(), category.getName()));
                binding.recyclerViewCategories.setAdapter(adapter);
            }

            @Override
            public void onError(Exception e) {
                Log.e("Firestore", "Error:" + e.getMessage());
                if (binding == null) return;
                hideSkeleton();
                binding.categoryEmpty.getRoot().setVisibility(View.VISIBLE);
                binding.categoryEmpty.emptyIcon.setImageResource(R.drawable.lx_ic_returns);
                binding.categoryEmpty.emptyTitle.setText(R.string.lx_load_error_title);
                binding.categoryEmpty.emptyBody.setText(R.string.lx_load_error);
                binding.categoryEmpty.emptyAction.setVisibility(View.VISIBLE);
                binding.categoryEmpty.emptyAction.setText(R.string.lx_retry);
                binding.categoryEmpty.emptyAction.setOnClickListener(v -> load());
            }
        });
    }

    private void hideSkeleton() {
        AnimUtils.stopPulse(binding.categorySkeleton.getRoot());
        binding.categorySkeleton.getRoot().setVisibility(View.GONE);
    }

    @Override
    public void onResume() {
        super.onResume();
        ProductActions.chrome(this, true, true);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
