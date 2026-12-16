package lk.jiat.luxara.fragment;

import android.graphics.drawable.Animatable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.OvershootInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import lk.jiat.luxara.R;
import lk.jiat.luxara.activity.MainActivity;
import lk.jiat.luxara.databinding.FragmentOrderSuccessBinding;
import lk.jiat.luxara.util.AnimUtils;
import lk.jiat.luxara.util.Format;
import lk.jiat.luxara.util.Nav;
import lk.jiat.luxara.util.ProductActions;
import lk.jiat.luxara.util.SystemInsets;

// Celebration screen shown after PayHere confirms payment and the order is saved.
public class OrderSuccessFragment extends Fragment {

    public static final String ARG_ORDER_ID = "orderId";
    public static final String ARG_TOTAL = "total";

    private FragmentOrderSuccessBinding binding;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentOrderSuccessBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        SystemInsets.padVertical(binding.successContent);

        String orderId = getArguments() == null ? null : getArguments().getString(ARG_ORDER_ID);
        double total = getArguments() == null ? 0 : getArguments().getDouble(ARG_TOTAL);

        binding.successOrderId.setText(Format.orderNumber(orderId));
        binding.successTotal.setText(Format.lkrExact(total));
        binding.successEta.setText(Format.deliveryWindow(null, 3, 6));

        // Halo pops, tick draws, then content rises in.
        binding.successHalo.setScaleX(0.4f);
        binding.successHalo.setScaleY(0.4f);
        binding.successHalo.setAlpha(0f);
        binding.successHalo.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(600)
                .setInterpolator(new OvershootInterpolator(1.6f)).start();
        if (binding.successCheck.getDrawable() instanceof Animatable) {
            binding.successCheck.postDelayed(() -> {
                if (binding != null) ((Animatable) binding.successCheck.getDrawable()).start();
            }, 150);
        }
        AnimUtils.reveal(binding.successOverline, 500);
        AnimUtils.reveal(binding.successTitle, 580);
        AnimUtils.reveal(binding.successBody, 660);
        AnimUtils.reveal(binding.successCard, 760);
        AnimUtils.reveal(binding.successTrack, 860);
        AnimUtils.reveal(binding.successContinue, 920);

        binding.successTrack.setOnClickListener(v -> {
            Bundle args = new Bundle();
            args.putString(OrderDetailsFragment.ARG_ORDER_ID, orderId);
            OrderDetailsFragment f = new OrderDetailsFragment();
            f.setArguments(args);
            Nav.push(this, f);
        });
        binding.successContinue.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).resetToTab(R.id.bottom_nav_home);
            }
        });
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
