package lk.jiat.luxara.fragment;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;

import com.bumptech.glide.Glide;
import com.google.android.material.chip.Chip;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

import lk.jiat.luxara.R;
import lk.jiat.luxara.adapter.ProductAdapter;
import lk.jiat.luxara.databinding.FragmentSearchBinding;
import lk.jiat.luxara.databinding.ItemSearchSuggestionBinding;
import lk.jiat.luxara.model.Product;
import lk.jiat.luxara.util.AnimUtils;
import lk.jiat.luxara.util.Format;
import lk.jiat.luxara.util.Nav;
import lk.jiat.luxara.util.ProductActions;
import lk.jiat.luxara.util.ProductRepository;
import lk.jiat.luxara.util.SystemInsets;

// Instant, client-side search over the product catalogue with recent searches.
public class SearchFragment extends Fragment {

    private static final String PREFS = "luxara_search";
    private static final String KEY_RECENT = "recent";

    private FragmentSearchBinding binding;
    private ProductAdapter adapter;
    private List<Product> catalogue = new ArrayList<>();
    private final Handler debounce = new Handler(Looper.getMainLooper());

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentSearchBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        SystemInsets.padVertical(binding.searchRoot);

        adapter = new ProductAdapter(null, 0, ProductActions.forFragment(this));
        binding.searchResults.setLayoutManager(new GridLayoutManager(getContext(), 2));
        binding.searchResults.setAdapter(adapter);

        binding.searchBack.setOnClickListener(v -> {
            hideKeyboard();
            Nav.back(this);
        });
        binding.searchClear.setOnClickListener(v -> binding.searchInput.setText(""));
        binding.searchRecentClear.setOnClickListener(v -> {
            prefs().edit().remove(KEY_RECENT).apply();
            renderRecent();
        });

        binding.searchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                binding.searchClear.setVisibility(s.length() > 0 ? View.VISIBLE : View.GONE);
                debounce.removeCallbacksAndMessages(null);
                debounce.postDelayed(() -> runQuery(s.toString(), false), 220);
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
        binding.searchInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH
                    || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
                runQuery(String.valueOf(binding.searchInput.getText()), true);
                hideKeyboard();
                return true;
            }
            return false;
        });

        renderRecent();
        ProductRepository.allProducts(false, new ProductRepository.Callback<List<Product>>() {
            @Override
            public void onResult(List<Product> data) {
                if (binding == null) return;
                catalogue = data;
                renderPopular();
                String q = String.valueOf(binding.searchInput.getText());
                if (!q.trim().isEmpty()) runQuery(q, false);
            }
        });

        binding.searchInput.requestFocus();
        binding.searchInput.postDelayed(() -> {
            if (binding == null) return;
            InputMethodManager imm = (InputMethodManager) requireContext().getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.showSoftInput(binding.searchInput, InputMethodManager.SHOW_IMPLICIT);
        }, 250);
    }

    private void runQuery(String raw, boolean save) {
        if (binding == null) return;
        String q = raw.trim().toLowerCase(Locale.US);
        if (q.isEmpty()) {
            binding.searchSuggestions.setVisibility(View.VISIBLE);
            binding.searchResultsPanel.setVisibility(View.GONE);
            binding.searchEmptyScroll.setVisibility(View.GONE);
            return;
        }
        String[] tokens = q.split("\\s+");
        List<Product> hits = new ArrayList<>();
        for (Product p : catalogue) {
            String hay = ((p.getTitle() == null ? "" : p.getTitle()) + " " +
                    (p.getDescription() == null ? "" : p.getDescription())).toLowerCase(Locale.US);
            boolean all = true;
            for (String t : tokens) {
                if (!hay.contains(t)) {
                    all = false;
                    break;
                }
            }
            if (all) hits.add(p);
        }
        if (save) saveRecent(raw.trim());

        binding.searchSuggestions.setVisibility(View.GONE);
        if (hits.isEmpty()) {
            binding.searchResultsPanel.setVisibility(View.GONE);
            binding.searchEmptyScroll.setVisibility(View.VISIBLE);
            binding.searchEmpty.emptyIcon.setImageResource(R.drawable.lx_ic_search);
            binding.searchEmpty.emptyTitle.setText(R.string.lx_search_none_title);
            binding.searchEmpty.emptyBody.setText(getString(R.string.lx_search_none_body, raw.trim()));
            binding.searchEmpty.emptyAction.setVisibility(View.GONE);
        } else {
            binding.searchEmptyScroll.setVisibility(View.GONE);
            binding.searchResultsPanel.setVisibility(View.VISIBLE);
            binding.searchResultsCount.setText(getString(R.string.lx_search_count, Format.items(hits.size()), raw.trim()));
            adapter.submit(hits);
        }
    }

    private void renderRecent() {
        List<String> recent = recent();
        binding.searchRecent.removeAllViews();
        boolean has = !recent.isEmpty();
        binding.searchRecentHeader.setVisibility(has ? View.VISIBLE : View.GONE);
        binding.searchRecent.setVisibility(has ? View.VISIBLE : View.GONE);
        for (String term : recent) {
            Chip chip = new Chip(requireContext());
            chip.setText(term);
            chip.setCheckable(false);
            chip.setChipIconResource(R.drawable.lx_ic_clock);
            chip.setChipIconVisible(true);
            chip.setChipIconSize(16 * getResources().getDisplayMetrics().density);
            chip.setChipIconTintResource(R.color.lx_muted);
            chip.setOnClickListener(v -> {
                binding.searchInput.setText(term);
                binding.searchInput.setSelection(term.length());
                runQuery(term, true);
                hideKeyboard();
            });
            binding.searchRecent.addView(chip);
        }
    }

    private void renderPopular() {
        binding.searchPopular.removeAllViews();
        List<Product> top = ProductRepository.sortedByRating(catalogue);
        for (int i = 0; i < Math.min(5, top.size()); i++) {
            Product p = top.get(i);
            ItemSearchSuggestionBinding row = ItemSearchSuggestionBinding.inflate(getLayoutInflater(), binding.searchPopular, false);
            row.suggestionTitle.setText(p.getTitle());
            row.suggestionPrice.setText(Format.lkr(p.getPrice()));
            Glide.with(this).load(ProductRepository.firstImage(p)).placeholder(R.drawable.lx_placeholder)
                    .error(R.drawable.lx_placeholder).centerCrop().into(row.suggestionImage);
            row.getRoot().setOnClickListener(v -> {
                hideKeyboard();
                Nav.openProduct(this, p.getProductId());
            });
            binding.searchPopular.addView(row.getRoot());
            AnimUtils.reveal(row.getRoot(), 60L * i);
        }
    }

    private SharedPreferences prefs() {
        return requireContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private List<String> recent() {
        String raw = prefs().getString(KEY_RECENT, "");
        List<String> out = new ArrayList<>();
        if (raw == null || raw.isEmpty()) return out;
        for (String s : raw.split("\n")) if (!s.trim().isEmpty()) out.add(s);
        return out;
    }

    private void saveRecent(String term) {
        if (term.isEmpty()) return;
        LinkedHashSet<String> set = new LinkedHashSet<>();
        set.add(term);
        set.addAll(recent());
        List<String> list = new ArrayList<>(set);
        if (list.size() > 8) list = list.subList(0, 8);
        prefs().edit().putString(KEY_RECENT, String.join("\n", list)).apply();
        renderRecent();
    }

    private void hideKeyboard() {
        if (binding == null) return;
        InputMethodManager imm = (InputMethodManager) requireContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(binding.searchInput.getWindowToken(), 0);
    }

    @Override
    public void onResume() {
        super.onResume();
        ProductActions.chrome(this, false, false);
        if (adapter != null) adapter.notifyDataSetChanged();
    }

    @Override
    public void onPause() {
        super.onPause();
        // Leaving with a query counts as a search worth remembering.
        if (binding != null) {
            String q = String.valueOf(binding.searchInput.getText()).trim();
            if (!q.isEmpty() && binding.searchResultsPanel.getVisibility() == View.VISIBLE) saveRecent(q);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        debounce.removeCallbacksAndMessages(null);
        binding = null;
    }
}
