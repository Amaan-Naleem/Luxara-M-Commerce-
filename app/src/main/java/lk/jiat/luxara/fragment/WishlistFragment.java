package lk.jiat.luxara.fragment;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;

import com.google.android.material.snackbar.Snackbar;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import lk.jiat.luxara.R;
import lk.jiat.luxara.activity.MainActivity;
import lk.jiat.luxara.adapter.ProductAdapter;
import lk.jiat.luxara.databinding.FragmentWishlistBinding;
import lk.jiat.luxara.model.Product;
import lk.jiat.luxara.util.AnimUtils;
import lk.jiat.luxara.util.Format;
import lk.jiat.luxara.util.Nav;
import lk.jiat.luxara.util.ProductActions;
import lk.jiat.luxara.util.ProductRepository;
import lk.jiat.luxara.util.QuickAddSheet;
import lk.jiat.luxara.util.WishlistStore;


public class WishlistFragment extends Fragment {

    private FragmentWishlistBinding binding;
    private ProductAdapter adapter;

    public WishlistFragment() {
        // Required empty public constructor
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        binding = FragmentWishlistBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        AnimUtils.reveal(binding.wishlistHeader, 40);

        adapter = new ProductAdapter(null, 0, new ProductAdapter.Listener() {
            @Override
            public void onProductClick(Product product, View card) {
                Nav.openProduct(WishlistFragment.this, product.getProductId());
            }

            @Override
            public void onQuickAdd(Product product, View imageView) {
                QuickAddSheet.show(requireContext(), product,
                        (p, q) -> ProductActions.onAdded(WishlistFragment.this, p, imageView));
            }

            @Override
            public void onWishlistChanged(Product product, boolean saved) {
                if (!saved) {
                    adapter.remove(product);
                    updateHeader();
                    Snackbar sb = Snackbar.make(binding.getRoot(), R.string.lx_removed_wishlist, Snackbar.LENGTH_LONG)
                            .setAction(R.string.lx_undo, v -> {
                                WishlistStore.toggle(requireContext(), product.getProductId());
                                load();
                            });
                    if (getActivity() instanceof MainActivity) {
                        View anchor = ((MainActivity) getActivity()).getSnackbarAnchor();
                        if (anchor != null) sb.setAnchorView(anchor);
                    }
                    sb.show();
                }
            }
        });
        binding.wishlistRecycler.setLayoutManager(new GridLayoutManager(getContext(), 2));
        binding.wishlistRecycler.setAdapter(adapter);
        load();
    }

    private void load() {
        if (binding == null) return;
        List<String> ids = WishlistStore.ids(requireContext());
        if (ids.isEmpty()) {
            adapter.submit(new ArrayList<>());
            updateHeader();
            return;
        }
        binding.wishlistSkeleton.getRoot().setVisibility(adapter.getItemCount() == 0 ? View.VISIBLE : View.GONE);
        AnimUtils.pulse(binding.wishlistSkeleton.getRoot());
        ProductRepository.byIds(ids, new ProductRepository.Callback<Map<String, Product>>() {
            @Override
            public void onResult(Map<String, Product> data) {
                if (binding == null) return;
                AnimUtils.stopPulse(binding.wishlistSkeleton.getRoot());
                binding.wishlistSkeleton.getRoot().setVisibility(View.GONE);
                List<Product> list = new ArrayList<>();
                // Most recently saved first.
                for (int i = ids.size() - 1; i >= 0; i--) {
                    Product p = data.get(ids.get(i));
                    if (p != null) list.add(p);
                }
                adapter.submit(list);
                updateHeader();
            }

            @Override
            public void onError(Exception e) {
                if (binding == null) return;
                AnimUtils.stopPulse(binding.wishlistSkeleton.getRoot());
                binding.wishlistSkeleton.getRoot().setVisibility(View.GONE);
                updateHeader();
            }
        });
    }

    private void updateHeader() {
        if (binding == null) return;
        int n = adapter.getItemCount();
        binding.wishlistCount.setText(n == 0 ? getString(R.string.lx_saved) : Format.items(n) + " " + getString(R.string.lx_saved_suffix));
        boolean empty = n == 0;
        binding.wishlistEmptyScroll.setVisibility(empty ? View.VISIBLE : View.GONE);
        if (empty) {
            binding.wishlistEmpty.emptyIcon.setImageResource(R.drawable.lx_ic_heart);
            binding.wishlistEmpty.emptyTitle.setText(R.string.lx_wishlist_empty_title);
            binding.wishlistEmpty.emptyBody.setText(R.string.lx_wishlist_empty_body);
            binding.wishlistEmpty.emptyAction.setVisibility(View.VISIBLE);
            binding.wishlistEmpty.emptyAction.setText(R.string.lx_start_shopping);
            binding.wishlistEmpty.emptyAction.setOnClickListener(v -> {
                if (getActivity() instanceof MainActivity) {
                    ((MainActivity) getActivity()).selectTab(R.id.bottom_nav_categories);
                }
            });
            AnimUtils.reveal(binding.wishlistEmpty.getRoot(), 0);
        }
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
