package developer.Angel_eye;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

public class ImageShowFragment extends Fragment {

    private Button speakButton;
    private Button stopButton;
    private Button saveAudioButton;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_image_show, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        ImageView    imageView     = view.findViewById(R.id.imageView);
        TextView     textView      = view.findViewById(R.id.textView);
        TextView     pageIndicator = view.findViewById(R.id.pageIndicator);
        LinearLayout pageNavLayout = view.findViewById(R.id.pageNavLayout);
        Button       prevPageBtn   = view.findViewById(R.id.prevPageButton);
        Button       nextPageBtn   = view.findViewById(R.id.nextPageButton);
        speakButton                = view.findViewById(R.id.speakButton);
        stopButton                 = view.findViewById(R.id.stopButton);
        saveAudioButton            = view.findViewById(R.id.saveAudioButton);

        // ── Back navigation ────────────────────────────────────────────────────
        View backButton = view.findViewById(R.id.btnBackFromResult);
        if (backButton != null) {
            backButton.setOnClickListener(v -> {
                if (getActivity() != null) {
                    getActivity().getOnBackPressedDispatcher().onBackPressed();
                }
            });
        }

        // ── Image preview ──────────────────────────────────────────────────────
        boolean isMultiPage = MainActivity.pageTexts.size() > 1;
        if (!isMultiPage && MainActivity.imageIsLoad
                && MainActivity.imagePathInGallery != null
                && !MainActivity.imagePathInGallery.isEmpty()) {
            Bitmap bitmap = BitmapFactory.decodeFile(MainActivity.imagePathInGallery);
            if (bitmap != null) {
                imageView.setImageBitmap(bitmap);
                imageView.setVisibility(View.VISIBLE);
            } else {
                imageView.setVisibility(View.GONE);
            }
        } else if (isMultiPage) {
            imageView.setVisibility(View.GONE);
        }

        // ── Full merged text ───────────────────────────────────────────────────
        textView.setText(MainActivity.textOfImage != null
                && !MainActivity.textOfImage.isEmpty()
                ? MainActivity.textOfImage
                : "No text recognized.");

        // ── Page navigation ────────────────────────────────────────────────────
        if (isMultiPage) {
            pageNavLayout.setVisibility(View.VISIBLE);
            updatePageIndicator(pageIndicator);

            prevPageBtn.setOnClickListener(v -> {
                if (MainActivity.currentPageIndex > 0) {
                    MainActivity.currentPageIndex--;
                    updatePageIndicator(pageIndicator);
                }
            });

            nextPageBtn.setOnClickListener(v -> {
                if (MainActivity.currentPageIndex < MainActivity.pageTexts.size() - 1) {
                    MainActivity.currentPageIndex++;
                    updatePageIndicator(pageIndicator);
                }
            });
        } else {
            pageNavLayout.setVisibility(View.GONE);
        }

        // ── Read Aloud ─────────────────────────────────────────────────────────
        speakButton.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                String textToRead = getCurrentPageText(isMultiPage);
                ((MainActivity) getActivity())
                        .speakText(textToRead, MainActivity.currentLangCode);
                stopButton.setVisibility(View.VISIBLE);
            }
        });

        // ── Stop ───────────────────────────────────────────────────────────────
        stopButton.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).stopSpeaking();
            }
            stopButton.setVisibility(View.GONE);
        });

        // ── Save as WAV ────────────────────────────────────────────────────────
        saveAudioButton.setOnClickListener(v -> {
            if (!(getActivity() instanceof MainActivity)) return;

            String textToSave = getCurrentPageText(isMultiPage);
            if (textToSave.trim().isEmpty()) {
                Toast.makeText(getContext(), "No text to save", Toast.LENGTH_SHORT).show();
                return;
            }

            // Disable button and show progress while synthesizing
            saveAudioButton.setEnabled(false);
            saveAudioButton.setText("Saving...");

            ((MainActivity) getActivity()).saveTextToWav(
                    textToSave,
                    MainActivity.currentLangCode,
                    message -> {
                        // Runs on main thread (via runOnUiThread in MainActivity)
                        saveAudioButton.setEnabled(true);
                        saveAudioButton.setText("💾  Save as WAV");
                        Toast.makeText(getContext(), message, Toast.LENGTH_LONG).show();
                    });
        });
    }

    // ── Helpers ────────────────────────────────────────────────────────────────

    private String getCurrentPageText(boolean isMultiPage) {
        if (isMultiPage && !MainActivity.pageTexts.isEmpty()) {
            return MainActivity.pageTexts.get(MainActivity.currentPageIndex);
        }
        return MainActivity.textOfImage != null ? MainActivity.textOfImage : "";
    }

    private void updatePageIndicator(TextView indicator) {
        int total   = MainActivity.pageTexts.size();
        int current = MainActivity.currentPageIndex + 1;
        indicator.setText("Page " + current + " of " + total);
    }

    @Override
    public void onDestroyView() {
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).stopSpeaking();
        }
        super.onDestroyView();
    }
}
