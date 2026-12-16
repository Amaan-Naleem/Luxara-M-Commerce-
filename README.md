<div align="center">

# LUXARA

**Premium fashion m-commerce app for Android**

Built with Java · Firebase · PayHere

![Platform](https://img.shields.io/badge/Platform-Android-3DDC84?logo=android&logoColor=white)
![Language](https://img.shields.io/badge/Java-11-ED8B00?logo=openjdk&logoColor=white)
![Min SDK](https://img.shields.io/badge/minSdk-24-blue)
![Target SDK](https://img.shields.io/badge/targetSdk-37-blue)
![Firebase](https://img.shields.io/badge/Firebase-Auth%20%7C%20Firestore-FFCA28?logo=firebase&logoColor=black)
![PayHere](https://img.shields.io/badge/Payments-PayHere%20Sandbox-6C2BD9)

</div>

---

## Overview

Luxara is a native Android shopping app for a luxury fashion store. Users can browse products by category, pick a size and color, add items to a cart synced to the cloud, and check out with **PayHere** (Sri Lanka's payment gateway). Orders are written to **Cloud Firestore** once payment succeeds.

The UI uses an ivory, noir and champagne-gold design system with Playfair Display + Plus Jakarta Sans (OFL), a custom line-icon set, editorial artwork, and motion throughout (shared-axis transitions, skeletons, parallax, animated vectors).

---

## Features

| Area | What it does |
|---|---|
| **Brand & splash** | Adaptive gold monogram icon (with themed/monochrome layer), animated vector splash (arch draws on, wordmark settles in), Android 12+ system splash colours |
| **Authentication** | Firebase email/password sign in & sign up on an editorial cover screen, inline validation, password strength meter, password reset email, guest browsing |
| **Home** | Greeting, search entry, auto-playing hero carousel with parallax, category bubbles, service promises, "Trending now" carousel, editorial promo, full collection grid, skeleton loading |
| **Search** | Instant on-device search across titles/descriptions, recent searches, popular picks |
| **Categories & listing** | Editorial category tiles (artwork fallback), listing with sort chips (price, rating), empty states |
| **Product cards** | Rating, low-stock and top-rated badges, wishlist heart, quick-add bottom sheet (size, colour, quantity) with fly-to-bag animation |
| **Product details** | Full-bleed gallery with worm indicator & counter, parallax + fading top bar, size pills / colour swatches, animated quantity stepper, delivery estimate, related products, sticky Add to bag / Buy now, share |
| **Wishlist** | Saved on device, undo on remove |
| **Bag** | Live Firestore cart, swipe-to-remove with undo, animated totals, delivery fee, live badge on toolbar and bottom navigation |
| **Checkout** | Step indicator, validated contact/shipping/billing forms, delivery & PayHere payment cards, itemised summary, PayHere (LKR, sandbox) using the shopper's details |
| **Orders & tracking** | Order confirmation screen, order history with filters, tracking screen with 4-step tracker, timeline, items, address and payment summary |
| **Account** | Profile card, stats, inline name editing, settings (clear search history / wishlist), collections |

## Tech Stack

| Layer | Technology |
|---|---|
| Language | Java 11 |
| UI | XML layouts, ViewBinding, Material Components, ConstraintLayout |
| Architecture | Single-activity shell (`MainActivity`) + fragments |
| Backend | Firebase Authentication, Cloud Firestore, Firebase Analytics |
| Payments | [PayHere Android SDK](https://github.com/PayHereDevs/payhere-android-sdk) `v3.0.18` (sandbox) |
| Images | Glide 5 |
| UI extras | [dotsindicator](https://github.com/tommybuonomo/dotsindicator) for the image slider |
| Utilities | Lombok, Gson |
| Build | Gradle (AGP 9.1, version catalog `libs.versions.toml`) |

---

## Project Structure

```
app/src/main/java/lk/jiat/luxara/
├── activity/
│   ├── SplashActivity.java        # Launcher
│   ├── SignInActivity.java        # Firebase email/password login
│   ├── SignUpActivity.java        # Registration + Firestore user doc
│   └── MainActivity.java          # Drawer + bottom nav + fragment host
├── fragment/
│   ├── HomeFragment.java          # Top-selling carousel
│   ├── CategoryFragment.java      # Category grid
│   ├── ListingFragment.java       # Products by category
│   ├── ProductDetailsFragment.java
│   ├── CartFragment.java
│   ├── CheckoutFragment.java      # Address form + PayHere + order save
│   ├── ProfileFragment.java
│   ├── LoginFragment.java
│   └── Wishlist / Orders / Offers / Settings / Message (placeholders)
├── adapter/                       # RecyclerView & ViewPager adapters
├── model/                         # Product, Category, CartItem, Order, User
├── listener/FirestoreCallBack.java
└── util/
    ├── CartHelper.java            # Attribute chips + add-to-cart
    └── AnimUtils.java
```

---

## Firestore Data Model

```
categories/{id}
  categoryId, name, imageUrl

products/{id}
  productId, title, description, price, categoryId,
  images[], stockCount, status, rating,
  attributes[] { name, type: "text" | "color", values[] }

users/{uid}
  uid, name, email, profilePicUrl
  └── cart/{productId}
        productId, quantity, attributes[] { name, value }

orders/{id}
  orderId, userId, totalAmount, status, orderDate,
  orderItems[] { productId, unitPrice, quantity, attributes[] },
  shippingAddress { name, email, contact, address1, address2, city, postcode },
  billingAddress  { ... }
```

---

## Getting Started

### Prerequisites

- Android Studio (latest stable)
- JDK 11+
- An Android device or emulator running API 24+
- A Firebase project
- A [PayHere sandbox](https://sandbox.payhere.lk) merchant account

### 1. Clone

```bash
git clone https://github.com/Amaan-Naleem/Luxara-M-Commerce-.git
cd Luxara-M-Commerce-
```

### 2. Connect Firebase

1. Create a Firebase project and add an Android app with the package name **`lk.jiat.luxara`**.
2. Download `google-services.json` and place it in `app/`.
3. Enable **Authentication → Email/Password**.
4. Create a **Cloud Firestore** database.
5. Add `categories` and `products` documents that match the [data model](#firestore-data-model).

> **Tip:** `CartHelper.seedProductAttributes()` adds default Size/Color attributes to every product. Call it once from `MainActivity.onCreate()`, then remove the call.

> **Index:** the category listing query (`whereEqualTo("categoryId")` + `orderBy("title")`) needs a composite index. Firestore logs a link to create it on first run.

### 3. Configure PayHere

In `CheckoutFragment.java`, set your own sandbox merchant ID:

```java
req.setSandBox(true);
req.setMerchantId("YOUR_MERCHANT_ID");
req.setCurrency("LKR");
```

Then add the app's package name as an allowed app in the PayHere sandbox dashboard.

### 4. Run

Open the project in Android Studio, let Gradle sync, and run the `app` configuration.

```bash
./gradlew assembleDebug
```

---

## Payment Flow

```
Cart ──► Checkout form ──► Order (PENDING) ──► PayHere sandbox
                                                    │
                              ┌─────────────────────┴──────────┐
                           success                           failure / cancel
                              │                                 │
                   Order saved as PAID                 Toast with reason
                   Cart cleared                        Cart kept
```

---

## Screenshots

| Splash | Home | Product | Cart | Checkout |
|:-:|:-:|:-:|:-:|:-:|
| <img src="docs/splash.png" width="160"/> | <img src="docs/home.png" width="160"/> | <img src="docs/product.png" width="160"/> | <img src="docs/cart.png" width="160"/> | <img src="docs/checkout.png" width="160"/> |

> Add screenshots to a `docs/` folder using the file names above.

---

## Roadmap

- [x] Firebase email/password auth
- [x] Category and product browsing
- [x] Size/Color attribute selection
- [x] Firestore-backed cart
- [x] Checkout with PayHere sandbox
- [x] Order persistence
- [ ] Wishlist
- [ ] Order history
- [ ] Offers & promotions
- [ ] Firebase Storage for profile and product images
- [ ] Product search
- [ ] Google sign-in
- [ ] PayHere live mode

---

## Author

**Amaan Naleem**
Software Engineering undergraduate, Birmingham City University (via Java Institute)

[![GitHub](https://img.shields.io/badge/GitHub-Amaan--Naleem-181717?logo=github)](https://github.com/Amaan-Naleem)

---

<div align="center">
<sub>Built as an academic project. Payments run in PayHere <b>sandbox</b> mode only, so no real transactions are made.</sub>
</div>
