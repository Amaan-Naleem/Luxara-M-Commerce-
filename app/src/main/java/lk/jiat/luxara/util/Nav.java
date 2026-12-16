package lk.jiat.luxara.util;

import android.os.Bundle;

import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;

import lk.jiat.luxara.R;
import lk.jiat.luxara.fragment.ListingFragment;
import lk.jiat.luxara.fragment.ProductDetailsFragment;

// Consistent push navigation with shared-axis style transitions.
public final class Nav {

    private Nav() {
    }

    public static void push(Fragment from, Fragment to) {
        if (from == null || !from.isAdded()) return;
        push(from.getParentFragmentManager(), to);
    }

    public static void push(FragmentManager fm, Fragment to) {
        fm.beginTransaction()
                .setReorderingAllowed(true)
                .setCustomAnimations(R.anim.lx_push_enter, R.anim.lx_push_exit, R.anim.lx_pop_enter, R.anim.lx_pop_exit)
                .replace(R.id.fragment_container, to)
                .addToBackStack(null)
                .commit();
    }

    public static void openProduct(Fragment from, String productId) {
        Bundle bundle = new Bundle();
        bundle.putString("productId", productId);
        ProductDetailsFragment f = new ProductDetailsFragment();
        f.setArguments(bundle);
        push(from, f);
    }

    public static void openCategory(Fragment from, String categoryId, String categoryName) {
        Bundle bundle = new Bundle();
        bundle.putString("categoryId", categoryId);
        bundle.putString("categoryName", categoryName);
        ListingFragment f = new ListingFragment();
        f.setArguments(bundle);
        push(from, f);
    }

    public static void back(Fragment from) {
        if (from == null || !from.isAdded()) return;
        from.requireActivity().getOnBackPressedDispatcher().onBackPressed();
    }
}
