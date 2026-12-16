package lk.jiat.luxara.fragment;

import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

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
import com.google.firebase.firestore.ListenerRegistration;

import lk.jiat.luxara.R;
import lk.jiat.luxara.activity.MainActivity;
import lk.jiat.luxara.databinding.FragmentProfileBinding;
import lk.jiat.luxara.databinding.ViewMenuRowBinding;
import lk.jiat.luxara.model.User;
import lk.jiat.luxara.util.AnimUtils;
import lk.jiat.luxara.util.Nav;
import lk.jiat.luxara.util.ProductActions;
import lk.jiat.luxara.util.WishlistStore;

public class ProfileFragment extends Fragment {

    private FragmentProfileBinding binding;
    private FirebaseAuth firebaseAuth;
    private FirebaseFirestore firebaseFirestore;
    private ListenerRegistration userListener;
    private User currentUser;

    public ProfileFragment() {
        // Required empty public constructor
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        binding = FragmentProfileBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        firebaseAuth = FirebaseAuth.getInstance();
        firebaseFirestore = FirebaseFirestore.getInstance();
        binding.profileCard.setClipToOutline(true);

        FirebaseUser user = firebaseAuth.getCurrentUser();
        if (user != null) {
            observeUserData(user.getUid());
            loadOrderCount(user.getUid());
        }

        setupMenu();
        AnimUtils.revealChildren(binding.profileContent, 40, 60);

        binding.btnUpdateProfile.setOnClickListener(v -> updateProfile());

        // TODO: Implement image picker for binding.btnEditImage
        binding.btnEditImage.setOnClickListener(v -> {
            AnimUtils.bounce(v);
            Toast.makeText(getContext(), "Image upload feature coming soon!", Toast.LENGTH_SHORT).show();
        });

        binding.profileStatOrdersTile.setOnClickListener(v -> Nav.push(this, new OrdersFragment()));
        binding.profileStatWishlistTile.setOnClickListener(v -> selectTab(R.id.bottom_nav_wishlist));
        binding.profileStatBagTile.setOnClickListener(v -> selectTab(R.id.bottom_nav_cart));

        String version = "1.0";
        try {
            version = requireContext().getPackageManager().getPackageInfo(requireContext().getPackageName(), 0).versionName;
        } catch (Exception ignored) {
        }
        binding.profileVersion.setText(getString(R.string.lx_version_format, version));
    }

    private void setupMenu() {
        menu(binding.menuOrders, R.drawable.lx_ic_box, R.string.lx_my_orders, R.string.lx_menu_orders_sub,
                v -> Nav.push(this, new OrdersFragment()));
        menu(binding.menuWishlist, R.drawable.lx_ic_heart, R.string.lx_wishlist, R.string.lx_menu_wishlist_sub,
                v -> selectTab(R.id.bottom_nav_wishlist));
        menu(binding.menuEdit, R.drawable.lx_ic_edit, R.string.lx_edit_profile, R.string.lx_menu_edit_sub, v -> {
            boolean open = binding.profileEditForm.getVisibility() == View.VISIBLE;
            if (open) AnimUtils.collapse(binding.profileEditForm);
            else AnimUtils.expand(binding.profileEditForm);
            binding.menuEdit.menuChevron.animate().rotation(open ? 0 : 90).setDuration(220).start();
        });
        menu(binding.menuSettings, R.drawable.lx_ic_settings, R.string.lx_settings, R.string.lx_menu_settings_sub,
                v -> Nav.push(this, new SettingFragment()));
        menu(binding.menuHelp, R.drawable.lx_ic_help, R.string.lx_help, R.string.lx_menu_help_sub,
                v -> new MaterialAlertDialogBuilder(requireContext())
                        .setTitle(R.string.lx_help).setMessage(R.string.lx_help_body)
                        .setPositiveButton(R.string.lx_ok, null).show());
        menu(binding.menuSignOut, R.drawable.lx_ic_logout, R.string.lx_sign_out, 0, v ->
                new MaterialAlertDialogBuilder(requireContext())
                        .setTitle(R.string.lx_sign_out_title)
                        .setMessage(R.string.lx_sign_out_body)
                        .setNegativeButton(R.string.lx_cancel, null)
                        .setPositiveButton(R.string.lx_sign_out, (d, w) -> {
                            if (getActivity() instanceof MainActivity) ((MainActivity) getActivity()).signOut();
                        }).show());
        binding.menuSignOut.menuTitle.setTextColor(ContextCompat.getColor(requireContext(), R.color.lx_danger));
        binding.menuSignOut.menuIcon.setBackgroundResource(R.drawable.bg_lx_pill_danger);
        ImageViewCompat.setImageTintList(binding.menuSignOut.menuIcon,
                ContextCompat.getColorStateList(requireContext(), R.color.lx_danger));
        binding.menuSignOut.menuChevron.setVisibility(View.GONE);
    }

    private void menu(ViewMenuRowBinding row, int icon, int title, int sub, View.OnClickListener click) {
        row.menuIcon.setImageResource(icon);
        row.menuTitle.setText(title);
        if (sub != 0) {
            row.menuSub.setVisibility(View.VISIBLE);
            row.menuSub.setText(sub);
        }
        row.getRoot().setOnClickListener(click);
    }

    private void loadOrderCount(String uid) {
        firebaseFirestore.collection("orders").whereEqualTo("userId", uid).get()
                .addOnSuccessListener(qs -> {
                    if (binding != null) binding.profileStatOrders.setText(String.valueOf(qs.size()));
                });
    }

    private void observeUserData(String uid) {
        userListener = firebaseFirestore.collection("users").document(uid)
                .addSnapshotListener((snapshot, error) -> {
                    if (error != null) {
                        Log.e("ProfileFragment", "Error fetching user", error);
                        return;
                    }

                    if (snapshot != null && snapshot.exists()) {
                        currentUser = snapshot.toObject(User.class);
                        if (currentUser != null) {
                            displayUserData(currentUser);
                        }
                    }
                });
    }

    private void displayUserData(User user) {
        if (binding == null) return;
        binding.tvProfileName.setText(user.getName());
        binding.tvProfileEmail.setText(user.getEmail());
        if (!binding.etName.hasFocus()) binding.etName.setText(user.getName());
        binding.etEmail.setText(user.getEmail());

        if (getActivity() != null && !getActivity().isFinishing()) {
            Glide.with(this)
                    .load(user.getProfilePicUrl())
                    .placeholder(R.drawable.ic_default_avatar)
                    .error(R.drawable.ic_default_avatar)
                    .circleCrop()
                    .into(binding.profileImage);
        }
    }

    private void updateProfile() {
        String newName = String.valueOf(binding.etName.getText()).trim();

        if (newName.isEmpty()) {
            binding.layoutName.setError("Name is required");
            AnimUtils.shake(binding.layoutName);
            return;
        }
        binding.layoutName.setError(null);

        if (currentUser == null) return;

        binding.btnUpdateProfile.setEnabled(false);
        binding.btnUpdateProfile.setText("");
        binding.profileProgressBar.setVisibility(View.VISIBLE);

        firebaseFirestore.collection("users").document(currentUser.getUid())
                .update("name", newName)
                .addOnSuccessListener(aVoid -> {
                    if (binding == null) return;
                    binding.btnUpdateProfile.setEnabled(true);
                    binding.btnUpdateProfile.setText(R.string.lx_save_changes);
                    binding.profileProgressBar.setVisibility(View.GONE);
                    Toast.makeText(getContext(), R.string.lx_profile_updated, Toast.LENGTH_SHORT).show();
                    AnimUtils.collapse(binding.profileEditForm);
                    binding.menuEdit.menuChevron.animate().rotation(0).setDuration(220).start();
                })
                .addOnFailureListener(e -> {
                    if (binding == null) return;
                    binding.btnUpdateProfile.setEnabled(true);
                    binding.btnUpdateProfile.setText(R.string.lx_save_changes);
                    binding.profileProgressBar.setVisibility(View.GONE);
                    Toast.makeText(getContext(), "Update failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void selectTab(int id) {
        if (getActivity() instanceof MainActivity) ((MainActivity) getActivity()).selectTab(id);
    }

    @Override
    public void onResume() {
        super.onResume();
        ProductActions.chrome(this, true, true);
        if (binding != null) {
            binding.profileStatWishlist.setText(String.valueOf(WishlistStore.count(requireContext())));
            if (getActivity() instanceof MainActivity) {
                binding.profileStatBag.setText(String.valueOf(((MainActivity) getActivity()).getCartCount()));
            }
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (userListener != null) {
            userListener.remove();
        }
        binding = null;
    }
}
