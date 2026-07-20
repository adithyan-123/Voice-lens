package developer.Angel_eye;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.viewpager2.widget.ViewPager2;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.List;

public class OnboardingActivity extends AppCompatActivity {

    private ViewPager2 viewPager;
    private LinearLayout dotsLayout;
    private MaterialButton btnNext;
    private MaterialButton btnSkip;

    private static final String PREFS_NAME = "angel_eye_prefs";
    private static final String KEY_ONBOARDING_DONE = "onboarding_done";

    // ── Static check — call from MainActivity.onCreate() before setContentView ──
    public static boolean shouldShow(android.content.Context ctx) {
        SharedPreferences prefs = ctx.getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        return !prefs.getBoolean(KEY_ONBOARDING_DONE, false);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
//        setContentView(R.layout.activity_onboarding);
        setContentView(R.layout.activity_onboarding);
        viewPager   = findViewById(R.id.onboardingViewPager);
        dotsLayout  = findViewById(R.id.dotsLayout);
        btnNext     = findViewById(R.id.btnOnboardingNext);
        btnSkip     = findViewById(R.id.btnOnboardingSkip);

        List<OnboardingPage> pages = buildPages();
        OnboardingAdapter adapter = new OnboardingAdapter(pages);
        viewPager.setAdapter(adapter);

        setupDots(pages.size());
        updateDots(0);

        viewPager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                updateDots(position);
                boolean isLast = position == pages.size() - 1;
                btnNext.setText(isLast ? "Get started" : "Next");
                btnSkip.setVisibility(isLast ? View.GONE : View.VISIBLE);
            }
        });

        btnNext.setOnClickListener(v -> {
            int current = viewPager.getCurrentItem();
            if (current < pages.size() - 1) {
                viewPager.setCurrentItem(current + 1);
            } else {
                finishOnboarding();
            }
        });

        btnSkip.setOnClickListener(v -> finishOnboarding());
    }

    private void finishOnboarding() {
//        getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        getSharedPreferences("angel_eye_prefs", MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_ONBOARDING_DONE, true)
                .apply();
//        startActivity(new Intent(this, MainActivity.class));
//        finish();
        Intent intent = new Intent(this, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private List<OnboardingPage> buildPages() {
        List<OnboardingPage> pages = new ArrayList<>();

        pages.add(new OnboardingPage(
                "📖",
                "Welcome to Voice lens",
                "Scan printed text from books, documents, and signs in 13 Indian languages — and hear it read aloud.",
                null
        ));

        pages.add(new OnboardingPage(
                "💡",
                "Use good lighting",
                "Scan in bright, even light. Avoid shadows falling across the page — they confuse the OCR engine and cause wrong characters.",
                "Bad: dim room, shadow from your hand\nGood: near a window or under a lamp"
        ));

        pages.add(new OnboardingPage(
                "📐",
                "Hold the camera straight",
                "Keep the page flat on a surface and hold your phone directly above it. Avoid shooting from an angle — it distorts the text.",
                "Bad: tilted phone, angled book\nGood: phone parallel to the page"
        ));

        pages.add(new OnboardingPage(
                "🔍",
                "Fill the frame with text",
                "Get close enough so the text fills most of the frame and is sharp. Blurry or tiny text gives poor results.",
                "Bad: too far away, shaky hands\nGood: close, steady, sharp"
        ));

        pages.add(new OnboardingPage(
                "🌐",
                "Pick the right language",
                "Select the document language from the spinner before scanning. Auto Detect works for most cases but manual selection gives better accuracy.",
                "Supports: Malayalam, Hindi, Tamil, Kannada, Telugu, Gujarati, Bengali, Marathi, Punjabi, Odia, Assamese, Urdu, and English"
        ));

        pages.add(new OnboardingPage(
                "🔊",
                "Read aloud after scanning",
                "Once text is recognized, tap Read Aloud to hear it spoken in the correct language. You can also save the audio as a WAV file.",
                null
        ));

        return pages;
    }

    private void setupDots(int count) {
        dotsLayout.removeAllViews();
        for (int i = 0; i < count; i++) {
            View dot = new View(this);
            int size = (int)(8 * getResources().getDisplayMetrics().density);
            int margin = (int)(4 * getResources().getDisplayMetrics().density);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(size, size);
            params.setMargins(margin, 0, margin, 0);
            dot.setLayoutParams(params);
            dot.setBackgroundResource(R.drawable.dot_inactive);
            dotsLayout.addView(dot);
        }
    }

    private void updateDots(int activeIndex) {
        for (int i = 0; i < dotsLayout.getChildCount(); i++) {
            dotsLayout.getChildAt(i).setBackgroundResource(
                    i == activeIndex ? R.drawable.dot_active : R.drawable.dot_inactive);
        }
    }

    // ── Inner data class ───────────────────────────────────────────────────────

    static class OnboardingPage {
        final String emoji;
        final String title;
        final String description;
        final String example; // nullable

        OnboardingPage(String emoji, String title, String description, String example) {
            this.emoji       = emoji;
            this.title       = title;
            this.description = description;
            this.example     = example;
        }
    }

    // ── RecyclerView Adapter for ViewPager2 ───────────────────────────────────

    static class OnboardingAdapter
            extends RecyclerView.Adapter<OnboardingAdapter.PageViewHolder> {

        private final List<OnboardingPage> pages;

        OnboardingAdapter(List<OnboardingPage> pages) { this.pages = pages; }

        @Override
        public PageViewHolder onCreateViewHolder(android.view.ViewGroup parent, int viewType) {
            View view = android.view.LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_onboarding_page, parent, false);
            return new PageViewHolder(view);
        }

        @Override
        public void onBindViewHolder(PageViewHolder holder, int position) {
            holder.bind(pages.get(position));
        }

        @Override public int getItemCount() { return pages.size(); }

        static class PageViewHolder extends RecyclerView.ViewHolder {
            final TextView emoji;
            final TextView title;
            final TextView description;
            final TextView example;

            PageViewHolder(View v) {
                super(v);
                emoji       = v.findViewById(R.id.onboardingEmoji);
                title       = v.findViewById(R.id.onboardingTitle);
                description = v.findViewById(R.id.onboardingDescription);
                example     = v.findViewById(R.id.onboardingExample);
            }

            void bind(OnboardingPage page) {
                emoji.setText(page.emoji);
                title.setText(page.title);
                description.setText(page.description);
                if (page.example != null && !page.example.isEmpty()) {
                    example.setText(page.example);
                    example.setVisibility(View.VISIBLE);
                } else {
                    example.setVisibility(View.GONE);
                }
            }
        }
    }
}
