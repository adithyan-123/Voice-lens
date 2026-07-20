package developer.Angel_eye;

import android.app.ProgressDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.graphics.pdf.PdfRenderer;
import android.net.Uri;
import android.os.AsyncTask;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.ParcelFileDescriptor;
import android.provider.MediaStore;
import android.provider.Settings;
import android.speech.tts.TextToSpeech;
import android.util.Log;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.exifinterface.media.ExifInterface;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentTransaction;

import com.google.android.material.bottomappbar.BottomAppBar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.appbar.MaterialToolbar;
import com.googlecode.tesseract.android.TessBaseAPI;

import org.opencv.android.OpenCVLoader;
import org.opencv.android.Utils;
import org.opencv.core.Core;
import org.opencv.core.CvType;
import org.opencv.core.Mat;
import org.opencv.core.MatOfPoint;
import org.opencv.core.MatOfPoint2f;
import org.opencv.core.Point;
import org.opencv.core.RotatedRect;
import org.opencv.core.Scalar;
import org.opencv.core.Size;
import org.opencv.imgproc.Imgproc;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MainActivity extends AppCompatActivity implements View.OnClickListener {

    // ── Views ─────────────────────────────────────────────────────────────────
    private MaterialButton    btnHeroScan;
    private MaterialCardView  actionGallery;
    private MaterialCardView  actionPdf;
    private MaterialCardView  actionMultiPage;
    private MaterialCardView  actionHistory;
    private BottomAppBar      bottomAppBar;
    private FloatingActionButton fabScan;

    private static final CharSequence[] selectOptions = {"Select photo", "Capture a photo", "Cancel"};
    private static String imageFullPath = "";
    private String DATA_PATH;

    public static boolean imageIsLoad   = false;
    public static String  imagePathInGallery = "";
    public static String  textOfImage   = "";
    public static List<String> pageTexts = new ArrayList<>();
    public static int currentPageIndex  = 0;

    private File cameraImageFile;

    // ── TTS ───────────────────────────────────────────────────────────────────
    private TextToSpeech tts;
    public static boolean ttsReady      = false;
    public static String  currentLangCode = "eng";

    // ── Language preference (saved in SharedPreferences by SettingsActivity) ──
    private static final String PREFS_NAME      = "picedd_prefs";
    private static final String KEY_LANG_CODE   = "selected_lang_code";
    private static final String KEY_AUTO_DETECT = "is_auto_detect";

    private String  selectedLangCode = "eng";
    private boolean isAutoDetect     = true;

    // ── Launchers ─────────────────────────────────────────────────────────────

    private final ActivityResultLauncher<Intent> imageLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() != RESULT_OK) return;
                try {
                    Intent data = result.getData();
                    if (data != null && data.getData() != null) {
                        imageFullPath = getRealPathFromUri(data.getData());
                    } else {
                        imageFullPath = cameraImageFile.getAbsolutePath();
                    }
                    imagePathInGallery = imageFullPath;
                    currentLangCode    = selectedLangCode;
                    new LoadImage(imageFullPath, selectedLangCode, isAutoDetect).execute();
                } catch (Exception e) {
                    e.printStackTrace();
                }
            });

    private final ActivityResultLauncher<Intent> multiImageLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() != RESULT_OK || result.getData() == null) return;
                Intent data = result.getData();
                List<Uri> uris = new ArrayList<>();
                if (data.getClipData() != null) {
                    for (int i = 0; i < data.getClipData().getItemCount(); i++)
                        uris.add(data.getClipData().getItemAt(i).getUri());
                } else if (data.getData() != null) {
                    uris.add(data.getData());
                }
                if (!uris.isEmpty()) {
                    currentLangCode = selectedLangCode;
                    new LoadMultipleImages(uris, selectedLangCode, isAutoDetect).execute();
                }
            });

    private final ActivityResultLauncher<Intent> pdfLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() != RESULT_OK || result.getData() == null) return;
                Uri pdfUri = result.getData().getData();
                if (pdfUri != null) {
                    currentLangCode = selectedLangCode;
                    new LoadPdf(pdfUri, selectedLangCode, isAutoDetect).execute();
                }
            });

    // ── onCreate ──────────────────────────────────────────────────────────────

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Show onboarding on first ever launch only
//        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
//        boolean onboardingDone = prefs.getBoolean("onboarding_done", false);
//        if (!onboardingDone) {
//            startActivity(new Intent(this, OnboardingActivity.class));
//            finish();
//            return;
//        }
        SharedPreferences prefs = getSharedPreferences("angel_eye_prefs", MODE_PRIVATE);
        if (!prefs.getBoolean("onboarding_done", false)) {
            startActivity(new Intent(this, OnboardingActivity.class));
            finish();
            return;
        }

        setContentView(R.layout.activity_main); // ← only once

        // OpenCV
        if (!OpenCVLoader.initLocal()) {
            Log.e("OpenCV", "Init failed");
        } else {
            Log.d("OpenCV", "Init success");
        }

        DATA_PATH = getFilesDir() + "/";
        copyTessDataIfNeeded();

        // Bind views
        btnHeroScan     = findViewById(R.id.btnHeroScan);
        actionGallery   = findViewById(R.id.actionGallery);
        actionPdf       = findViewById(R.id.actionPdf);
        actionMultiPage = findViewById(R.id.actionMultiPage);
        actionHistory   = findViewById(R.id.actionHistory);
        bottomAppBar    = findViewById(R.id.bottomAppBar);
        fabScan         = findViewById(R.id.fabScan);

        btnHeroScan.setOnClickListener(this);
        actionGallery.setOnClickListener(this);
        actionPdf.setOnClickListener(this);
        actionMultiPage.setOnClickListener(this);
        actionHistory.setOnClickListener(this);
        fabScan.setOnClickListener(this);

        // Toolbar — title comes from the TextView in the layout, no CollapsingToolbar
        MaterialToolbar tool = findViewById(R.id.toolbar);
        setSupportActionBar(tool);

        // Storage permission (Android 11+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (!Environment.isExternalStorageManager()) {
                startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
            }
        }

        // Load language saved in Settings (or detect device language on first run)
        loadLanguagePreference();

        // Hide frameLayout when back stack is empty
        getSupportFragmentManager().addOnBackStackChangedListener(() -> {
            View container = findViewById(R.id.frameLayout);
            if (container != null && getSupportFragmentManager().getBackStackEntryCount() == 0) {
                container.setVisibility(View.GONE);
            }
        });

        // Initialize TTS
        initTts();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Re-read language in case user changed it in Settings
        loadLanguagePreference();
    }

    // ── Language preference ────────────────────────────────────────────────────

    /**
     * Loads the saved language from SharedPreferences.
     * On first run (no saved preference), detects the device language automatically.
     */
    private void loadLanguagePreference() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);

        // Check if a language has ever been saved
        boolean hasLanguageSaved = prefs.contains(KEY_LANG_CODE);

        if (!hasLanguageSaved) {
            // First run — detect device language and save it
            String detectedLang = detectDeviceLanguage();
            prefs.edit()
                    .putString(KEY_LANG_CODE, detectedLang)
                    .putBoolean(KEY_AUTO_DETECT, "eng".equals(detectedLang)) // auto if device is English/unsupported
                    .apply();
            selectedLangCode = detectedLang;
            isAutoDetect     = "eng".equals(detectedLang);
            Log.d("DEVICE_LANG", "First run — detected language: " + detectedLang);
        } else {
            selectedLangCode = prefs.getString(KEY_LANG_CODE, "eng");
            isAutoDetect     = prefs.getBoolean(KEY_AUTO_DETECT, true);
        }

        Log.d("LANG_PREF", "Language: " + selectedLangCode + " | autoDetect: " + isAutoDetect);
    }

    /**
     * Maps the device system language (ISO 639-1) to a Tesseract language code.
     * Falls back to "eng" for unsupported languages.
     */
    private String detectDeviceLanguage() {
        String lang = Locale.getDefault().getLanguage();
        Log.d("DEVICE_LANG", "System locale: " + lang);
        switch (lang) {
            case "ml": return "mal";
            case "hi": return "hin";
            case "ta": return "tam";
            case "kn": return "kan";
            case "te": return "tel";
            case "mr": return "mar";
            case "bn": return "ben";
            case "gu": return "guj";
            case "pa": return "pan";
            case "or": return "ori";
            case "as": return "asm";
            case "ur": return "urd";
            default:   return "eng";
        }
    }

    // ── onClick ───────────────────────────────────────────────────────────────

    @Override
    public void onClick(View v) {
        if      (v == btnHeroScan || v == fabScan) showSelectOptions();
        else if (v == actionGallery)               selectPhotoFromGallery();
        else if (v == actionMultiPage)             selectMultipleImages();
        else if (v == actionPdf)                   selectPdfFile();
        else if (v == actionHistory)
            Toast.makeText(this, "History — coming soon", Toast.LENGTH_SHORT).show();
    }

    private void showSelectOptions() {
        new AlertDialog.Builder(this)
                .setItems(selectOptions, (dialog, position) -> {
                    switch (position) {
                        case 0: selectPhotoFromGallery(); break;
                        case 1: capturePhoto();           break;
                        default: dialog.dismiss();
                    }
                }).create().show();
    }

    private void selectPhotoFromGallery() {
        imageLauncher.launch(new Intent(Intent.ACTION_PICK,
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI));
    }

    private void capturePhoto() {
        cameraImageFile = new File(getCacheDir(), "camera_capture.jpg");
        Uri photoUri = androidx.core.content.FileProvider.getUriForFile(this,
                getPackageName() + ".fileprovider", cameraImageFile);
        Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        intent.putExtra(MediaStore.EXTRA_OUTPUT, photoUri);
        imageLauncher.launch(intent);
    }

    private void selectMultipleImages() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("image/*");
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        multiImageLauncher.launch(Intent.createChooser(intent, "Select Images"));
    }

    private void selectPdfFile() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("application/pdf");
        pdfLauncher.launch(Intent.createChooser(intent, "Select PDF"));
    }

    // ── Path helpers ──────────────────────────────────────────────────────────

    private String getRealPathFromUri(Uri uri) {
        String[] proj = {MediaStore.Images.Media.DATA};
        try (Cursor cursor = getContentResolver().query(uri, proj, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int col = cursor.getColumnIndex(MediaStore.Images.Media.DATA);
                if (col >= 0) {
                    String path = cursor.getString(col);
                    if (path != null) return path;
                }
            }
        } catch (Exception e) {
            Log.w("PATH", "MediaStore query failed");
        }
        return copyUriToCache(uri);
    }

    private String copyUriToCache(Uri uri) {
        try {
            File temp = new File(getCacheDir(), "img_" + System.currentTimeMillis() + ".jpg");
            try (InputStream in  = getContentResolver().openInputStream(uri);
                 FileOutputStream out = new FileOutputStream(temp)) {
                byte[] buf = new byte[4096]; int len;
                while (in != null && (len = in.read(buf)) > 0) out.write(buf, 0, len);
            }
            return temp.getAbsolutePath();
        } catch (IOException e) {
            Log.e("COPY_URI", "Failed", e);
            return "";
        }
    }

    private void changeFragment(Fragment fragment) {
        View container = findViewById(R.id.frameLayout);
        if (container != null) container.setVisibility(View.VISIBLE);
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.frameLayout, fragment, "fragment")
                .setTransitionStyle(FragmentTransaction.TRANSIT_FRAGMENT_FADE)
                .addToBackStack("fragment")
                .commit();
    }

    // ══════════════════════════════════════════════════════════════════════════
    // OCR PIPELINE
    // ══════════════════════════════════════════════════════════════════════════

    private String ocrBitmap(Bitmap bitmap, String langCode, boolean autoDetect) {
        if (bitmap == null || bitmap.isRecycled()) return "";

        Bitmap processed = preprocessBitmap(bitmap);
        if (processed == null) return "";

        String text = "";
        TessBaseAPI tess = null;

        try {
            if (autoDetect) {
                // Indian scripts first — avoids misreading stylized Indian fonts as Latin
                tess = new TessBaseAPI();
                tess.init(DATA_PATH, "kan+tam+mal+mar+hin+ben+pan+tel+guj+asm+ori+urd");
                tess.setPageSegMode(TessBaseAPI.PageSegMode.PSM_SINGLE_BLOCK);
                tess.setImage(processed);
                text = tess.getUTF8Text();
                tess.recycle();
                tess = null;

                boolean hasIndianScript = text != null
                        && !text.trim().matches("[\\x00-\\x7F]*");

                if (!hasIndianScript || (text != null && text.trim().isEmpty())) {
                    tess = new TessBaseAPI();
                    tess.init(DATA_PATH, "eng");
                    tess.setPageSegMode(TessBaseAPI.PageSegMode.PSM_SINGLE_BLOCK);
                    tess.setImage(processed);
                    text = tess.getUTF8Text();
                    tess.recycle();
                    tess = null;
                }
            } else {
                tess = new TessBaseAPI();
                tess.init(DATA_PATH, langCode);
                if ("urd".equals(langCode)) {
                    tess.setPageSegMode(TessBaseAPI.PageSegMode.PSM_SINGLE_BLOCK);
                    tess.setVariable("preserve_interword_spaces", "1");
                } else {
                    tess.setPageSegMode(TessBaseAPI.PageSegMode.PSM_SINGLE_BLOCK);
                }
                tess.setImage(processed);
                text = tess.getUTF8Text();
                tess.recycle();
                tess = null;
            }
        } catch (Exception e) {
            Log.e("OCR", "Tesseract crashed: " + e.getMessage(), e);
            text = "";
        } finally {
            if (tess != null) { try { tess.recycle(); } catch (Exception ignored) {} }
        }

        return cleanOcrOutput(text != null ? text.trim() : "", langCode);
    }

    // ── Image processing ──────────────────────────────────────────────────────

    private Bitmap correctPerspective(Bitmap src) {
        if (src == null || src.isRecycled()) return src;
        Mat mat = new Mat();
        Utils.bitmapToMat(src, mat);
        Mat gray = new Mat();
        Imgproc.cvtColor(mat, gray, Imgproc.COLOR_BGR2GRAY);
        Mat blurred = new Mat();
        Imgproc.GaussianBlur(gray, blurred, new Size(5, 5), 0);
        gray.release();
        Mat edges = new Mat();
        Imgproc.Canny(blurred, edges, 75, 200);
        blurred.release();
        Mat dilated = new Mat();
        Mat kernel = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, new Size(3, 3));
        Imgproc.dilate(edges, dilated, kernel);
        edges.release();
        List<MatOfPoint> contours = new ArrayList<>();
        Mat hierarchy = new Mat();
        Imgproc.findContours(dilated, contours, hierarchy,
                Imgproc.RETR_EXTERNAL, Imgproc.CHAIN_APPROX_SIMPLE);
        dilated.release(); hierarchy.release();
        if (contours.isEmpty()) { mat.release(); return src; }
        double maxArea = 0; MatOfPoint largest = null;
        for (MatOfPoint c : contours) {
            double a = Imgproc.contourArea(c);
            if (a > maxArea) { maxArea = a; largest = c; }
        }
        double imageArea = mat.cols() * mat.rows();
        if (largest == null || maxArea < imageArea * 0.2) { mat.release(); return src; }
        MatOfPoint2f c2f = new MatOfPoint2f(largest.toArray());
        MatOfPoint2f approx = new MatOfPoint2f();
        Imgproc.approxPolyDP(c2f, approx, 0.02 * Imgproc.arcLength(c2f, true), true);
        c2f.release();
        if (approx.rows() != 4) { approx.release(); mat.release(); return src; }
        Point[] pts = sortCorners(approx.toArray()); approx.release();
        double maxW = Math.max(distance(pts[0], pts[1]), distance(pts[3], pts[2]));
        double maxH = Math.max(distance(pts[0], pts[3]), distance(pts[1], pts[2]));
        MatOfPoint2f srcPts = new MatOfPoint2f(pts[0], pts[1], pts[2], pts[3]);
        MatOfPoint2f dstPts = new MatOfPoint2f(
                new Point(0,0), new Point(maxW-1,0),
                new Point(maxW-1,maxH-1), new Point(0,maxH-1));
        Mat transform = Imgproc.getPerspectiveTransform(srcPts, dstPts);
        Mat warped = new Mat();
        Imgproc.warpPerspective(mat, warped, transform, new Size(maxW, maxH), Imgproc.INTER_CUBIC);
        mat.release(); transform.release(); srcPts.release(); dstPts.release();
        Bitmap result = Bitmap.createBitmap(warped.cols(), warped.rows(), Bitmap.Config.ARGB_8888);
        Utils.matToBitmap(warped, result); warped.release();
        return result;
    }

    private Point[] sortCorners(Point[] pts) {
        Point tl = pts[0], tr = pts[0], br = pts[0], bl = pts[0];
        double minSum = Double.MAX_VALUE, maxSum = -Double.MAX_VALUE;
        double minDiff = Double.MAX_VALUE, maxDiff = -Double.MAX_VALUE;
        for (Point p : pts) {
            double s = p.x + p.y, d = p.y - p.x;
            if (s < minSum)  { minSum  = s; tl = p; }
            if (s > maxSum)  { maxSum  = s; br = p; }
            if (d < minDiff) { minDiff = d; tr = p; }
            if (d > maxDiff) { maxDiff = d; bl = p; }
        }
        return new Point[]{tl, tr, br, bl};
    }

    private double distance(Point a, Point b) {
        double dx = a.x-b.x, dy = a.y-b.y;
        return Math.sqrt(dx*dx + dy*dy);
    }

    private Bitmap cropShadowedTop(Bitmap src) {
        if (src == null || src.isRecycled()) return src;
        Mat mat = new Mat(); Utils.bitmapToMat(src, mat);
        Mat gray = new Mat(); Imgproc.cvtColor(mat, gray, Imgproc.COLOR_BGR2GRAY);
        int h = gray.rows(), w = gray.cols(), startRow = 0;
        for (int y = 0; y < h/3; y++) {
            Mat row = gray.row(y);
            if (Core.mean(row).val[0] > 180) { startRow = y; row.release(); break; }
            row.release();
        }
        gray.release();
        if (startRow > 10) {
            Mat cropped = mat.submat(startRow, h, 0, w);
            Bitmap result = Bitmap.createBitmap(cropped.cols(), cropped.rows(), Bitmap.Config.ARGB_8888);
            Utils.matToBitmap(cropped, result); mat.release(); return result;
        }
        mat.release(); return src;
    }

    private Bitmap autoRotate180(Bitmap src) {
        if (src == null || src.isRecycled()) return src;
        Mat mat = new Mat(); Utils.bitmapToMat(src, mat);
        Mat gray = new Mat(); Imgproc.cvtColor(mat, gray, Imgproc.COLOR_BGR2GRAY);
        Mat binary = new Mat();
        Imgproc.threshold(gray, binary, 0, 255, Imgproc.THRESH_BINARY_INV + Imgproc.THRESH_OTSU);
        gray.release();
        int mid = binary.rows()/2;
        double top    = Core.countNonZero(binary.submat(0, mid, 0, binary.cols()));
        double bottom = Core.countNonZero(binary.submat(mid, binary.rows(), 0, binary.cols()));
        binary.release(); mat.release();
        if (bottom > top * 1.4) {
            Matrix mtx = new Matrix(); mtx.preRotate(180);
            return Bitmap.createBitmap(src, 0, 0, src.getWidth(), src.getHeight(), mtx, false);
        }
        return src;
    }

    private Bitmap deskewBitmap(Bitmap src) {
        if (src == null || src.isRecycled()) return src;
        Mat mat = new Mat(); Utils.bitmapToMat(src, mat);
        Mat gray = new Mat(); Imgproc.cvtColor(mat, gray, Imgproc.COLOR_BGR2GRAY);
        Mat binary = new Mat();
        Imgproc.threshold(gray, binary, 0, 255, Imgproc.THRESH_BINARY_INV + Imgproc.THRESH_OTSU);
        gray.release();
        Mat points = new Mat(); Core.findNonZero(binary, points); binary.release();
        if (points.empty() || points.rows() < 200) { points.release(); mat.release(); return src; }
        MatOfPoint2f p2f = new MatOfPoint2f(); points.convertTo(p2f, CvType.CV_32FC2); points.release();
        RotatedRect rect = Imgproc.minAreaRect(p2f); p2f.release();
        double angle = rect.angle;
        if (angle < -45.0) angle += 90.0;
        if (Math.abs(angle) < 0.5 || Math.abs(angle) > 45.0) { mat.release(); return src; }
        Point center = new Point(mat.cols()/2.0, mat.rows()/2.0);
        Mat rotMat = Imgproc.getRotationMatrix2D(center, angle, 1.0);
        Mat deskewed = new Mat();
        Imgproc.warpAffine(mat, deskewed, rotMat, mat.size(),
                Imgproc.INTER_CUBIC, Core.BORDER_REPLICATE, new Scalar(255,255,255));
        mat.release(); rotMat.release();
        Bitmap result = Bitmap.createBitmap(deskewed.cols(), deskewed.rows(), Bitmap.Config.ARGB_8888);
        Utils.matToBitmap(deskewed, result); deskewed.release();
        return result;
    }

    private Bitmap preprocessBitmap(Bitmap src) {
        if (src == null || src.isRecycled()) return null;
        Mat mat = new Mat(); Utils.bitmapToMat(src, mat);
        if (mat.empty()) return src;
        Mat gray = new Mat(); Imgproc.cvtColor(mat, gray, Imgproc.COLOR_BGR2GRAY); mat.release();
        if (gray.empty()) return src;
        int minDim = 1800;
        if (gray.width() < minDim || gray.height() < minDim) {
            double scale = (double) minDim / Math.max(gray.width(), gray.height());
            Mat up = new Mat(); Imgproc.resize(gray, up, new Size(), scale, scale, Imgproc.INTER_CUBIC);
            gray.release(); gray = up;
        }
        if (gray.empty()) return src;
        Mat gf = new Mat(); gray.convertTo(gf, CvType.CV_32F); gray.release();
        Mat dil = new Mat();
        Imgproc.dilate(gf, dil, Imgproc.getStructuringElement(Imgproc.MORPH_RECT, new Size(15,15)));
        Mat bg = new Mat(); Imgproc.GaussianBlur(dil, bg, new Size(21,21), 0); dil.release();
        Mat norm = new Mat(); Core.divide(gf, bg, norm, 255.0); gf.release(); bg.release();
        Mat g8 = new Mat(); norm.convertTo(g8, CvType.CV_8U); norm.release();
        if (g8.empty()) return src;
        Mat den = new Mat(); Imgproc.GaussianBlur(g8, den, new Size(3,3), 0); g8.release();
        if (den.empty()) return src;
        Mat bl = new Mat(), sh = new Mat();
        Imgproc.GaussianBlur(den, bl, new Size(0,0), 3);
        Core.addWeighted(den, 1.5, bl, -0.5, 0, sh); bl.release(); den.release();
        if (sh.empty()) return src;
        Mat bin = new Mat();
        Imgproc.adaptiveThreshold(sh, bin, 255, Imgproc.ADAPTIVE_THRESH_GAUSSIAN_C,
                Imgproc.THRESH_BINARY, 31, 10); sh.release();
        if (bin.empty()) return src;
        Mat cl = new Mat();
        Imgproc.morphologyEx(bin, cl, Imgproc.MORPH_OPEN,
                Imgproc.getStructuringElement(Imgproc.MORPH_RECT, new Size(2,2))); bin.release();
        Bitmap result = Bitmap.createBitmap(cl.cols(), cl.rows(), Bitmap.Config.ARGB_8888);
        Utils.matToBitmap(cl, result); cl.release();
        return result;
    }

    private String cleanOcrOutput(String text, String langCode) {
        if (text == null || text.isEmpty()) return "";
        String[] lines = text.split("\n");
        StringBuilder sb = new StringBuilder();
        for (String line : lines) {
            String t = line.trim();
            if (t.isEmpty() || t.length() < 2) continue;
            if (t.matches("[\\[\\]\\*\\|£€@#%^&+=~`<>{}\\s\\d.,;:!?'\"\\-_/\\\\]{1,15}")) continue;
            int sc = 0, nc = 0, lc = 0;
            for (char c : t.toCharArray()) {
                if ((c>='\u0900'&&c<='\u097F')||(c>='\u0980'&&c<='\u09FF')||
                        (c>='\u0A00'&&c<='\u0A7F')||(c>='\u0A80'&&c<='\u0AFF')||
                        (c>='\u0B00'&&c<='\u0B7F')||(c>='\u0B80'&&c<='\u0BFF')||
                        (c>='\u0C00'&&c<='\u0C7F')||(c>='\u0C80'&&c<='\u0CFF')||
                        (c>='\u0D00'&&c<='\u0D7F')||(c>='\u0600'&&c<='\u06FF')) sc++;
                else if ((c>='A'&&c<='Z')||(c>='a'&&c<='z')) lc++;
                else if ("[]|*\"'\\£€@#{}~`^<>".indexOf(c)>=0) nc++;
            }
            boolean indian = sc > lc, latin = lc > sc;
            if (!indian && sc == 0 && lc > 0) {
                String[] w = t.split("\\s+"); int rw = 0;
                for (String ww : w) if (ww.matches("[a-zA-Z]{2,}")) rw++;
                if (w.length > 0 && rw < w.length / 2.0) continue;
            }
            if (indian && nc > sc && sc < 3) continue;
            if (latin  && nc > lc && lc < 3) continue;
            if (indian) {
                String[] w = t.split("\\s+"); int sw = 0;
                for (String ww : w) if (ww.length() <= 2) sw++;
                if (w.length > 2 && sw > w.length / 2) continue;
            }
            t = t.replaceAll("^[\\[\\]\\*\\|\"'.>_\\s]+", "");
            t = t.replaceAll("[\\[\\]\\*\\|\"'._\\s]+$", "");
            if (t.isEmpty() || t.length() < 2) continue;
            sb.append(t).append("\n");
        }
        return sb.toString().replaceAll("\n{3,}", "\n\n").replace("\u0000","")
                .replaceAll("(?<=[a-z])\\|(?=[a-z])","l").trim();
    }

    // ── Bitmap loading ────────────────────────────────────────────────────────

    private Bitmap loadAndRotateBitmap(String imagePath) {
        BitmapFactory.Options so = new BitmapFactory.Options();
        so.inJustDecodeBounds = true; BitmapFactory.decodeFile(imagePath, so);
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = (so.outWidth>3000||so.outHeight>3000) ? 2 : 1;
        Bitmap bmp = BitmapFactory.decodeFile(imagePath, opts);
        if (bmp == null) return null;
        bmp = bmp.copy(Bitmap.Config.ARGB_8888, true);
        try {
            ExifInterface exif = new ExifInterface(imagePath);
            int ori = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            int rot = 0;
            switch (ori) {
                case ExifInterface.ORIENTATION_ROTATE_90:  rot=90;  break;
                case ExifInterface.ORIENTATION_ROTATE_180: rot=180; break;
                case ExifInterface.ORIENTATION_ROTATE_270: rot=270; break;
            }
            if (rot != 0) {
                Matrix m = new Matrix(); m.preRotate(rot);
                bmp = Bitmap.createBitmap(bmp,0,0,bmp.getWidth(),bmp.getHeight(),m,false);
                bmp = bmp.copy(Bitmap.Config.ARGB_8888, true);
            }
        } catch (IOException e) { e.printStackTrace(); }
        return bmp;
    }

    // ── AsyncTask: Single Image ───────────────────────────────────────────────

    public class LoadImage extends AsyncTask<String, Boolean, Void> {
        private ProgressDialog pd;
        private final String imagePath, langCode;
        private final boolean autoDetect;
        LoadImage(String p, String l, boolean a) { imagePath=p; langCode=l; autoDetect=a; }
        @Override protected void onPreExecute() {
            pd = new ProgressDialog(MainActivity.this);
            pd.setMessage("Recognizing text..."); pd.setIndeterminate(true);
            pd.setCancelable(false); pd.show();
        }
        @Override protected Void doInBackground(String... p) {
            Bitmap bmp = loadAndRotateBitmap(imagePath);
            String text = ocrBitmap(bmp, langCode, autoDetect);
            pageTexts = new ArrayList<>(); pageTexts.add(text);
            currentPageIndex = 0; textOfImage = text; imageIsLoad = true;
            return null;
        }
        @Override protected void onPostExecute(Void v) { pd.dismiss(); changeFragment(new ImageShowFragment()); }
    }

    // ── AsyncTask: Multiple Images ────────────────────────────────────────────

    public class LoadMultipleImages extends AsyncTask<Void, String, Void> {
        private ProgressDialog pd;
        private final List<Uri> uris;
        private final String langCode;
        private final boolean autoDetect;
        LoadMultipleImages(List<Uri> u, String l, boolean a) { uris=u; langCode=l; autoDetect=a; }
        @Override protected void onPreExecute() {
            pd = new ProgressDialog(MainActivity.this);
            pd.setMessage("Processing page 1 of "+uris.size()+"...");
            pd.setIndeterminate(false); pd.setProgressStyle(ProgressDialog.STYLE_HORIZONTAL);
            pd.setMax(uris.size()); pd.setCancelable(false); pd.show();
        }
        @Override protected void onProgressUpdate(String... v) {
            pd.setMessage(v[0]); pd.setProgress(Integer.parseInt(v[1]));
        }
        @Override protected Void doInBackground(Void... p) {
            List<String> res = new ArrayList<>();
            for (int i=0; i<uris.size(); i++) {
                publishProgress("Processing page "+(i+1)+" of "+uris.size()+"...", String.valueOf(i+1));
                Bitmap bmp = loadAndRotateBitmap(getRealPathFromUri(uris.get(i)));
                String text = ocrBitmap(bmp, langCode, autoDetect);
                res.add(text.isEmpty() ? "(No text found on this page)" : text);
            }
            pageTexts=res; currentPageIndex=0; textOfImage=buildMergedText(res); imageIsLoad=true;
            return null;
        }
        @Override protected void onPostExecute(Void v) { pd.dismiss(); changeFragment(new ImageShowFragment()); }
    }

    // ── AsyncTask: PDF ────────────────────────────────────────────────────────

    public class LoadPdf extends AsyncTask<Void, String, Void> {
        private ProgressDialog pd;
        private final Uri pdfUri;
        private final String langCode;
        private final boolean autoDetect;
        LoadPdf(Uri u, String l, boolean a) { pdfUri=u; langCode=l; autoDetect=a; }
        @Override protected void onPreExecute() {
            pd = new ProgressDialog(MainActivity.this);
            pd.setMessage("Opening PDF..."); pd.setIndeterminate(true); pd.setCancelable(false); pd.show();
        }
        @Override protected void onProgressUpdate(String... v) {
            pd.setIndeterminate(false); pd.setProgressStyle(ProgressDialog.STYLE_HORIZONTAL);
            pd.setMessage(v[0]);
            if (v.length>2) { pd.setMax(Integer.parseInt(v[2])); pd.setProgress(Integer.parseInt(v[1])); }
        }
        @Override protected Void doInBackground(Void... p) {
            List<String> res = new ArrayList<>();
            try {
                ParcelFileDescriptor pfd = getContentResolver().openFileDescriptor(pdfUri, "r");
                if (pfd==null) return null;
                PdfRenderer renderer = new PdfRenderer(pfd);
                int n = renderer.getPageCount();
                for (int i=0; i<n; i++) {
                    publishProgress("Processing page "+(i+1)+" of "+n+"...", String.valueOf(i+1), String.valueOf(n));
                    PdfRenderer.Page page = renderer.openPage(i);
                    Bitmap bmp = Bitmap.createBitmap(page.getWidth()*3, page.getHeight()*3, Bitmap.Config.ARGB_8888);
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY); page.close();
                    String text = ocrBitmap(bmp, langCode, autoDetect);
                    res.add(text.isEmpty()?"(No text found on this page)":text); bmp.recycle();
                }
                renderer.close(); pfd.close();
            } catch (IOException e) { Log.e("PDF_OCR","Failed",e); res.add("Error: "+e.getMessage()); }
            pageTexts=res; currentPageIndex=0; textOfImage=buildMergedText(res); imageIsLoad=true;
            return null;
        }
        @Override protected void onPostExecute(Void v) { pd.dismiss(); changeFragment(new ImageShowFragment()); }
    }

    private String buildMergedText(List<String> pages) {
        StringBuilder sb = new StringBuilder();
        for (int i=0; i<pages.size(); i++) {
            if (i>0) sb.append("\n\n─────── Page ").append(i+1).append(" ───────\n\n");
            sb.append(pages.get(i));
        }
        return sb.toString();
    }

    // ── TTS ───────────────────────────────────────────────────────────────────

    /**
     * Initializes TTS. Called directly from onCreate — no launcher needed.
     * Tries Google TTS engine first, falls back to device default if unavailable.
     */
    private void initTts() {
        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                // Set TTS to device language automatically
                Locale deviceLocale = Locale.getDefault();
                int result = tts.setLanguage(deviceLocale);
                if (result == TextToSpeech.LANG_MISSING_DATA
                        || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                    Log.w("TTS", deviceLocale.getDisplayLanguage() + " not available, using English");
                    tts.setLanguage(Locale.ENGLISH);
                } else {
                    Log.d("TTS", "Language set to: " + deviceLocale.getDisplayLanguage());
                }
                ttsReady = true;
                Log.d("TTS", "Ready. Engine: " + tts.getDefaultEngine());
            } else {
                ttsReady = false;
                Log.e("TTS", "Init failed with status: " + status + " — retrying with default engine");
                retryTtsWithDefaultEngine();
            }
        }, "com.google.android.tts"); // prefer Google TTS
    }

    /**
     * Fallback TTS init using whatever engine is installed on the device.
     * Called if Google TTS is not available.
     */
    private void retryTtsWithDefaultEngine() {
        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                tts.setLanguage(Locale.ENGLISH);
                ttsReady = true;
                Log.d("TTS", "Ready with default engine: " + tts.getDefaultEngine());
            } else {
                ttsReady = false;
                Log.e("TTS", "Default engine also failed. TTS unavailable.");
            }
        }); // no engine specified = device default
    }

    public void speakText(String text, String langCode) {
        if (tts == null) {
            Toast.makeText(this, "TTS initializing, please try again", Toast.LENGTH_SHORT).show();
            initTts();
            return;
        }
        if (!ttsReady) {
            Toast.makeText(this, "TTS not ready yet, please wait", Toast.LENGTH_SHORT).show();
            return;
        }
        if (text == null || text.trim().isEmpty()) {
            Toast.makeText(this, "Nothing to read", Toast.LENGTH_SHORT).show();
            return;
        }
        Locale locale = getLocaleForLangCode(langCode);
        int result = tts.setLanguage(locale);
        if (result == TextToSpeech.LANG_MISSING_DATA) {
            new AlertDialog.Builder(this)
                    .setTitle("Voice not installed")
                    .setMessage("Download the " + locale.getDisplayLanguage() + " voice pack?")
                    .setPositiveButton("Download", (d,w) ->
                            startActivity(new Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)))
                    .setNegativeButton("Read in English", (d,w) -> {
                        tts.setLanguage(Locale.ENGLISH);
                        tts.speak(text, TextToSpeech.QUEUE_FLUSH, new Bundle(), "tts");
                    }).show();
            return;
        }
        if (result == TextToSpeech.LANG_NOT_SUPPORTED) tts.setLanguage(Locale.ENGLISH);
        android.os.Bundle params = new android.os.Bundle();
        params.putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f);
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, params, "picedd_tts");
    }

    public void stopSpeaking() {
        if (tts != null && tts.isSpeaking()) tts.stop();
    }

    public void saveTextToWav(String text, String langCode, OnSaveCallback onDone) {
        if (tts == null || !ttsReady) { onDone.onResult("TTS not ready"); return; }
        if (text == null || text.trim().isEmpty()) { onDone.onResult("No text to save"); return; }
        Locale locale = getLocaleForLangCode(langCode);
        int r = tts.setLanguage(locale);
        if (r == TextToSpeech.LANG_NOT_SUPPORTED || r == TextToSpeech.LANG_MISSING_DATA)
            tts.setLanguage(Locale.ENGLISH);
        String fileName = "picedd_audio_" + System.currentTimeMillis() + ".wav";
        File cacheFile = new File(getCacheDir(), fileName);
        android.os.Bundle params = new android.os.Bundle();
        params.putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, "save_wav");
        if (tts.synthesizeToFile(text, params, cacheFile, "save_wav") == TextToSpeech.ERROR) {
            runOnUiThread(() -> onDone.onResult("Failed to start synthesis")); return;
        }
        tts.setOnUtteranceProgressListener(new android.speech.tts.UtteranceProgressListener() {
            @Override public void onStart(String id) {}
            @Override public void onDone(String id) {
                if (!"save_wav".equals(id)) return;
                try {
                    copyToPublicDownloads(cacheFile, fileName); cacheFile.delete();
                    runOnUiThread(() -> onDone.onResult("✓ Saved to Downloads\nFile: " + fileName));
                } catch (IOException e) {
                    runOnUiThread(() -> onDone.onResult("Error: " + e.getMessage()));
                }
            }
            @Override public void onError(String id) {
                cacheFile.delete();
                runOnUiThread(() -> onDone.onResult("Error during synthesis"));
            }
        });
    }

    private String copyToPublicDownloads(File src, String fileName) throws IOException {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            android.content.ContentValues cv = new android.content.ContentValues();
            cv.put(MediaStore.Downloads.DISPLAY_NAME, fileName);
            cv.put(MediaStore.Downloads.MIME_TYPE, "audio/wav");
            cv.put(MediaStore.Downloads.IS_PENDING, 1);
            Uri col = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY);
            Uri fileUri = getContentResolver().insert(col, cv);
            if (fileUri == null) throw new IOException("MediaStore insert failed");
            try (InputStream in = new java.io.FileInputStream(src);
                 java.io.OutputStream out = getContentResolver().openOutputStream(fileUri)) {
                if (out==null) throw new IOException("Cannot open stream");
                byte[] buf=new byte[8192]; int len;
                while ((len=in.read(buf))>0) out.write(buf,0,len);
            }
            cv.clear(); cv.put(MediaStore.Downloads.IS_PENDING, 0);
            getContentResolver().update(fileUri, cv, null, null);
            return fileUri.toString();
        } else {
            File dest = new File(Environment.getExternalStoragePublicDirectory(
                    Environment.DIRECTORY_DOWNLOADS), fileName);
            try (InputStream in=new java.io.FileInputStream(src);
                 java.io.OutputStream out=new java.io.FileOutputStream(dest)) {
                byte[] buf=new byte[8192]; int len;
                while ((len=in.read(buf))>0) out.write(buf,0,len);
            }
            sendBroadcast(new Intent(Intent.ACTION_MEDIA_SCANNER_SCAN_FILE, Uri.fromFile(dest)));
            return dest.getAbsolutePath();
        }
    }

    private Locale getLocaleForLangCode(String langCode) {
        if (langCode == null) return Locale.ENGLISH;
        switch (langCode) {
            case "hin": return new Locale("hi","IN");
            case "kan": return new Locale("kn","IN");
            case "tam": return new Locale("ta","IN");
            case "mal": return new Locale("ml","IN");
            case "mar": return new Locale("mr","IN");
            case "ben": return new Locale("bn","IN");
            case "tel": return new Locale("te","IN");
            case "guj": return new Locale("gu","IN");
            case "pan": return new Locale("pa","IN");
            case "asm": return new Locale("as","IN");
            case "ori": return new Locale("or","IN");
            case "urd": return new Locale("ur","IN");
            default:    return Locale.ENGLISH;
        }
    }

    @Override protected void onDestroy() {
        if (tts!=null) { tts.stop(); tts.shutdown(); tts=null; ttsReady=false; }
        super.onDestroy();
    }

    @Override public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_home, menu);
        return true;
    }

    @Override public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == R.id.action_settings) {
            startActivity(new Intent(this, SettingsActivity.class));
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void copyTessDataIfNeeded() {
        String dir = getFilesDir() + "/tessdata/";
        new File(dir).mkdirs();
        for (String lang : new String[]{"eng","kan","tam","mal","mar","guj","ben","hin","pan","tel","asm","ori","urd"}) {
            File out = new File(dir + lang + ".traineddata");
            if (!out.exists()) {
                try (InputStream in=getAssets().open("tessdata/"+lang+".traineddata");
                     FileOutputStream fos=new FileOutputStream(out)) {
                    byte[] buf=new byte[4096]; int len;
                    while ((len=in.read(buf))>0) fos.write(buf,0,len);
                } catch (IOException e) { Log.e("TessData","Failed: "+lang,e); }
            }
        }
    }
}