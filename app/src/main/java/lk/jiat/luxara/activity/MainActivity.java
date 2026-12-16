package lk.jiat.luxara.activity;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.drawable.BitmapDrawable;
import android.os.Bundle;
import android.util.Log;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewGroupOverlay;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;

import com.bumptech.glide.Glide;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.badge.BadgeDrawable;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.navigation.NavigationBarView;
import com.google.android.material.navigation.NavigationView;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import lk.jiat.luxara.R;
import lk.jiat.luxara.databinding.ActivityMainBinding;
import lk.jiat.luxara.databinding.SideNavHeaderBinding;
import lk.jiat.luxara.fragment.CartFragment;
import lk.jiat.luxara.fragment.CategoryFragment;
import lk.jiat.luxara.fragment.HomeFragment;
import lk.jiat.luxara.fragment.OffersPromotionsFragment;
import lk.jiat.luxara.fragment.OrdersFragment;
import lk.jiat.luxara.fragment.ProfileFragment;
import lk.jiat.luxara.fragment.SearchFragment;
import lk.jiat.luxara.fragment.SettingFragment;
import lk.jiat.luxara.fragment.WishlistFragment;
import lk.jiat.luxara.model.User;
import lk.jiat.luxara.util.AnimUtils;
import lk.jiat.luxara.util.CartHelper;
import lk.jiat.luxara.util.Nav;
import lk.jiat.luxara.util.SystemInsets;

public class MainActivity extends AppCompatActivity implements NavigationView.OnNavigationItemSelectedListener, NavigationBarView.OnItemSelectedListener {

    private SideNavHeaderBinding sideNavHeaderBinding;
    private ActivityMainBinding binding;
    private DrawerLayout drawerLayout;
    private MaterialToolbar toolbar;
    private NavigationView navigationView;
    private BottomNavigationView bottomNavigationView;
    private boolean isNavigating = false;
    private boolean syncingSelection = false;
    private int currentTabId = R.id.bottom_nav_home;

    private FirebaseAuth firebaseAuth;
    private FirebaseFirestore firebaseFirestore;
    private FirebaseAuth.AuthStateListener authStateListener;
    private ListenerRegistration userSnapshotListener;
    private ListenerRegistration cartListener;
    private int cartCount = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);

        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        SharedPreferences sp = getSharedPreferences("luxara", MODE_PRIVATE);
        if (!sp.getBoolean("attrs_seeded", false)) {
            CartHelper.seedProductAttributes(() -> sp.edit().putBoolean("attrs_seeded", true).apply());
        }

        drawerLayout = binding.drawerLayout;
        toolbar = binding.toolbar;
        navigationView = binding.sideNavigationView;
        bottomNavigationView = binding.bottomNavigationView;

        // Edge-to-edge: the app bar sits under the status bar.
        SystemInsets.padTop(binding.appBar);

        // Initialize Header Binding
        View headerView = navigationView.getHeaderView(0);
        if (headerView == null) {
            headerView = navigationView.inflateHeaderView(R.layout.side_nav_header);
        }
        sideNavHeaderBinding = SideNavHeaderBinding.bind(headerView);

        toolbar.setNavigationOnClickListener(v -> drawerLayout.openDrawer(GravityCompat.START));
        binding.toolbarSearch.setOnClickListener(v -> {
            AnimUtils.bounce(v);
            openSearch();
        });
        binding.toolbarBag.setOnClickListener(v -> {
            AnimUtils.bounce(v);
            selectTab(R.id.bottom_nav_cart);
        });

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                FragmentManager fm = getSupportFragmentManager();
                if (drawerLayout.isDrawerOpen(GravityCompat.START)) {
                    drawerLayout.closeDrawer(GravityCompat.START);
                } else if (fm.getBackStackEntryCount() > 0) {
                    fm.popBackStack();
                } else if (!isRootScreen(fm.findFragmentById(R.id.fragment_container))) {
                    resetToTab(R.id.bottom_nav_home);
                } else if (currentTabId != R.id.bottom_nav_home) {
                    selectTab(R.id.bottom_nav_home);
                } else {
                    finish();
                }
            }
        });

        navigationView.setNavigationItemSelectedListener(this);
        bottomNavigationView.setOnItemSelectedListener(this);
        bottomNavigationView.setOnItemReselectedListener(item -> {
            // Re-tapping a tab returns to its root screen.
            FragmentManager fm = getSupportFragmentManager();
            if (fm.getBackStackEntryCount() > 0) {
                fm.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
            }
        });

        firebaseAuth = FirebaseAuth.getInstance();
        firebaseFirestore = FirebaseFirestore.getInstance();

        // Professional way to handle user state changes
        setupAuthStateListener();

        if (savedInstanceState == null) {
            loadFragment(new HomeFragment());
            updateCheckedItems(R.id.side_nav_home);
            updateCheckedItems(R.id.bottom_nav_home);
        }
    }

    private void setupAuthStateListener() {
        authStateListener = firebaseAuth -> {
            FirebaseUser user = firebaseAuth.getCurrentUser();
            if (user != null) {
                startObservingUser(user.getUid());
                startObservingCart(user.getUid());
                updateMenuVisibility(true);
            } else {
                stopObservingUser();
                stopObservingCart();
                setCartCount(0);
                resetHeaderToGuest();
                updateMenuVisibility(false);
            }
        };
    }

    private void startObservingUser(String uid) {
        stopObservingUser(); // Remove any existing listener

        userSnapshotListener = firebaseFirestore.collection("users").document(uid)
                .addSnapshotListener((snapshot, error) -> {
                    if (error != null) {
                        Log.e("Firestore", "Error: " + error.getMessage());
                        if (error.getMessage() != null && error.getMessage().contains("PERMISSION_DENIED")) {
                            Toast.makeText(this, "Fix Firestore Rules in Firebase Console!", Toast.LENGTH_LONG).show();
                        }
                        return;
                    }

                    if (snapshot != null && snapshot.exists()) {
                        User userModel = snapshot.toObject(User.class);
                        if (userModel != null) {
                            updateHeaderUI(userModel);
                        }
                    }
                });
    }

    private void stopObservingUser() {
        if (userSnapshotListener != null) {
            userSnapshotListener.remove();
            userSnapshotListener = null;
        }
    }

    // Live bag count for the toolbar + bottom navigation badge.
    private void startObservingCart(String uid) {
        stopObservingCart();
        cartListener = firebaseFirestore.collection("users").document(uid).collection("cart")
                .addSnapshotListener((snap, error) -> {
                    if (error != null || snap == null) return;
                    int count = 0;
                    for (DocumentSnapshot d : snap.getDocuments()) {
                        Long q = d.getLong("quantity");
                        count += q == null ? 1 : q.intValue();
                    }
                    setCartCount(count);
                });
    }

    private void stopObservingCart() {
        if (cartListener != null) {
            cartListener.remove();
            cartListener = null;
        }
    }

    private void setCartCount(int count) {
        boolean increased = count > cartCount;
        cartCount = count;
        BadgeDrawable badge = bottomNavigationView.getOrCreateBadge(R.id.bottom_nav_cart);
        badge.setBackgroundColor(ContextCompat.getColor(this, R.color.lx_gold));
        badge.setBadgeTextColor(ContextCompat.getColor(this, R.color.lx_white));
        if (count > 0) {
            badge.setNumber(count);
            badge.setVisible(true);
            binding.toolbarBagCount.setText(count > 99 ? "99+" : String.valueOf(count));
            binding.toolbarBagCount.setVisibility(View.VISIBLE);
            if (increased) AnimUtils.bounce(binding.toolbarBagCount);
        } else {
            badge.clearNumber();
            badge.setVisible(false);
            binding.toolbarBagCount.setVisibility(View.GONE);
        }
    }

    public int getCartCount() {
        return cartCount;
    }

    private void updateHeaderUI(User user) {
        if (sideNavHeaderBinding == null) return;

        sideNavHeaderBinding.headerUserName.setText(user.getName());
        sideNavHeaderBinding.headerUserEmail.setText(user.getEmail());
        sideNavHeaderBinding.tvMembershipBadge.setVisibility(View.VISIBLE);

        Glide.with(this)
                .load(user.getProfilePicUrl())
                .placeholder(R.drawable.ic_default_avatar)
                .error(R.drawable.ic_default_avatar)
                .circleCrop()
                .into(sideNavHeaderBinding.headerProfilePic);
    }

    private void resetHeaderToGuest() {
        if (sideNavHeaderBinding == null) return;
        sideNavHeaderBinding.headerUserName.setText("Guest User");
        sideNavHeaderBinding.headerUserEmail.setText("Sign in to your account");
        sideNavHeaderBinding.headerProfilePic.setImageResource(R.drawable.ic_default_avatar);
        sideNavHeaderBinding.tvMembershipBadge.setVisibility(View.GONE);
    }

    private void updateMenuVisibility(boolean isLoggedIn) {
        Menu menu = navigationView.getMenu();
        setMenuItemVisible(menu, R.id.side_nav_login, !isLoggedIn);
        setMenuItemVisible(menu, R.id.side_nav_logout, isLoggedIn);
        setMenuItemVisible(menu, R.id.side_nav_wishlist, true);
        setMenuItemVisible(menu, R.id.side_nav_cart, isLoggedIn);
        setMenuItemVisible(menu, R.id.side_nav_offers, true);
        setMenuItemVisible(menu, R.id.side_nav_orders, isLoggedIn);
    }

    private void setMenuItemVisible(Menu menu, int id, boolean visible) {
        MenuItem item = menu.findItem(id);
        if (item != null) item.setVisible(visible);
    }

    @Override
    protected void onStart() {
        super.onStart();
        firebaseAuth.addAuthStateListener(authStateListener);
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (authStateListener != null) {
            firebaseAuth.removeAuthStateListener(authStateListener);
        }
        stopObservingUser();
        stopObservingCart();
    }

    @Override
    public boolean onNavigationItemSelected(@NonNull MenuItem item) {
        if (syncingSelection) return true;
        if (isNavigating) return true;
        isNavigating = true;

        int itemId = item.getItemId();

        if (itemId == R.id.side_nav_home || itemId == R.id.bottom_nav_home) {
            showTab(R.id.bottom_nav_home, new HomeFragment());
        } else if (itemId == R.id.bottom_nav_profile) {
            if (firebaseAuth.getCurrentUser() == null) {
                startActivity(new Intent(this, SignInActivity.class));
                overridePendingTransition(R.anim.lx_rise_enter, R.anim.lx_hold);
                isNavigating = false;
                return false;
            } else {
                showTab(R.id.bottom_nav_profile, new ProfileFragment());
            }
        } else if (itemId == R.id.side_nav_logout) {
            confirmSignOut();
        } else if (itemId == R.id.side_nav_login) {
            startActivity(new Intent(this, SignInActivity.class));
            overridePendingTransition(R.anim.lx_rise_enter, R.anim.lx_hold);
        } else if (itemId == R.id.side_nav_cart || itemId == R.id.bottom_nav_cart) {
            showTab(R.id.bottom_nav_cart, new CartFragment());
        } else if (itemId == R.id.side_nav_wishlist || itemId == R.id.bottom_nav_wishlist) {
            showTab(R.id.bottom_nav_wishlist, new WishlistFragment());
        } else if (itemId == R.id.side_nav_categories || itemId == R.id.bottom_nav_categories) {
            showTab(R.id.bottom_nav_categories, new CategoryFragment());
        } else if (itemId == R.id.side_nav_offers) {
            pushFromDrawer(new OffersPromotionsFragment());
        } else if (itemId == R.id.side_nav_orders) {
            pushFromDrawer(new OrdersFragment());
        } else if (itemId == R.id.side_nav_settings) {
            pushFromDrawer(new SettingFragment());
        } else if (itemId == R.id.side_nav_help) {
            showHelp();
        }

        drawerLayout.closeDrawer(GravityCompat.START);
        isNavigating = false;
        return true;
    }

    private void showTab(int tabId, Fragment fragment) {
        currentTabId = tabId;
        updateCheckedItems(tabId);
        int sideId = sideIdFor(tabId);
        if (sideId != 0) updateCheckedItems(sideId);
        FragmentManager fm = getSupportFragmentManager();
        if (fm.getBackStackEntryCount() > 0) {
            fm.popBackStackImmediate(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
        }
        loadFragment(fragment);
    }

    private int sideIdFor(int tabId) {
        if (tabId == R.id.bottom_nav_home) return R.id.side_nav_home;
        if (tabId == R.id.bottom_nav_categories) return R.id.side_nav_categories;
        if (tabId == R.id.bottom_nav_wishlist) return R.id.side_nav_wishlist;
        if (tabId == R.id.bottom_nav_cart) return R.id.side_nav_cart;
        return 0;
    }

    private void pushFromDrawer(Fragment fragment) {
        drawerLayout.closeDrawer(GravityCompat.START);
        drawerLayout.postDelayed(() -> Nav.push(getSupportFragmentManager(), fragment), 220);
    }

    // Programmatic tab switch (e.g. "View bag" from a snackbar).
    public void selectTab(int bottomId) {
        if (bottomId == R.id.bottom_nav_profile && firebaseAuth.getCurrentUser() == null) {
            startActivity(new Intent(this, SignInActivity.class));
            return;
        }
        if (bottomNavigationView.getSelectedItemId() == bottomId
                && getSupportFragmentManager().getBackStackEntryCount() == 0) {
            return;
        }
        if (bottomNavigationView.getSelectedItemId() == bottomId) {
            getSupportFragmentManager().popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
            return;
        }
        bottomNavigationView.setSelectedItemId(bottomId);
    }

    private boolean isRootScreen(Fragment f) {
        return f == null || f instanceof HomeFragment || f instanceof CategoryFragment
                || f instanceof WishlistFragment || f instanceof CartFragment || f instanceof ProfileFragment;
    }

    /** Always shows the root of a tab, even if it is already selected (e.g. after checkout). */
    public void resetToTab(int bottomId) {
        Fragment f;
        if (bottomId == R.id.bottom_nav_categories) f = new CategoryFragment();
        else if (bottomId == R.id.bottom_nav_wishlist) f = new WishlistFragment();
        else if (bottomId == R.id.bottom_nav_cart) f = new CartFragment();
        else if (bottomId == R.id.bottom_nav_profile && firebaseAuth.getCurrentUser() != null) f = new ProfileFragment();
        else {
            bottomId = R.id.bottom_nav_home;
            f = new HomeFragment();
        }
        showTab(bottomId, f);
    }

    public void openSearch() {
        Nav.push(getSupportFragmentManager(), new SearchFragment());
    }

    private void confirmSignOut() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.lx_sign_out_title)
                .setMessage(R.string.lx_sign_out_body)
                .setNegativeButton(R.string.lx_cancel, null)
                .setPositiveButton(R.string.lx_sign_out, (d, w) -> signOut())
                .show();
    }

    public void signOut() {
        firebaseAuth.signOut();
        Snackbar.make(binding.mainContent, R.string.lx_signed_out, Snackbar.LENGTH_SHORT)
                .setAnchorView(bottomNavigationView.getVisibility() == View.VISIBLE ? bottomNavigationView : null)
                .show();
        showTab(R.id.bottom_nav_home, new HomeFragment());
    }

    private void showHelp() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.lx_help)
                .setMessage(R.string.lx_help_body)
                .setPositiveButton(R.string.lx_ok, null)
                .show();
    }

    private void updateCheckedItems(int id) {
        Menu navMenu = navigationView.getMenu();
        Menu bottomMenu = bottomNavigationView.getMenu();

        MenuItem navItem = navMenu.findItem(id);
        if (navItem != null) navItem.setChecked(true);

        MenuItem bottomItem = bottomMenu.findItem(id);
        if (bottomItem != null && !bottomItem.isChecked()) {
            syncingSelection = true;
            bottomItem.setChecked(true);
            syncingSelection = false;
        }
    }

    private void loadFragment(Fragment fragment) {
        getSupportFragmentManager().beginTransaction()
                .setReorderingAllowed(true)
                .setCustomAnimations(R.anim.lx_tab_enter, R.anim.lx_tab_exit)
                .replace(R.id.fragment_container, fragment)
                .commit();
    }

    /**
     * Screens declare which chrome they need. Root tabs show the toolbar and bottom navigation;
     * pushed screens (details, checkout, tracking...) go full-bleed with their own header.
     */
    public void setChrome(boolean showToolbar, boolean showBottomNav) {
        binding.appBar.setVisibility(showToolbar ? View.VISIBLE : View.GONE);
        drawerLayout.setDrawerLockMode(showToolbar ? DrawerLayout.LOCK_MODE_UNLOCKED : DrawerLayout.LOCK_MODE_LOCKED_CLOSED);
        if (showBottomNav) {
            if (bottomNavigationView.getVisibility() != View.VISIBLE) {
                bottomNavigationView.setVisibility(View.VISIBLE);
                bottomNavigationView.setTranslationY(bottomNavigationView.getHeight());
                bottomNavigationView.animate().translationY(0).setDuration(280)
                        .setInterpolator(AnimUtils.EASE).start();
            }
        } else {
            bottomNavigationView.animate().cancel();
            bottomNavigationView.setTranslationY(0);
            bottomNavigationView.setVisibility(View.GONE);
        }
    }

    public View getSnackbarAnchor() {
        return bottomNavigationView.getVisibility() == View.VISIBLE ? bottomNavigationView : null;
    }

    public View getCoordinatorView() {
        return binding.mainContent;
    }

    // "Added to bag" confirmation with a shortcut to the bag.
    public void showAddedToBag(String title) {
        Snackbar sb = Snackbar.make(binding.mainContent,
                getString(R.string.lx_added_named, title == null ? "" : title), Snackbar.LENGTH_LONG);
        sb.setAction(R.string.lx_view_bag, v -> selectTab(R.id.bottom_nav_cart));
        View anchor = getSnackbarAnchor();
        if (anchor != null) sb.setAnchorView(anchor);
        sb.show();
    }

    /** Flies a snapshot of the product image into the bag icon. */
    public void flyToBag(@Nullable View source) {
        View target = bottomNavigationView.getVisibility() == View.VISIBLE
                ? bottomNavigationView.findViewById(R.id.bottom_nav_cart)
                : (binding.appBar.getVisibility() == View.VISIBLE ? binding.toolbarBag : null);
        if (source == null || target == null || source.getWidth() == 0 || source.getHeight() == 0) return;

        ViewGroup root = (ViewGroup) getWindow().getDecorView();
        Bitmap bmp;
        try {
            bmp = Bitmap.createBitmap(source.getWidth(), source.getHeight(), Bitmap.Config.ARGB_8888);
            source.draw(new Canvas(bmp));
        } catch (Throwable t) {
            return;
        }
        BitmapDrawable d = new BitmapDrawable(getResources(), bmp);

        int[] s = new int[2];
        int[] t = new int[2];
        int[] r = new int[2];
        source.getLocationInWindow(s);
        target.getLocationInWindow(t);
        root.getLocationInWindow(r);

        Rect start = new Rect(s[0] - r[0], s[1] - r[1], s[0] - r[0] + source.getWidth(), s[1] - r[1] + source.getHeight());
        int size = (int) (28 * getResources().getDisplayMetrics().density);
        int cx = t[0] - r[0] + target.getWidth() / 2;
        int cy = t[1] - r[1] + target.getHeight() / 2;
        Rect end = new Rect(cx - size / 2, cy - size / 2, cx + size / 2, cy + size / 2);

        ViewGroupOverlay overlay = root.getOverlay();
        d.setBounds(start);
        overlay.add(d);

        ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(650);
        a.setInterpolator(AnimUtils.EASE);
        a.addUpdateListener(an -> {
            float f = (float) an.getAnimatedValue();
            // Curved path: x eases linearly, y follows a slight arc.
            float arc = (float) Math.sin(f * Math.PI) * -start.height() * 0.25f;
            int l = (int) (start.left + (end.left - start.left) * f);
            int tp = (int) (start.top + (end.top - start.top) * f + arc);
            int w = (int) (start.width() + (end.width() - start.width()) * f);
            int h = (int) (start.height() + (end.height() - start.height()) * f);
            d.setBounds(l, tp, l + w, tp + h);
            d.setAlpha((int) (255 * (1f - 0.6f * f)));
        });
        a.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                overlay.remove(d);
                AnimUtils.bounce(target);
            }
        });
        a.start();
    }
}
