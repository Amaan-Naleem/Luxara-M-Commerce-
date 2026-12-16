package lk.jiat.luxara.fragment;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import lk.jiat.luxara.R;
import lk.jiat.luxara.activity.MainActivity;
import lk.jiat.luxara.databinding.FragmentOffersPromotionsBinding;
import lk.jiat.luxara.databinding.ItemCollectionBinding;
import lk.jiat.luxara.model.Category;
import lk.jiat.luxara.util.AnimUtils;
import lk.jiat.luxara.util.Nav;
import lk.jiat.luxara.util.ProductActions;
import lk.jiat.luxara.util.ProductRepository;
import lk.jiat.luxara.util.SystemInsets;

// "Collections": editorial edits that deep-link into matching categories.
public class OffersPromotionsFragment extends Fragment {

    private FragmentOffersPromotionsBinding binding;
    private List<Category> categories = new ArrayList<>();

    public OffersPromotionsFragment() {
        // Required empty public constructor
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        binding = FragmentOffersPromotionsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        SystemInsets.padTop(binding.offersRoot);
        SystemInsets.padBottom(binding.offersList);
        binding.offersHeader.headerTitle.setText(R.string.lx_collections);
        binding.offersHeader.headerSubtitle.setVisibility(View.VISIBLE);
        binding.offersHeader.headerSubtitle.setText(R.string.lx_collections_sub);
        binding.offersHeader.headerBack.setOnClickListener(v -> Nav.back(this));

        add(R.drawable.cover_winter_edit, R.string.lx_hero1_over, R.string.lx_hero1_title, R.string.lx_hero1_sub, "women");
        add(R.drawable.cover_new_arrivals, R.string.lx_hero2_over, R.string.lx_hero2_title, R.string.lx_hero2_sub, "new");
        add(R.drawable.cover_accessories, R.string.lx_hero3_over, R.string.lx_hero3_title, R.string.lx_hero3_sub, "accessor");
        add(R.drawable.cover_promo, R.string.lx_promo_overline, R.string.lx_collection_all, R.string.lx_collection_all_body, null);

        AnimUtils.revealChildren(binding.offersList, 60, 90);
        ProductRepository.categories(new ProductRepository.Callback<List<Category>>() {
            @Override
            public void onResult(List<Category> data) {
                categories = data;
            }
        });
    }

    private void add(int image, int overline, int title, int body, String keyword) {
        ItemCollectionBinding b = ItemCollectionBinding.inflate(getLayoutInflater(), binding.offersList, false);
        b.collectionImage.setImageResource(image);
        b.collectionOverline.setText(overline);
        b.collectionTitle.setText(getString(title).replace("\n", " "));
        b.collectionBody.setText(body);
        AnimUtils.pressEffect(b.getRoot());
        b.getRoot().setOnClickListener(v -> open(keyword));
        binding.offersList.addView(b.getRoot());
    }

    private void open(String keyword) {
        if (keyword != null) {
            for (Category c : categories) {
                if (c.getName() != null && c.getName().toLowerCase(Locale.US).contains(keyword)) {
                    Nav.openCategory(this, c.getCategoryId(), c.getName());
                    return;
                }
            }
        }
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).resetToTab(R.id.bottom_nav_categories);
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
