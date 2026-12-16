package lk.jiat.luxara.fragment;

import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.auth.FirebaseAuth;

import lk.jiat.luxara.R;
import lk.jiat.luxara.activity.MainActivity;
import lk.jiat.luxara.databinding.FragmentSettingBinding;
import lk.jiat.luxara.databinding.ViewMenuRowBinding;
import lk.jiat.luxara.util.AnimUtils;
import lk.jiat.luxara.util.Nav;
import lk.jiat.luxara.util.ProductActions;
import lk.jiat.luxara.util.SystemInsets;
import lk.jiat.luxara.util.WishlistStore;

public class SettingFragment extends Fragment {

    private FragmentSettingBinding binding;

    public SettingFragment() {
        // Required empty public constructor
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        binding = FragmentSettingBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        SystemInsets.padTop(binding.settingsRoot);
        binding.settingsHeader.headerTitle.setText(R.string.lx_settings);
        binding.settingsHeader.headerBack.setOnClickListener(v -> Nav.back(this));

        row(binding.settingsAccount, R.drawable.lx_ic_user, R.string.lx_settings_account, getString(R.string.lx_settings_account_sub), v -> {
            if (getActivity() instanceof MainActivity) ((MainActivity) getActivity()).resetToTab(R.id.bottom_nav_profile);
        });
        binding.settingsAccount.getRoot().setVisibility(FirebaseAuth.getInstance().getCurrentUser() == null ? View.GONE : View.VISIBLE);

        row(binding.settingsSearch, R.drawable.lx_ic_clock, R.string.lx_settings_search, getString(R.string.lx_settings_search_sub), v -> {
            requireContext().getSharedPreferences("luxara_search", Context.MODE_PRIVATE).edit().clear().apply();
            Snackbar.make(binding.getRoot(), R.string.lx_search_cleared, Snackbar.LENGTH_SHORT).show();
        });
        row(binding.settingsWishlist, R.drawable.lx_ic_heart, R.string.lx_settings_wishlist, getString(R.string.lx_settings_wishlist_sub), v ->
                new MaterialAlertDialogBuilder(requireContext())
                        .setTitle(R.string.lx_settings_wishlist)
                        .setMessage(R.string.lx_clear_wishlist_confirm)
                        .setNegativeButton(R.string.lx_cancel, null)
                        .setPositiveButton(R.string.lx_clear, (d, w) -> {
                            WishlistStore.clear(requireContext());
                            Snackbar.make(binding.getRoot(), R.string.lx_wishlist_cleared, Snackbar.LENGTH_SHORT).show();
                        }).show());
        row(binding.settingsPayments, R.drawable.lx_ic_card, R.string.lx_settings_payments, getString(R.string.lx_settings_payments_sub), null);

        String version = "1.0";
        try {
            version = requireContext().getPackageManager().getPackageInfo(requireContext().getPackageName(), 0).versionName;
        } catch (Exception ignored) {
        }
        row(binding.settingsVersion, R.drawable.lx_ic_sparkle, R.string.lx_settings_version, version, null);

        AnimUtils.revealChildren(binding.settingsContent, 40, 60);
    }

    private void row(ViewMenuRowBinding r, int icon, int title, String sub, View.OnClickListener click) {
        r.menuIcon.setImageResource(icon);
        r.menuTitle.setText(title);
        r.menuSub.setVisibility(View.VISIBLE);
        r.menuSub.setText(sub);
        if (click == null) {
            r.menuChevron.setVisibility(View.GONE);
            r.getRoot().setClickable(false);
            r.getRoot().setBackground(null);
        } else {
            r.getRoot().setOnClickListener(click);
        }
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
