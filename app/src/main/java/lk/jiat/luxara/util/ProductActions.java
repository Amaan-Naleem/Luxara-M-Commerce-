package lk.jiat.luxara.util;

import android.view.View;

import androidx.fragment.app.Fragment;

import lk.jiat.luxara.activity.MainActivity;
import lk.jiat.luxara.adapter.ProductAdapter;
import lk.jiat.luxara.model.Product;

// Default card behaviour: open details, quick-add sheet, fly-to-bag + confirmation.
public final class ProductActions {

    private ProductActions() {
    }

    public static ProductAdapter.Listener forFragment(Fragment fragment) {
        return new ProductAdapter.Listener() {
            @Override
            public void onProductClick(Product product, View card) {
                Nav.openProduct(fragment, product.getProductId());
            }

            @Override
            public void onQuickAdd(Product product, View imageView) {
                if (!fragment.isAdded()) return;
                QuickAddSheet.show(fragment.requireContext(), product, (p, qty) -> onAdded(fragment, p, imageView));
            }
        };
    }

    public static void onAdded(Fragment fragment, Product product, View imageView) {
        if (!fragment.isAdded()) return;
        if (fragment.requireActivity() instanceof MainActivity) {
            MainActivity main = (MainActivity) fragment.requireActivity();
            main.flyToBag(imageView);
            main.showAddedToBag(product.getTitle());
        }
    }

    public static void chrome(Fragment fragment, boolean toolbar, boolean bottomNav) {
        if (fragment.getActivity() instanceof MainActivity) {
            ((MainActivity) fragment.getActivity()).setChrome(toolbar, bottomNav);
        }
    }
}
