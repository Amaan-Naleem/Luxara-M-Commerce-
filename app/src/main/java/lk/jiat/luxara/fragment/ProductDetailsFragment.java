package lk.jiat.luxara.fragment;

import android.content.Intent;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.viewpager2.widget.ViewPager2;

import com.google.android.material.chip.ChipGroup;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import lk.jiat.luxara.R;
import lk.jiat.luxara.activity.MainActivity;
import lk.jiat.luxara.activity.SignInActivity;
import lk.jiat.luxara.adapter.ProductAdapter;
import lk.jiat.luxara.adapter.ProductSliderAdapter;
import lk.jiat.luxara.databinding.FragmentProductDetailsBinding;
import lk.jiat.luxara.databinding.ViewServiceRowBinding;
import lk.jiat.luxara.model.CartItem;
import lk.jiat.luxara.model.Product;
import lk.jiat.luxara.util.AnimUtils;
import lk.jiat.luxara.util.CartHelper;
import lk.jiat.luxara.util.Format;
import lk.jiat.luxara.util.Nav;
import lk.jiat.luxara.util.ProductActions;
import lk.jiat.luxara.util.ProductRepository;
import lk.jiat.luxara.util.QtyStepper;
import lk.jiat.luxara.util.SystemInsets;
import lk.jiat.luxara.util.WishlistStore;

public class ProductDetailsFragment extends Fragment {
    private FragmentProductDetailsBinding binding;
    private String productId;
    private Product product;

    private final int maxQuantity = 10;
    private QtyStepper stepper;
    private Map<String, ChipGroup> attributeGroups = new HashMap<>();
    private ProductAdapter relatedAdapter;
    private boolean descriptionExpanded = false;
    private final ColorDrawable topbarBg = new ColorDrawable();

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            productId = getArguments().getString("productId");
        }
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {

        binding = FragmentProductDetailsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        SystemInsets.padTop(binding.detailsTopbar);
        SystemInsets.padBottom(binding.detailsBottomBar);

        topbarBg.setColor(ContextCompat.getColor(requireContext(), R.color.lx_bg));
        topbarBg.setAlpha(0);
        binding.detailsTopbar.setBackground(topbarBg);

        binding.detailsBack.setOnClickListener(v -> Nav.back(this));
        binding.detailsShare.setOnClickListener(v -> share());
        binding.detailsWish.setOnClickListener(v -> toggleWish());
        bindWish(WishlistStore.contains(requireContext(), productId));

        stepper = new QtyStepper(binding.detailsStepper.getRoot(), 1, 1, maxQuantity);
        stepper.setOnChange(q -> updateCta());

        bindServices();
        setupScrollEffects();

        // Hide content until data arrives, then reveal.
        binding.detailsMain.setAlpha(0f);
        binding.detailsBottomBar.setTranslationY(400f);

        //load product details
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        db.collection("products")
                .whereEqualTo("productId", productId)
                .get()
                .addOnSuccessListener(qds -> {
                    if (binding == null) return;
                    if (!qds.isEmpty()) {
                        Product p = qds.getDocuments().get(0).toObject(Product.class);
                        if (p != null) bindProduct(p);
                    }
                })
                .addOnFailureListener(e -> {
                    if (getContext() != null) Toast.makeText(getContext(), "Failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });

        binding.productDetailsBtnAddCart.setOnClickListener(v -> {
            AnimUtils.bounce(v);
            addToCart(false);
        });
        binding.detailsBuyNow.setOnClickListener(v -> addToCart(true));

        loadTopSellproduct();
    }

    private void bindProduct(Product p) {
        product = p;
        List<String> images = p.getImages() == null ? new ArrayList<>() : p.getImages();
        if (images.isEmpty()) images.add(null);
        ProductSliderAdapter adapter = new ProductSliderAdapter(images);
        binding.productImageSlider.setAdapter(adapter);
        binding.dotsIndicator.attachTo(binding.productImageSlider);
        binding.dotsIndicator.setVisibility(images.size() > 1 ? View.VISIBLE : View.GONE);
        binding.detailsImageCount.setText(String.format(Locale.US, "1 / %d", images.size()));
        binding.productImageSlider.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                if (binding != null) binding.detailsImageCount.setText(
                        String.format(Locale.US, "%d / %d", position + 1, images.size()));
            }
        });

        binding.productDetailsRating.setText(Format.rating(p.getRating()));
        binding.detailsRatingPill.setVisibility(p.getRating() > 0 ? View.VISIBLE : View.GONE);

        binding.productDetailsTitle.setText(p.getTitle());
        binding.detailsTopbarTitle.setText(p.getTitle());
        binding.productDetailsPrice.setText(Format.lkr(p.getPrice()));

        int stock = p.getStockCount();
        if (stock > 5) {
            binding.detailsStock.setVisibility(View.VISIBLE);
            binding.detailsStock.setText(R.string.lx_in_stock);
            binding.detailsStock.setBackgroundResource(R.drawable.bg_lx_pill_success);
            binding.detailsStock.setTextColor(ContextCompat.getColor(requireContext(), R.color.lx_success));
        } else if (stock > 0) {
            binding.detailsStock.setVisibility(View.VISIBLE);
            binding.detailsStock.setText(getString(R.string.lx_only_left, stock));
            binding.detailsStock.setBackgroundResource(R.drawable.bg_lx_pill_warning);
            binding.detailsStock.setTextColor(ContextCompat.getColor(requireContext(), R.color.lx_warning));
        }

        String desc = p.getDescription();
        binding.detailsDescription.setText(desc == null || desc.trim().isEmpty()
                ? getString(R.string.lx_default_description) : desc);
        binding.detailsDescription.post(() -> {
            if (binding == null) return;
            if (binding.detailsDescription.getLineCount() > 4) {
                binding.detailsReadMore.setVisibility(View.VISIBLE);
            }
        });
        binding.detailsReadMore.setOnClickListener(v -> {
            descriptionExpanded = !descriptionExpanded;
            binding.detailsDescription.setMaxLines(descriptionExpanded ? Integer.MAX_VALUE : 4);
            binding.detailsReadMore.setText(descriptionExpanded ? R.string.lx_read_less : R.string.lx_read_more);
        });

        attributeGroups = CartHelper.renderSelectors(requireContext(), binding.productDetailsAttributeContainer, p, null);
        updateCta();

        binding.detailsMain.animate().alpha(1f).setDuration(350).start();
        AnimUtils.revealChildren(binding.detailsMain, 60, 45);
        binding.detailsBottomBar.animate().translationY(0).setStartDelay(150).setDuration(450)
                .setInterpolator(AnimUtils.EASE).start();
    }

    private void bindServices() {
        bindService(binding.detailsServiceDelivery, R.drawable.lx_ic_truck, getString(R.string.lx_service_delivery),
                getString(R.string.lx_service_delivery_sub, Format.deliveryWindow(null, 3, 6)));
        bindService(binding.detailsServiceSecure, R.drawable.lx_ic_shield, getString(R.string.lx_service_secure),
                getString(R.string.lx_service_secure_sub));
        bindService(binding.detailsServiceTracking, R.drawable.lx_ic_box, getString(R.string.lx_service_tracking),
                getString(R.string.lx_service_tracking_sub));
    }

    private void bindService(ViewServiceRowBinding b, int icon, String title, String body) {
        b.serviceIcon.setImageResource(icon);
        b.serviceTitle.setText(title);
        b.serviceBody.setText(body);
    }

    // Parallax gallery + top bar that turns solid as you scroll.
    private void setupScrollEffects() {
        binding.detailsScroll.setOnScrollChangeListener((androidx.core.widget.NestedScrollView.OnScrollChangeListener)
                (v, scrollX, scrollY, oldX, oldY) -> {
                    if (binding == null) return;
                    binding.detailsGallery.setTranslationY(scrollY * 0.45f);
                    int fadeEnd = Math.max(1, binding.detailsGallery.getHeight() - binding.detailsTopbar.getHeight() - 40);
                    float f = Math.min(1f, Math.max(0f, (scrollY - fadeEnd * 0.6f) / (fadeEnd * 0.4f)));
                    topbarBg.setAlpha((int) (255 * f));
                    binding.detailsTopbarTitle.setAlpha(f);
                    float circle = 1f - f;
                    binding.detailsBack.getBackground().setAlpha((int) (255 * circle));
                    binding.detailsShare.getBackground().setAlpha((int) (255 * circle));
                    binding.detailsWish.getBackground().setAlpha((int) (255 * circle));
                    binding.detailsTopbar.setElevation(f > 0.98f ? 2f * getResources().getDisplayMetrics().density : 0f);
                });
        // Each glass circle needs its own drawable state so alpha changes don't leak.
        binding.detailsBack.getBackground().mutate();
        binding.detailsShare.getBackground().mutate();
        binding.detailsWish.getBackground().mutate();
    }

    private void updateCta() {
        if (binding == null || product == null) return;
        int q = stepper.get();
        binding.productDetailsBtnAddCart.setText(q > 1
                ? getString(R.string.lx_add_to_bag_total, Format.lkr(product.getPrice() * q))
                : getString(R.string.lx_add_to_bag));
    }

    private void addToCart(boolean thenCheckout) {
        FirebaseAuth firebaseAuth = FirebaseAuth.getInstance();
        if (firebaseAuth.getCurrentUser() == null) {
            Intent intent = new Intent(getActivity(), SignInActivity.class);
            startActivity(intent);
            return;
        }
        if (product == null) return;
        List<CartItem.Attribute> attributes = getFinalSelection();
        CartItem cartItem = new CartItem(productId, stepper.get(), attributes);
        String uid = firebaseAuth.getCurrentUser().getUid();
        setBusy(true);
        FirebaseFirestore.getInstance().collection("users").document(uid).collection("cart")
                .document(productId)
                .set(cartItem)
                .addOnSuccessListener(unused -> {
                    if (binding == null) return;
                    setBusy(false);
                    if (thenCheckout) {
                        Nav.push(this, new CheckoutFragment());
                    } else {
                        Snackbar sb = Snackbar.make(binding.getRoot(), R.string.lx_added_to_bag, Snackbar.LENGTH_LONG)
                                .setAnchorView(binding.detailsBottomBar)
                                .setAction(R.string.lx_view_bag, v -> {
                                    if (getActivity() instanceof MainActivity) {
                                        ((MainActivity) getActivity()).selectTab(R.id.bottom_nav_cart);
                                    }
                                });
                        sb.show();
                    }
                })
                .addOnFailureListener(e -> {
                    if (binding == null) return;
                    setBusy(false);
                    Toast.makeText(getContext(), "Failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
    }

    private void setBusy(boolean busy) {
        binding.productDetailsBtnAddCart.setEnabled(!busy);
        binding.detailsBuyNow.setEnabled(!busy);
        if (busy) binding.productDetailsBtnAddCart.setText(R.string.lx_adding);
        else updateCta();
    }

    private void toggleWish() {
        boolean saved = WishlistStore.toggle(requireContext(), productId);
        bindWish(saved);
        AnimUtils.heartPop(binding.detailsWish);
        Snackbar.make(binding.getRoot(), saved ? R.string.lx_saved_wishlist : R.string.lx_removed_wishlist,
                Snackbar.LENGTH_SHORT).setAnchorView(binding.detailsBottomBar).show();
    }

    private void bindWish(boolean saved) {
        binding.detailsWish.setImageResource(saved ? R.drawable.lx_ic_heart_filled : R.drawable.lx_ic_heart);
        ImageViewCompat.setImageTintList(binding.detailsWish,
                ContextCompat.getColorStateList(requireContext(), saved ? R.color.lx_danger : R.color.lx_ink));
    }

    private void share() {
        if (product == null) return;
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_TEXT, getString(R.string.lx_share_text, product.getTitle(), Format.lkr(product.getPrice())));
        startActivity(Intent.createChooser(send, getString(R.string.lx_cd_share)));
    }

    private void loadTopSellproduct() {
        int cardWidth = getResources().getDimensionPixelSize(R.dimen.lx_card_width);
        relatedAdapter = new ProductAdapter(null, cardWidth, ProductActions.forFragment(this));
        binding.productDetailsTopSellSection.itemSectionContainer.setLayoutManager(
                new LinearLayoutManager(getContext(), LinearLayoutManager.HORIZONTAL, false));
        binding.productDetailsTopSellSection.itemSectionContainer.setAdapter(relatedAdapter);
        binding.productDetailsTopSellSection.itemSectionTitle.setText(R.string.lx_you_may_like);
        AnimUtils.pulse(binding.productDetailsTopSellSection.itemSectionSkeleton.getRoot());

        ProductRepository.allProducts(false, new ProductRepository.Callback<List<Product>>() {
            @Override
            public void onResult(List<Product> products) {
                if (binding == null) return;
                AnimUtils.stopPulse(binding.productDetailsTopSellSection.itemSectionSkeleton.getRoot());
                binding.productDetailsTopSellSection.itemSectionSkeleton.getRoot().setVisibility(View.GONE);
                List<Product> related = new ArrayList<>();
                List<Product> others = new ArrayList<>();
                // Same category first, then best rated.
                String cat = product == null ? null : product.getCategoryId();
                for (Product p : ProductRepository.sortedByRating(products)) {
                    if (p.getProductId().equals(productId)) continue;
                    if (cat != null && cat.equals(p.getCategoryId())) related.add(p);
                    else others.add(p);
                }
                related.addAll(others);
                relatedAdapter.submit(related.subList(0, Math.min(10, related.size())));
            }
        });
    }

    private List<CartItem.Attribute> getFinalSelection() {
        return CartHelper.getSelected(attributeGroups);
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
