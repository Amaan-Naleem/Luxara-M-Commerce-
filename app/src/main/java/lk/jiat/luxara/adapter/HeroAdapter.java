package lk.jiat.luxara.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

import lk.jiat.luxara.R;

// Editorial hero carousel on Home.
public class HeroAdapter extends RecyclerView.Adapter<HeroAdapter.VH> {

    public static class Slide {
        final int image;
        final String overline, title, subtitle, cta;
        final boolean lightArtwork;

        public Slide(int image, String overline, String title, String subtitle, String cta, boolean lightArtwork) {
            this.image = image;
            this.overline = overline;
            this.title = title;
            this.subtitle = subtitle;
            this.cta = cta;
            this.lightArtwork = lightArtwork;
        }
    }

    public interface OnSlideClick {
        void onSlideClick(int position);
    }

    private final List<Slide> slides;
    private final OnSlideClick listener;

    public HeroAdapter(List<Slide> slides, OnSlideClick listener) {
        this.slides = slides;
        this.listener = listener;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_hero_banner, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Slide s = slides.get(position);
        h.image.setImageResource(s.image);
        h.overline.setText(s.overline);
        h.title.setText(s.title);
        h.subtitle.setText(s.subtitle);
        h.cta.setText(s.cta);
        int ink = ContextCompat.getColor(h.itemView.getContext(), R.color.lx_ink);
        int white = ContextCompat.getColor(h.itemView.getContext(), R.color.lx_white);
        if (s.lightArtwork) {
            h.scrim.setBackgroundResource(R.drawable.bg_lx_scrim_left_light);
            h.title.setTextColor(ink);
            h.subtitle.setTextColor(ContextCompat.getColor(h.itemView.getContext(), R.color.lx_ink_2));
            h.overline.setTextColor(ContextCompat.getColor(h.itemView.getContext(), R.color.lx_gold_dark));
            h.cta.setBackgroundResource(R.drawable.bg_lx_pill_ink);
            h.cta.setTextColor(white);
        } else {
            h.scrim.setBackgroundResource(R.drawable.bg_lx_scrim_left);
            h.title.setTextColor(white);
            h.subtitle.setTextColor(ContextCompat.getColor(h.itemView.getContext(), R.color.lx_white_70));
            h.overline.setTextColor(ContextCompat.getColor(h.itemView.getContext(), R.color.lx_gold_light));
            h.cta.setBackgroundResource(R.drawable.bg_lx_pill_white);
            h.cta.setTextColor(ink);
        }
        h.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onSlideClick(position);
        });
    }

    @Override
    public int getItemCount() {
        return slides.size();
    }

    // Exposed so the page transformer can parallax the artwork.
    public static class VH extends RecyclerView.ViewHolder {
        public final ImageView image;
        public final View scrim, content;
        final TextView overline, title, subtitle, cta;

        VH(@NonNull View v) {
            super(v);
            image = v.findViewById(R.id.hero_image);
            scrim = v.findViewById(R.id.hero_scrim);
            content = v.findViewById(R.id.hero_content);
            overline = v.findViewById(R.id.hero_overline);
            title = v.findViewById(R.id.hero_title);
            subtitle = v.findViewById(R.id.hero_subtitle);
            cta = v.findViewById(R.id.hero_cta);
        }
    }
}
