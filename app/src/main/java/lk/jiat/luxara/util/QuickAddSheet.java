package lk.jiat.luxara.util;

import android.content.Context;
import android.view.LayoutInflater;

import com.bumptech.glide.Glide;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.chip.ChipGroup;

import java.util.Map;

import lk.jiat.luxara.R;
import lk.jiat.luxara.databinding.SheetQuickAddBinding;
import lk.jiat.luxara.model.Product;

// Bottom sheet that lets shoppers pick size / colour / quantity without leaving the list.
public final class QuickAddSheet {

    public interface OnAdded {
        void onAdded(Product product, int quantity);
    }

    private QuickAddSheet() {
    }

    public static void show(Context context, Product product, OnAdded onAdded) {
        if (CartHelper.requireLogin(context)) return;

        BottomSheetDialog dialog = new BottomSheetDialog(context);
        SheetQuickAddBinding b = SheetQuickAddBinding.inflate(LayoutInflater.from(context));
        dialog.setContentView(b.getRoot());
        dialog.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
        dialog.getBehavior().setSkipCollapsed(true);

        b.quickTitle.setText(product.getTitle());
        b.quickPrice.setText(Format.lkr(product.getPrice()));
        Glide.with(context).load(ProductRepository.firstImage(product))
                .placeholder(R.drawable.lx_placeholder).error(R.drawable.lx_placeholder)
                .centerCrop().into(b.quickImage);

        Map<String, ChipGroup> groups = CartHelper.renderSelectors(context, b.quickAttributes, product, null);
        QtyStepper stepper = new QtyStepper(b.quickStepper.getRoot(), 1, 1, 10);

        Runnable updateButton = () -> b.quickAddBtn.setText(context.getString(R.string.lx_add_to_bag_total,
                Format.lkr(product.getPrice() * stepper.get())));
        updateButton.run();
        stepper.setOnChange(v -> updateButton.run());

        b.quickClose.setOnClickListener(v -> dialog.dismiss());
        b.quickAddBtn.setOnClickListener(v -> {
            b.quickAddBtn.setEnabled(false);
            b.quickAddBtn.setText(R.string.lx_adding);
            int qty = stepper.get();
            CartHelper.addToCart(context, product, CartHelper.getSelected(groups), qty, new CartHelper.AddListener() {
                @Override
                public void onAdded() {
                    dialog.dismiss();
                    if (onAdded != null) onAdded.onAdded(product, qty);
                }

                @Override
                public void onFailed(String message) {
                    b.quickAddBtn.setEnabled(true);
                    updateButton.run();
                    AnimUtils.shake(b.quickAddBtn);
                    android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_LONG).show();
                }
            });
        });
        dialog.show();
    }
}
