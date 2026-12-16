package lk.jiat.luxara.fragment;

import android.content.Intent;
import android.os.Bundle;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;

import android.util.Log;
import android.util.Patterns;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import com.bumptech.glide.Glide;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import lk.jiat.luxara.R;
import lk.jiat.luxara.databinding.FragmentCheckoutBinding;
import lk.jiat.luxara.databinding.ItemCheckoutLineBinding;
import lk.jiat.luxara.listener.FirestoreCallBack;
import lk.jiat.luxara.model.CartItem;
import lk.jiat.luxara.model.Order;
import lk.jiat.luxara.model.Product;
import lk.jiat.luxara.util.AnimUtils;
import lk.jiat.luxara.util.CartHelper;
import lk.jiat.luxara.util.Format;
import lk.jiat.luxara.util.Nav;
import lk.jiat.luxara.util.ProductActions;
import lk.jiat.luxara.util.ProductRepository;
import lk.jiat.luxara.util.SystemInsets;
import lk.payhere.androidsdk.PHConstants;
import lk.payhere.androidsdk.PHMainActivity;
import lk.payhere.androidsdk.PHResponse;
import lk.payhere.androidsdk.model.InitRequest;
import lk.payhere.androidsdk.model.StatusResponse;

public class CheckoutFragment extends Fragment {

    // Flat island-wide delivery fee (shared with the bag summary).
    public static final double SHIPPING_COST = 400;

    private FragmentCheckoutBinding binding;
    private FirebaseFirestore db;
    private FirebaseAuth firebaseAuth;
    private double total;
    private boolean paymentActive;
    private boolean savingOrder;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        db = FirebaseFirestore.getInstance();
        firebaseAuth = FirebaseAuth.getInstance();
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        binding = FragmentCheckoutBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        SystemInsets.padTop(binding.checkoutHeader);
        SystemInsets.padBottom(binding.checkoutBottomBar);

        binding.checkoutBack.setOnClickListener(v -> Nav.back(this));

        FirebaseUser currentUser = firebaseAuth.getCurrentUser();

        if (currentUser == null) {
            Nav.back(this);
            return;
        }

        String uid = currentUser.getUid();
        prefillContact(currentUser);

        double shippingCost = SHIPPING_COST;
        binding.checkoutShipping.setText(Format.lkrExact(shippingCost));
        binding.tvShipStandardPrice.setText(Format.lkr(shippingCost));
        binding.checkoutEta.setText(getString(R.string.lx_eta, Format.deliveryWindow(null, 3, 6)));

        AnimUtils.revealChildren(binding.checkoutContent, 80, 70);

        getCartItems(cartItems -> {
            if (binding == null) return;
            if (cartItems.isEmpty()) {
                Toast.makeText(requireContext(), R.string.lx_bag_empty_title, Toast.LENGTH_SHORT).show();
                Nav.back(this);
                return;
            }
            ArrayList<String> productIds = new ArrayList<>();
            cartItems.forEach(cartItem -> {
                if (cartItem.getProductId() != null) {
                    productIds.add(cartItem.getProductId());
                }
            });
            getProductsByIds(productIds, data -> {
                if (binding == null) return;
                double subTotal = 0;

                for (CartItem cartItem : cartItems) {
                    Product product = data.get(cartItem.getProductId());
                    if (product != null) {
                        subTotal += product.getPrice() * cartItem.getQuantity();
                    }
                }

                total = subTotal + shippingCost;

                renderLines(cartItems, data);
                binding.checkoutSubtotal.setText(Format.lkrExact(subTotal));
                binding.checkoutTotal.setText(Format.lkrExact(total));
                AnimUtils.countTo(binding.tvBottomTotal, 0, total);
                binding.checkoutBtnProceed.setText(getString(R.string.lx_pay_amount, Format.lkr(total)));
                binding.checkoutBtnProceed.setEnabled(true);
                paymentActive = true;
            });
        });

        binding.shippingDetailsCheckBilling.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isChecked) AnimUtils.collapse(binding.layoutBillingSection);
            else AnimUtils.expand(binding.layoutBillingSection);
        });

        binding.checkoutBtnProceed.setOnClickListener(v -> {
            if (!paymentActive) {
                Toast.makeText(requireContext(), "Loading totals, try again", Toast.LENGTH_SHORT).show();
                return;
            }
            if (!validate()) {
                AnimUtils.shake(binding.checkoutBtnProceed);
                Snackbar.make(binding.getRoot(), R.string.lx_fix_fields, Snackbar.LENGTH_SHORT)
                        .setAnchorView(binding.checkoutBottomBar).show();
                return;
            }
            setStep(3);
            setBusy(true);

            InitRequest req = new InitRequest();
            req.setSandBox(true);

            req.setMerchantId("1231416"); // real numeric ID from PayHere sandbox
            req.setMerchantSecret("MzUyNzAzODcwMTExODI0OTU5NjQxOTY2NjE0MDgzOTQ1MDg5Mzc5"); // secret of the app registered with package lk.jiat.luxara
            req.setCurrency("LKR");
            req.setAmount(Math.round(total * 100.0) / 100.0);
            req.setOrderId("ORD-" + System.currentTimeMillis());
            req.setItemsDescription("Luxara order");

            // Customer details now come from the shipping form.
            String fullName = text(binding.shippingDetailsName);
            String[] parts = fullName.split("\\s+", 2);
            req.getCustomer().setFirstName(parts[0]);
            req.getCustomer().setLastName(parts.length > 1 ? parts[1] : parts[0]);
            req.getCustomer().setEmail(text(binding.shippingDetailsEmail));
            req.getCustomer().setPhone(text(binding.shippingDetailsContact));
            String address = text(binding.shippingDetailsAddress1);
            String address2 = text(binding.shippingDetailsAddress2);
            if (!address2.isEmpty()) address = address + ", " + address2;
            req.getCustomer().getAddress().setAddress(address);
            req.getCustomer().getAddress().setCity(text(binding.shippingDetailsCity));
            req.getCustomer().getAddress().setCountry("Sri Lanka");

//                req.setNotifyUrl("https://luxara.requestcatcher.com/");


            Intent intent = new Intent(getActivity(), PHMainActivity.class);
            intent.putExtra(PHConstants.INTENT_EXTRA_DATA, req);

            payhereLauncher.launch(intent);
        });
    }

    private void prefillContact(FirebaseUser user) {
        if (user.getEmail() != null && text(binding.shippingDetailsEmail).isEmpty()) {
            binding.shippingDetailsEmail.setText(user.getEmail());
        }
        db.collection("users").document(user.getUid()).get().addOnSuccessListener(doc -> {
            if (binding == null) return;
            String name = doc.getString("name");
            if (name != null && text(binding.shippingDetailsName).isEmpty()) binding.shippingDetailsName.setText(name);
        });
    }

    private void renderLines(List<CartItem> cartItems, Map<String, Product> data) {
        binding.checkoutItems.removeAllViews();
        for (CartItem item : cartItems) {
            Product p = data.get(item.getProductId());
            if (p == null) continue;
            ItemCheckoutLineBinding line = ItemCheckoutLineBinding.inflate(getLayoutInflater(), binding.checkoutItems, false);
            line.lineTitle.setText(p.getTitle());
            StringBuilder meta = new StringBuilder(getString(R.string.lx_qty_x, item.getQuantity()));
            if (item.getAttributes() != null) {
                for (CartItem.Attribute a : item.getAttributes()) {
                    if (a.getValue() == null) continue;
                    meta.append("  ·  ").append(CartHelper.isColorAttr(a.getName(), a.getValue())
                            ? CartHelper.colorName(a.getValue()) : a.getValue());
                }
            }
            line.lineMeta.setText(meta.toString());
            line.linePrice.setText(Format.lkr(p.getPrice() * item.getQuantity()));
            Glide.with(this).load(ProductRepository.firstImage(p)).placeholder(R.drawable.lx_placeholder)
                    .error(R.drawable.lx_placeholder).centerCrop().into(line.lineImage);
            binding.checkoutItems.addView(line.getRoot());
        }
    }

    // ── Validation ──────────────────────────────────────────────────
    private boolean validate() {
        boolean ok = validateAddress(binding.tilshipName, binding.tilshipEmail, binding.tilshipContact,
                binding.tilshipAddress1, binding.tilshipCity);
        if (!binding.shippingDetailsCheckBilling.isChecked()) {
            ok &= validateAddress(binding.tilbillName, binding.tilbillEmail, binding.tilbillContact,
                    binding.tilbillAddress1, binding.tilbillCity);
        }
        return ok;
    }

    private boolean validateAddress(TextInputLayout name, TextInputLayout email, TextInputLayout phone,
                                    TextInputLayout address, TextInputLayout city) {
        boolean ok = true;
        ok &= require(name, text(name).length() >= 2, "Enter your full name");
        ok &= require(email, Patterns.EMAIL_ADDRESS.matcher(text(email)).matches(), "Enter a valid email");
        String digits = text(phone).replaceAll("[^0-9]", "");
        ok &= require(phone, digits.length() >= 9 && digits.length() <= 12, "Enter a valid mobile number");
        ok &= require(address, !text(address).isEmpty(), "Address is required");
        ok &= require(city, !text(city).isEmpty(), "City is required");
        return ok;
    }

    private boolean require(TextInputLayout layout, boolean valid, String error) {
        layout.setError(valid ? null : error);
        layout.setErrorEnabled(!valid);
        if (!valid && binding != null) {
            binding.checkoutScroll.post(() -> {
                if (binding != null) binding.checkoutScroll.smoothScrollTo(0, Math.max(0, topWithin(layout) - 40));
            });
        }
        return valid;
    }

    private int topWithin(View v) {
        int top = 0;
        View cur = v;
        while (cur != null && cur != binding.checkoutContent) {
            top += cur.getTop();
            cur = (View) cur.getParent();
        }
        return top;
    }

    private static String text(TextInputLayout l) {
        return l.getEditText() == null ? "" : String.valueOf(l.getEditText().getText()).trim();
    }

    private static String text(EditText e) {
        return String.valueOf(e.getText()).trim();
    }

    // ── UI state ────────────────────────────────────────────────────
    private void setBusy(boolean busy) {
        if (binding == null) return;
        // Keep the dark button while busy so the white spinner stays visible.
        binding.checkoutBtnProceed.setClickable(!busy);
        binding.checkoutBtnProceed.setTextColor(ContextCompat.getColorStateList(requireContext(),
                busy ? R.color.lx_transparent : R.color.lx_sel_button_filled_text));
        binding.checkoutBtnProceed.setIconTint(ContextCompat.getColorStateList(requireContext(),
                busy ? R.color.lx_transparent : R.color.lx_sel_button_filled_text));
        binding.proceedProgress.setVisibility(busy ? View.VISIBLE : View.GONE);
    }

    private void setStep(int step) {
        if (binding == null) return;
        styleStep(binding.stepShipping, binding.stepShippingLabel, step > 2 ? "✓" : "2", step >= 2, step > 2);
        styleStep(binding.stepPayment, binding.stepPaymentLabel, "3", step >= 3, false);
        binding.stepLinePayment.setBackgroundColor(ContextCompat.getColor(requireContext(),
                step >= 3 ? R.color.lx_ink : R.color.lx_line_strong));
    }

    private void styleStep(TextView num, TextView label, String text, boolean active, boolean done) {
        num.setText(text);
        num.setBackgroundResource(done ? R.drawable.bg_lx_timeline_done
                : active ? R.drawable.bg_lx_circle_gold : R.drawable.bg_lx_timeline_pending);
        num.setTextColor(ContextCompat.getColor(requireContext(), active ? R.color.lx_white : R.color.lx_muted));
        label.setTextColor(ContextCompat.getColor(requireContext(), active ? R.color.lx_ink : R.color.lx_muted));
        if (active) AnimUtils.bounce(num);
    }

    private void saveOrder(String uid) {
        {
            db.collection("users").document(uid).collection("cart")
                    .get()
                    .addOnSuccessListener(qds -> {
                        if (binding == null) return;

                        if (qds.isEmpty()) {
                            Toast.makeText(requireContext(), "Cart is empty", Toast.LENGTH_SHORT).show();
                            return;
                        }

                        List<CartItem> cartItems = qds.toObjects(CartItem.class);

                        Order order = new Order();
                        order.setOrderId(String.valueOf(System.currentTimeMillis()));
                        order.setUserId(uid);
                        order.setStatus("PENDING");
                        order.setOrderDate(Timestamp.now());

                        Order.Address shippingAddress = Order.Address.builder()
                                .name(binding.shippingDetailsName.getText().toString())
                                .email(binding.shippingDetailsEmail.getText().toString())
                                .contact(binding.shippingDetailsContact.getText().toString())
                                .address1(binding.shippingDetailsAddress1.getText().toString())
                                .address2(binding.shippingDetailsAddress2.getText().toString())
                                .city(binding.shippingDetailsCity.getText().toString())
                                .postcode(binding.shippingDetailsPostal.getText().toString())
                                .build();

                        order.setShippingAddress(shippingAddress);

                        if (binding.shippingDetailsCheckBilling.isChecked()) {
                            order.setBillingAddress(shippingAddress);
                        } else {
                            Order.Address billingAddress = Order.Address.builder()
                                    .name(binding.billingDetailsName.getText().toString())
                                    .email(binding.billingDetailsEmail.getText().toString())
                                    .contact(binding.billingDetailsContact.getText().toString())
                                    .address1(binding.billingDetailsAddress1.getText().toString())
                                    .address2(binding.billingDetailsAddress2.getText().toString())
                                    .city(binding.billingDetailsCity.getText().toString())
                                    .postcode(binding.billingDetailsPostal.getText().toString())
                                    .build();

                            order.setBillingAddress(billingAddress);
                        }

                        List<Order.OrderItem> orderItems = new ArrayList<>();

                        for (CartItem cartItem : cartItems) {

                            List<Order.OrderItem.Attribute> attributes = new ArrayList<>();

                            if (cartItem.getAttributes() != null) {
                                for (CartItem.Attribute at : cartItem.getAttributes()) {
                                    attributes.add(Order.OrderItem.Attribute.builder()
                                            .name(at.getName())
                                            .value(at.getValue())
                                            .build());
                                }
                            }

                            orderItems.add(Order.OrderItem.builder()
                                    .productId(cartItem.getProductId())
                                    .unitPrice(0)
                                    .quantity(cartItem.getQuantity())
                                    .attributes(attributes)
                                    .build());
                        }

                        order.setOrderItems(orderItems);

                        db.collection("orders").document()
                                .set(order)
                                .addOnSuccessListener(aVoid -> {
                                    if (getContext() != null) {
                                        Toast.makeText(getContext(), "Order Saved !", Toast.LENGTH_SHORT).show();
                                    }
                                });
                    });
        }
    }

    // Always calls back (with an empty list when the cart is empty).
    private void getCartItems(FirestoreCallBack<List<CartItem>> callBack) {

        String vid = firebaseAuth.getCurrentUser().getUid();

        db.collection("users").document(vid).collection("cart")
                .get().addOnSuccessListener(new OnSuccessListener<QuerySnapshot>() {
                    @Override
                    public void onSuccess(QuerySnapshot qds) {
                        List<CartItem> cartItems = qds.isEmpty() ? new ArrayList<>() : qds.toObjects(CartItem.class);
                        callBack.onCallback(cartItems);
                    }

                });

    }

    private void getProductsByIds(List<String> productIds, FirestoreCallBack<Map<String, Product>> callBack) {

        Map<String, Product> products = new HashMap<>();

        if (productIds == null || productIds.isEmpty()) {
            callBack.onCallback(products);
            return;
        }

        db.collection("products").whereIn("productId", productIds).get().addOnSuccessListener(new OnSuccessListener<QuerySnapshot>() {
            @Override
            public void onSuccess(QuerySnapshot qds) {
                qds.getDocuments().forEach(ds -> {
                    Product product = ds.toObject(Product.class);
                    if (product != null) {
                        products.put(product.getProductId(), product);
                    }
                });
                callBack.onCallback(products);
            }
        });

    }


    private final ActivityResultLauncher<Intent> payhereLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(),
                    result -> {
                        Intent data = result.getData();
                        Log.e("PAYHERE", "resultCode=" + result.getResultCode() + ", data=" + data);

                        if (data != null && data.hasExtra(PHConstants.INTENT_EXTRA_RESULT)) {
                            Object extra = data.getSerializableExtra(PHConstants.INTENT_EXTRA_RESULT);
                            Log.e("PAYHERE", "result=" + extra);

                            if (extra instanceof PHResponse) {
                                PHResponse<?> response = (PHResponse<?>) extra;
                                String msg = response.toString();
                                if (response.getData() instanceof StatusResponse) {
                                    msg = ((StatusResponse) response.getData()).getMessage();
                                }
                                if (response.isSuccess()) {
                                    StatusResponse statusResponse = (StatusResponse) response.getData();
                                    saveOrder(statusResponse);

                                    Log.i("PAYHERE", "Payment successful: " + msg);
                                } else {
                                    Log.e("PAYHERE", "Payment failed: " + msg);
                                    onPaymentFailed(msg);
                                }
                            }
                        } else {
                            setBusy(false);
                            setStep(2);
                            if (binding != null) {
                                Snackbar.make(binding.getRoot(), R.string.lx_payment_cancelled, Snackbar.LENGTH_LONG)
                                        .setAnchorView(binding.checkoutBottomBar).show();
                            }
                        }
                    });

    private void onPaymentFailed(String msg) {
        setBusy(false);
        setStep(2);
        if (getContext() == null) return;
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.lx_payment_failed_title)
                .setMessage(msg == null || msg.isEmpty() ? getString(R.string.lx_load_error) : msg)
                .setNegativeButton(R.string.lx_cancel, null)
                .setPositiveButton(R.string.lx_retry, (d, w) -> {
                    if (binding != null) binding.checkoutBtnProceed.performClick();
                })
                .show();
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

    private void saveOrder(StatusResponse statusResponse) {
        if (savingOrder) return;
        savingOrder = true;
        if (binding != null) binding.checkoutBtnProceed.setContentDescription(getString(R.string.lx_saving_order));
        getCartItems(cartItems -> {
            if (binding == null || cartItems.isEmpty()) {
                savingOrder = false;
                return;
            }

            String uid = firebaseAuth.getCurrentUser().getUid();

            Order order = new Order();
            order.setOrderId(String.valueOf(System.currentTimeMillis()));
            order.setUserId(uid);
            order.setTotalAmount(total);
            order.setStatus("PAID");
            order.setOrderDate(Timestamp.now());


            String shipping_name = binding.shippingDetailsName.getText().toString();
            String shipping_email = binding.shippingDetailsEmail.getText().toString();
            String shipping_contact = binding.shippingDetailsContact.getText().toString();
            String shipping_address1 = binding.shippingDetailsAddress1.getText().toString();
            String shipping_address2 = binding.shippingDetailsAddress2.getText().toString();
            String shipping_city = binding.shippingDetailsCity.getText().toString();
            String shipping_postCode = binding.shippingDetailsPostal.getText().toString();

            Order.Address shippingAddress = Order.Address.builder().name(shipping_name).email(shipping_email).contact(shipping_contact).address1(shipping_address1).address2(shipping_address2).city(shipping_city).postcode(shipping_postCode).build();

            order.setShippingAddress(shippingAddress);

            if (!binding.shippingDetailsCheckBilling.isChecked()) {
                String billing_name = binding.billingDetailsName.getText().toString();
                String billing_email = binding.billingDetailsEmail.getText().toString();
                String billing_contact = binding.billingDetailsContact.getText().toString();
                String billing_address1 = binding.billingDetailsAddress1.getText().toString();
                String billing_address2 = binding.billingDetailsAddress2.getText().toString();
                String billing_city = binding.billingDetailsCity.getText().toString();
                String billing_postCode = binding.billingDetailsPostal.getText().toString();

                Order.Address billingAddress = Order.Address.builder().name(billing_name).email(billing_email).contact(billing_contact).address1(billing_address1).address2(billing_address2).city(billing_city).postcode(billing_postCode).build();

                order.setBillingAddress(billingAddress);
            } else {
                order.setBillingAddress(shippingAddress);
            }


            ArrayList<String> productIds = new ArrayList<>();
            cartItems.forEach(cartItem -> {
                productIds.add(cartItem.getProductId());
            });

            List<Order.OrderItem> orderItems = new ArrayList<>();

            getProductsByIds(productIds, data -> {

                for (CartItem cartItem : cartItems) {
                    Product product = data.get(cartItem.getProductId());

                    if (product != null) {

                        List<Order.OrderItem.Attribute> attributes = new ArrayList<>();

                        if (cartItem.getAttributes() != null) {
                            for (CartItem.Attribute at : cartItem.getAttributes()) {
                                Order.OrderItem.Attribute attribute = Order.OrderItem.Attribute.builder().name(at.getName()).value(at.getValue()).build();

                                attributes.add(attribute);
                            }
                        }

                        Order.OrderItem orderItem = Order.OrderItem.builder().productId(cartItem.getProductId()).unitPrice(product.getPrice()).quantity(cartItem.getQuantity()).attributes(attributes).build();
                        orderItems.add(orderItem);


                        order.setOrderItems(orderItems);

                    }
                }
                db.collection("orders").document().set(order).addOnSuccessListener(aVoid -> {

                    // Clear cart
                    db.collection("users").document(uid).collection("cart")
                            .get()
                            .addOnSuccessListener(qds -> {
                                qds.getDocuments().forEach(ds -> {
                                    ds.getReference().delete();
                                });
                            });

                    if (!isAdded()) return;
                    Bundle args = new Bundle();
                    args.putString(OrderSuccessFragment.ARG_ORDER_ID, order.getOrderId());
                    args.putDouble(OrderSuccessFragment.ARG_TOTAL, total);
                    OrderSuccessFragment success = new OrderSuccessFragment();
                    success.setArguments(args);

                    FragmentManager fm = getParentFragmentManager();
                    fm.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
                    fm.beginTransaction()
                            .setReorderingAllowed(true)
                            .setCustomAnimations(R.anim.lx_rise_enter, R.anim.lx_tab_exit)
                            .replace(R.id.fragment_container, success)
                            .commit();

                }).addOnFailureListener(e -> {
                    savingOrder = false;
                    setBusy(false);
                    if (getContext() != null) {
                        Toast.makeText(getContext(), "Order could not be saved: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    }
                });

            });


        });

    }
}
