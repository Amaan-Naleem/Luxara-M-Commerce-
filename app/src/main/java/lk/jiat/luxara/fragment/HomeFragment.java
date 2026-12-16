package lk.jiat.luxara.fragment;

import android.animation.ValueAnimator;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager2.widget.ViewPager2;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import lk.jiat.luxara.R;
import lk.jiat.luxara.activity.MainActivity;
import lk.jiat.luxara.adapter.CategoryAdapter;
import lk.jiat.luxara.adapter.HeroAdapter;
import lk.jiat.luxara.adapter.ProductAdapter;
import lk.jiat.luxara.databinding.FragmentHomeBinding;
import lk.jiat.luxara.databinding.ViewPromiseBinding;
import lk.jiat.luxara.model.Category;
import lk.jiat.luxara.model.Product;
import lk.jiat.luxara.util.AnimUtils;
import lk.jiat.luxara.util.Format;
import lk.jiat.luxara.util.Nav;
import lk.jiat.luxara.util.ProductActions;
import lk.jiat.luxara.util.ProductRepository;


public class HomeFragment extends Fragment {

    private static final long HERO_INTERVAL = 5000;

    private FragmentHomeBinding binding;
    private final Handler heroHandler = new Handler(Looper.getMainLooper());
    private final List<View> dots = new ArrayList<>();
    private List<Category> categories = new ArrayList<>();
    private ProductAdapter trendingAdapter, gridAdapter;
    // Category keyword each hero slide links to (falls back to the Shop tab).
    private final List<String> slideTargets = Arrays.asList("women", "new", "accessor");

    private final Runnable heroTick = new Runnable() {
        @Override
        public void run() {
            if (binding == null) return;
            int count = binding.homeHeroPager.getAdapter() == null ? 0 : binding.homeHeroPager.getAdapter().getItemCount();
            if (count > 1) {
                binding.homeHeroPager.setCurrentItem((binding.homeHeroPager.getCurrentItem() + 1) % count, true);
            }
            heroHandler.postDelayed(this, HERO_INTERVAL);
        }
    };

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        binding = FragmentHomeBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        bindGreeting();
        setupHero();
        setupPromises();
        setupSections();

        binding.homeSearch.setOnClickListener(v -> openSearch());
        binding.homeCategoriesAll.setOnClickListener(v -> selectTab(R.id.bottom_nav_categories));
        AnimUtils.pressEffect(binding.homePromo);
        binding.homePromo.setOnClickListener(v -> Nav.push(this, new OffersPromotionsFragment()));

        AnimUtils.reveal(binding.homeIntro, 40);
        AnimUtils.reveal(binding.homeHeroPager, 140);

        loadCategories();
        loadTopSellproduct();
    }

    private void bindGreeting() {
        binding.homeGreeting.setText(Format.greeting());
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return;
        FirebaseFirestore.getInstance().collection("users").document(user.getUid()).get()
                .addOnSuccessListener(doc -> {
                    if (binding == null) return;
                    String name = doc.getString("name");
                    if (name != null && !name.trim().isEmpty()) {
                        binding.homeGreeting.setText(Format.greeting() + ", " + name.trim().split(" ")[0]);
                    }
                });
    }

    // ── Hero carousel ───────────────────────────────────────────────
    private void setupHero() {
        List<HeroAdapter.Slide> slides = Arrays.asList(
                new HeroAdapter.Slide(R.drawable.cover_winter_edit, getString(R.string.lx_hero1_over),
                        getString(R.string.lx_hero1_title), getString(R.string.lx_hero1_sub), getString(R.string.lx_shop_now), false),
                new HeroAdapter.Slide(R.drawable.cover_new_arrivals, getString(R.string.lx_hero2_over),
                        getString(R.string.lx_hero2_title), getString(R.string.lx_hero2_sub), getString(R.string.lx_discover), true),
                new HeroAdapter.Slide(R.drawable.cover_accessories, getString(R.string.lx_hero3_over),
                        getString(R.string.lx_hero3_title), getString(R.string.lx_hero3_sub), getString(R.string.lx_shop_now), false)
        );
        ViewPager2 pager = binding.homeHeroPager;
        pager.setAdapter(new HeroAdapter(slides, this::onHeroClick));
        pager.setOffscreenPageLimit(1);
        View inner = pager.getChildAt(0);
        if (inner instanceof RecyclerView) inner.setOverScrollMode(View.OVER_SCROLL_NEVER);

        // Depth + parallax transformer.
        pager.setPageTransformer((page, position) -> {
            float abs = Math.abs(position);
            page.setScaleY(1f - 0.06f * Math.min(1f, abs));
            View img = page.findViewById(R.id.hero_image);
            View content = page.findViewById(R.id.hero_content);
            if (img != null) img.setTranslationX(-position * page.getWidth() * 0.25f);
            if (content != null) {
                content.setAlpha(1f - Math.min(1f, abs * 1.4f));
                content.setTranslationX(position * page.getWidth() * 0.15f);
            }
        });

        buildDots(slides.size());
        pager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                selectDot(position);
            }

            @Override
            public void onPageScrollStateChanged(int state) {
                if (state == ViewPager2.SCROLL_STATE_DRAGGING) {
                    heroHandler.removeCallbacks(heroTick);
                } else if (state == ViewPager2.SCROLL_STATE_IDLE) {
                    heroHandler.removeCallbacks(heroTick);
                    heroHandler.postDelayed(heroTick, HERO_INTERVAL);
                }
            }
        });
    }

    private void onHeroClick(int position) {
        String key = position < slideTargets.size() ? slideTargets.get(position) : "";
        for (Category c : categories) {
            if (c.getName() != null && c.getName().toLowerCase(Locale.US).contains(key)) {
                Nav.openCategory(this, c.getCategoryId(), c.getName());
                return;
            }
        }
        selectTab(R.id.bottom_nav_categories);
    }

    private void buildDots(int count) {
        binding.homeHeroIndicator.removeAllViews();
        dots.clear();
        float d = getResources().getDisplayMetrics().density;
        for (int i = 0; i < count; i++) {
            View dot = new View(requireContext());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams((int) (6 * d), (int) (6 * d));
            lp.setMarginStart((int) (3 * d));
            lp.setMarginEnd((int) (3 * d));
            dot.setLayoutParams(lp);
            dot.setBackgroundResource(R.drawable.bg_lx_dot);
            binding.homeHeroIndicator.addView(dot);
            dots.add(dot);
        }
        selectDot(0);
    }

    private void selectDot(int index) {
        float d = getResources().getDisplayMetrics().density;
        for (int i = 0; i < dots.size(); i++) {
            View dot = dots.get(i);
            boolean active = i == index;
            dot.setBackgroundResource(active ? R.drawable.bg_lx_dot_active : R.drawable.bg_lx_dot);
            int from = dot.getLayoutParams().width;
            int to = (int) ((active ? 22 : 6) * d);
            if (from == to) continue;
            ValueAnimator a = ValueAnimator.ofInt(from, to);
            a.setDuration(300);
            a.setInterpolator(AnimUtils.EASE);
            a.addUpdateListener(an -> {
                dot.getLayoutParams().width = (int) an.getAnimatedValue();
                dot.requestLayout();
            });
            a.start();
        }
    }

    // ── Promises ────────────────────────────────────────────────────
    private void setupPromises() {
        bindPromise(binding.homePromiseDelivery, R.drawable.lx_ic_truck, R.string.lx_promise_delivery, R.string.lx_promise_delivery_sub);
        bindPromise(binding.homePromiseSecure, R.drawable.lx_ic_shield, R.string.lx_promise_secure, R.string.lx_promise_secure_sub);
        bindPromise(binding.homePromiseTracking, R.drawable.lx_ic_box, R.string.lx_promise_tracking, R.string.lx_promise_tracking_sub);
    }

    private void bindPromise(ViewPromiseBinding b, int icon, int title, int body) {
        b.promiseIcon.setImageResource(icon);
        b.promiseTitle.setText(title);
        b.promiseBody.setText(body);
    }

    // ── Sections ────────────────────────────────────────────────────
    private void setupSections() {
        int cardWidth = getResources().getDimensionPixelSize(R.dimen.lx_card_width);
        trendingAdapter = new ProductAdapter(null, cardWidth, ProductActions.forFragment(this));
        binding.homeTopSellSection.itemSectionContainer.setLayoutManager(
                new LinearLayoutManager(getContext(), LinearLayoutManager.HORIZONTAL, false));
        binding.homeTopSellSection.itemSectionContainer.setAdapter(trendingAdapter);
        binding.homeTopSellSection.itemSectionOverline.setVisibility(View.VISIBLE);
        binding.homeTopSellSection.itemSectionOverline.setText(R.string.lx_most_loved);
        binding.homeTopSellSection.itemSectionAction.setVisibility(View.VISIBLE);
        binding.homeTopSellSection.itemSectionAction.setOnClickListener(v -> selectTab(R.id.bottom_nav_categories));
        AnimUtils.pulse(binding.homeTopSellSection.itemSectionSkeleton.getRoot());

        gridAdapter = new ProductAdapter(null, 0, ProductActions.forFragment(this));
        binding.homeGrid.setLayoutManager(new GridLayoutManager(getContext(), 2));
        binding.homeGrid.setAdapter(gridAdapter);
        AnimUtils.pulse(binding.homeGridSkeleton.getRoot());

        binding.homeCategoriesRecycler.setLayoutManager(
                new LinearLayoutManager(getContext(), LinearLayoutManager.HORIZONTAL, false));
    }

    private void loadCategories() {
        ProductRepository.categories(new ProductRepository.Callback<List<Category>>() {
            @Override
            public void onResult(List<Category> data) {
                if (binding == null) return;
                categories = data;
                binding.homeCategoriesRecycler.setAdapter(new CategoryAdapter(data, CategoryAdapter.STYLE_CHIP,
                        c -> Nav.openCategory(HomeFragment.this, c.getCategoryId(), c.getName())));
            }
        });
    }

    private void loadTopSellproduct() {
        binding.homeError.getRoot().setVisibility(View.GONE);
        ProductRepository.allProducts(false, new ProductRepository.Callback<List<Product>>() {
            @Override
            public void onResult(List<Product> products) {
                if (binding == null) return;
                hideSkeletons();
                binding.homeTopSellSection.itemSectionTitle.setText(R.string.lx_trending_now);
                List<Product> trending = ProductRepository.sortedByRating(products);
                trendingAdapter.submit(trending.subList(0, Math.min(10, trending.size())));
                gridAdapter.submit(products);
            }

            @Override
            public void onError(Exception e) {
                if (binding == null) return;
                hideSkeletons();
                binding.homeError.getRoot().setVisibility(View.VISIBLE);
                binding.homeError.emptyIcon.setImageResource(R.drawable.lx_ic_returns);
                binding.homeError.emptyTitle.setText(R.string.lx_load_error_title);
                binding.homeError.emptyBody.setText(R.string.lx_load_error);
                binding.homeError.emptyAction.setVisibility(View.VISIBLE);
                binding.homeError.emptyAction.setText(R.string.lx_retry);
                binding.homeError.emptyAction.setOnClickListener(v -> loadTopSellproduct());
            }
        });
    }

    private void hideSkeletons() {
        AnimUtils.stopPulse(binding.homeTopSellSection.itemSectionSkeleton.getRoot());
        AnimUtils.stopPulse(binding.homeGridSkeleton.getRoot());
        binding.homeTopSellSection.itemSectionSkeleton.getRoot().setVisibility(View.GONE);
        binding.homeGridSkeleton.getRoot().setVisibility(View.GONE);
    }

    private void selectTab(int id) {
        if (getActivity() instanceof MainActivity) ((MainActivity) getActivity()).selectTab(id);
    }

    private void openSearch() {
        if (getActivity() instanceof MainActivity) ((MainActivity) getActivity()).openSearch();
    }

    @Override
    public void onResume() {
        super.onResume();
        ProductActions.chrome(this, true, true);
        heroHandler.removeCallbacks(heroTick);
        heroHandler.postDelayed(heroTick, HERO_INTERVAL);
        // Refresh hearts after returning from details / wishlist.
        if (trendingAdapter != null) trendingAdapter.notifyDataSetChanged();
        if (gridAdapter != null) gridAdapter.notifyDataSetChanged();
    }

    @Override
    public void onPause() {
        super.onPause();
        heroHandler.removeCallbacks(heroTick);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        heroHandler.removeCallbacks(heroTick);
        binding = null;
    }
}
