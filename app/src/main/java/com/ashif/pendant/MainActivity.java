package com.ashif.pendant;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioGroup;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/** The settings screen. Everything the pendant looks like is set from here. */
public class MainActivity extends Activity {

    private static final int REQ_OVERLAY = 5001;
    private static final int REQ_PICK_IMAGE = 5002;
    private static final int REQ_NOTIFICATIONS = 5003;

    private static final int[] TEXT_COLORS = {
            0xFFFFFFFF, 0xFFE8EAED, 0xFFFFD54F, 0xFFFFAB91, 0xFF4FC3F7,
            0xFF81C784, 0xFFF06292, 0xFFB39DDB, 0xFF212121, 0xFFEF5350};

    private static final int[] PILL_COLORS = {
            0xFF14161A, 0xFF000000, 0xFF263238, 0xFF1565C0, 0xFF00695C,
            0xFF4E342E, 0xFFB71C1C, 0xFF4A148C, 0xFFF5F5F5, 0xFFFFB300};

    private static final int[] STRING_COLORS = {
            0xFFB9BDC6, 0xFFFFFFFF, 0xFF8A8A8A, 0xFFFFD54F, 0xFF90CAF9, 0xFF2B2B2B};

    private PendantView preview;
    private Switch swEnable;
    private TextView tvPermission;
    private View secText;
    private View secImage;
    private SharedPreferences prefs;
    private boolean suppressToggle = false;

    private interface IntSetter {
        void set(int value);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        prefs = Prefs.get(this);

        ((TextView) findViewById(R.id.tvVersion))
                .setText(getString(R.string.version_label, BuildConfig.VERSION_NAME));

        preview = findViewById(R.id.preview);
        preview.setPreviewMode(true);

        swEnable = findViewById(R.id.swEnable);
        tvPermission = findViewById(R.id.tvPermission);
        secText = findViewById(R.id.secText);
        secImage = findViewById(R.id.secImage);

        setUpMasterSwitch();
        setUpModeSection();
        setUpTextSection();
        setUpImageSection();
        setUpGeometrySection();
        setUpMotionSection();

        findViewById(R.id.btnPermission).setOnClickListener(v -> requestOverlayPermission());
        findViewById(R.id.btnReset).setOnClickListener(v -> resetDefaults());
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshPermissionState();
        syncYSlider();
        preview.reload();
        // If the switch is on and the permission is now granted, get it running.
        if (Prefs.enabled(this) && canDrawOverlays()) {
            OverlayService.start(this);
        }
    }

    // ------------------------------------------------------------------
    // Master switch and permission
    // ------------------------------------------------------------------

    private void setUpMasterSwitch() {
        suppressToggle = true;
        swEnable.setChecked(Prefs.enabled(this));
        suppressToggle = false;

        swEnable.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton button, boolean checked) {
                if (suppressToggle) {
                    return;
                }
                if (checked) {
                    if (!canDrawOverlays()) {
                        suppressToggle = true;
                        swEnable.setChecked(false);
                        suppressToggle = false;
                        Toast.makeText(MainActivity.this,
                                R.string.need_permission_first, Toast.LENGTH_LONG).show();
                        requestOverlayPermission();
                        return;
                    }
                    askNotificationPermission();
                    prefs.edit().putBoolean(Prefs.K_ENABLED, true).apply();
                    OverlayService.start(MainActivity.this);
                } else {
                    prefs.edit().putBoolean(Prefs.K_ENABLED, false).apply();
                    OverlayService.stop(MainActivity.this);
                }
            }
        });
    }

    private boolean canDrawOverlays() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            return Settings.canDrawOverlays(this);
        }
        return true;
    }

    private void refreshPermissionState() {
        boolean ok = canDrawOverlays();
        tvPermission.setText(ok ? R.string.perm_granted : R.string.perm_missing);
        tvPermission.setTextColor(ok ? 0xFF7FD48A : 0xFFFF8A80);
        findViewById(R.id.btnPermission).setVisibility(ok ? View.GONE : View.VISIBLE);

        suppressToggle = true;
        swEnable.setChecked(Prefs.enabled(this) && ok);
        suppressToggle = false;
    }

    private void requestOverlayPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            return;
        }
        try {
            Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivityForResult(i, REQ_OVERLAY);
        } catch (Throwable t) {
            try {
                startActivityForResult(
                        new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION), REQ_OVERLAY);
            } catch (Throwable t2) {
                Toast.makeText(this, R.string.perm_open_failed, Toast.LENGTH_LONG).show();
            }
        }
    }

    private void askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},
                    REQ_NOTIFICATIONS);
        }
    }

    // ------------------------------------------------------------------
    // Mode
    // ------------------------------------------------------------------

    private void setUpModeSection() {
        RadioGroup rgMode = findViewById(R.id.rgMode);
        rgMode.check(Prefs.mode(this) == Prefs.MODE_IMAGE ? R.id.rbImage : R.id.rbText);
        showModeSections(Prefs.mode(this));
        rgMode.setOnCheckedChangeListener((group, id) -> {
            int mode = id == R.id.rbImage ? Prefs.MODE_IMAGE : Prefs.MODE_TEXT;
            prefs.edit().putInt(Prefs.K_MODE, mode).apply();
            showModeSections(mode);
            pushLive();
            pushToOverlay();
        });

        Switch swBorder = findViewById(R.id.swBorder);
        swBorder.setChecked(Prefs.border(this));
        swBorder.setOnCheckedChangeListener((b, checked) -> {
            prefs.edit().putBoolean(Prefs.K_BORDER, checked).apply();
            pushLive();
            pushToOverlay();
        });
    }

    private void showModeSections(int mode) {
        secText.setVisibility(mode == Prefs.MODE_TEXT ? View.VISIBLE : View.GONE);
        secImage.setVisibility(mode == Prefs.MODE_IMAGE ? View.VISIBLE : View.GONE);
    }

    // ------------------------------------------------------------------
    // Text mode
    // ------------------------------------------------------------------

    private void setUpTextSection() {
        EditText etName = findViewById(R.id.etName);
        etName.setText(Prefs.name(this));
        etName.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                prefs.edit().putString(Prefs.K_NAME, s.toString()).apply();
                pushLive();
            }
        });
        etName.setOnFocusChangeListener((v, hasFocus) -> {
            if (!hasFocus) {
                pushToOverlay();
            }
        });

        Spinner spFont = findViewById(R.id.spFont);
        ArrayAdapter<CharSequence> adapter = ArrayAdapter.createFromResource(
                this, R.array.font_names, android.R.layout.simple_spinner_item);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spFont.setAdapter(adapter);
        spFont.setSelection(Math.min(Prefs.font(this), adapter.getCount() - 1));
        spFont.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                prefs.edit().putInt(Prefs.K_FONT, position).apply();
                pushLive();
                pushToOverlay();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        bindSeek(R.id.sbTextSize, R.id.tvTextSize, 7, 20, Prefs.textSize(this), "dp",
                value -> prefs.edit().putInt(Prefs.K_TEXT_SIZE, value).apply());

        bindSeek(R.id.sbAlpha, R.id.tvAlpha, 0, 255, Prefs.pillAlpha(this), "",
                value -> prefs.edit().putInt(Prefs.K_PILL_ALPHA, value).apply());

        buildSwatches(findViewById(R.id.llTextColors), TEXT_COLORS,
                Prefs.textColor(this), Prefs.K_TEXT_COLOR);
        buildSwatches(findViewById(R.id.llPillColors), PILL_COLORS,
                Prefs.pillColor(this), Prefs.K_PILL_COLOR);
        buildSwatches(findViewById(R.id.llStringColors), STRING_COLORS,
                Prefs.stringColor(this), Prefs.K_STRING_COLOR);
    }

    // ------------------------------------------------------------------
    // Image mode
    // ------------------------------------------------------------------

    private void setUpImageSection() {
        findViewById(R.id.btnPickImage).setOnClickListener(v -> pickImage());
        findViewById(R.id.btnClearImage).setOnClickListener(v -> {
            File f = new File(getFilesDir(), Prefs.IMAGE_FILE);
            if (f.exists() && f.delete()) {
                Toast.makeText(this, R.string.image_removed, Toast.LENGTH_SHORT).show();
            }
            pushLive();
            pushToOverlay();
        });

        RadioGroup rgShape = findViewById(R.id.rgShape);
        rgShape.check(Prefs.imgShape(this) == Prefs.SHAPE_PILL ? R.id.rbPill : R.id.rbCircle);
        rgShape.setOnCheckedChangeListener((group, id) -> {
            prefs.edit().putInt(Prefs.K_IMG_SHAPE,
                    id == R.id.rbPill ? Prefs.SHAPE_PILL : Prefs.SHAPE_CIRCLE).apply();
            pushLive();
            pushToOverlay();
        });

        bindSeek(R.id.sbImgSize, R.id.tvImgSize, 14, 48, Prefs.imgSize(this), "dp",
                value -> prefs.edit().putInt(Prefs.K_IMG_SIZE, value).apply());
    }

    private void pickImage() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("image/*");
        try {
            startActivityForResult(i, REQ_PICK_IMAGE);
        } catch (Throwable t) {
            Intent fallback = new Intent(Intent.ACTION_GET_CONTENT);
            fallback.setType("image/*");
            try {
                startActivityForResult(fallback, REQ_PICK_IMAGE);
            } catch (Throwable t2) {
                Toast.makeText(this, R.string.no_gallery, Toast.LENGTH_LONG).show();
            }
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_OVERLAY) {
            refreshPermissionState();
            return;
        }
        if (requestCode == REQ_PICK_IMAGE && resultCode == RESULT_OK
                && data != null && data.getData() != null) {
            if (saveChosenImage(data.getData())) {
                prefs.edit().putInt(Prefs.K_MODE, Prefs.MODE_IMAGE).apply();
                ((RadioGroup) findViewById(R.id.rgMode)).check(R.id.rbImage);
                showModeSections(Prefs.MODE_IMAGE);
                pushLive();
                pushToOverlay();
                Toast.makeText(this, R.string.image_saved, Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, R.string.image_failed, Toast.LENGTH_LONG).show();
            }
        }
    }

    /**
     * Copies the chosen picture into the app's own folder at a small size, so the
     * badge never depends on the gallery file staying where it is.
     */
    private boolean saveChosenImage(Uri uri) {
        InputStream in = null;
        try {
            // First pass: just the dimensions, so a large photo is scaled down safely.
            in = getContentResolver().openInputStream(uri);
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeStream(in, null, bounds);
            closeQuietly(in);

            int target = 320;
            int sample = 1;
            int larger = Math.max(bounds.outWidth, bounds.outHeight);
            while (larger / sample > target * 2) {
                sample *= 2;
            }

            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            in = getContentResolver().openInputStream(uri);
            Bitmap decoded = BitmapFactory.decodeStream(in, null, opts);
            closeQuietly(in);
            if (decoded == null) {
                return false;
            }

            int w = decoded.getWidth();
            int h = decoded.getHeight();
            int big = Math.max(w, h);
            Bitmap scaled = decoded;
            if (big > target) {
                float f = target / (float) big;
                scaled = Bitmap.createScaledBitmap(decoded,
                        Math.max(1, Math.round(w * f)), Math.max(1, Math.round(h * f)), true);
                if (scaled != decoded) {
                    decoded.recycle();
                }
            }

            File out = new File(getFilesDir(), Prefs.IMAGE_FILE);
            FileOutputStream fos = new FileOutputStream(out);
            boolean ok = scaled.compress(Bitmap.CompressFormat.PNG, 100, fos);
            fos.flush();
            fos.close();
            scaled.recycle();
            return ok;
        } catch (Throwable t) {
            return false;
        } finally {
            closeQuietly(in);
        }
    }

    private static void closeQuietly(InputStream in) {
        if (in != null) {
            try {
                in.close();
            } catch (Throwable ignored) {
            }
        }
    }

    // ------------------------------------------------------------------
    // Position, length, scale
    // ------------------------------------------------------------------

    private void setUpGeometrySection() {
        bindSeek(R.id.sbX, R.id.tvX, -80, 80, Prefs.offX(this), "dp",
                value -> prefs.edit().putInt(Prefs.K_OFF_X, value).apply());

        int yStart = Prefs.offY(this);
        if (yStart == Prefs.Y_AUTO) {
            yStart = 28;
        }
        bindSeek(R.id.sbY, R.id.tvY, 0, 200, yStart, "dp",
                value -> prefs.edit().putInt(Prefs.K_OFF_Y, value).apply());

        bindSeek(R.id.sbLen, R.id.tvLen, 2, 60, Prefs.stringLen(this), "dp",
                value -> prefs.edit().putInt(Prefs.K_STRING_LEN, value).apply());

        bindSeek(R.id.sbScale, R.id.tvScale, 50, 200, Prefs.scalePercent(this), "%",
                value -> prefs.edit().putInt(Prefs.K_SCALE, value).apply());

        findViewById(R.id.btnAutoY).setOnClickListener(v -> {
            prefs.edit().putInt(Prefs.K_OFF_Y, Prefs.Y_AUTO).apply();
            if (Prefs.enabled(this) && canDrawOverlays()) {
                OverlayService.stop(this);
                OverlayService.start(this);
                Toast.makeText(this, R.string.auto_done, Toast.LENGTH_SHORT).show();
                findViewById(R.id.sbY).postDelayed(this::syncYSlider, 700);
            } else {
                Toast.makeText(this, R.string.auto_needs_on, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void syncYSlider() {
        int y = Prefs.offY(this);
        if (y == Prefs.Y_AUTO) {
            return;
        }
        SeekBar sb = findViewById(R.id.sbY);
        sb.setProgress(y);
        ((TextView) findViewById(R.id.tvY)).setText(y + "dp");
    }

    // ------------------------------------------------------------------
    // Movement
    // ------------------------------------------------------------------

    private void setUpMotionSection() {
        RadioGroup rgSway = findViewById(R.id.rgSway);
        int sway = Prefs.sway(this);
        rgSway.check(sway == Prefs.SWAY_OFF ? R.id.rbSwayOff
                : sway == Prefs.SWAY_IDLE ? R.id.rbSwayIdle : R.id.rbSwayMotion);
        rgSway.setOnCheckedChangeListener((group, id) -> {
            int value = id == R.id.rbSwayOff ? Prefs.SWAY_OFF
                    : id == R.id.rbSwayIdle ? Prefs.SWAY_IDLE : Prefs.SWAY_MOTION;
            prefs.edit().putInt(Prefs.K_SWAY, value).apply();
            pushLive();
            pushToOverlay();
        });

        bindSeek(R.id.sbSens, R.id.tvSens, 0, 200, Prefs.sensitivity(this), "%",
                value -> prefs.edit().putInt(Prefs.K_SENS, value).apply());

        if (!preview.hasMotionSensor()) {
            findViewById(R.id.rbSwayMotion).setEnabled(false);
            TextView note = findViewById(R.id.tvSensorNote);
            note.setVisibility(View.VISIBLE);
            if (Prefs.sway(this) == Prefs.SWAY_MOTION) {
                prefs.edit().putInt(Prefs.K_SWAY, Prefs.SWAY_IDLE).apply();
                rgSway.check(R.id.rbSwayIdle);
            }
        }
    }

    // ------------------------------------------------------------------
    // Shared helpers
    // ------------------------------------------------------------------

    /**
     * Wires one slider: the label shows the live value, the preview follows the
     * finger, and the floating pendant is told once the finger lifts.
     */
    private void bindSeek(int seekId, int labelId, final int min, int max,
                          int current, final String suffix, final IntSetter setter) {
        final SeekBar bar = findViewById(seekId);
        final TextView label = findViewById(labelId);
        bar.setMax(max - min);
        if (current < min) {
            current = min;
        }
        if (current > max) {
            current = max;
        }
        bar.setProgress(current - min);
        label.setText(current + suffix);

        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int value = progress + min;
                label.setText(value + suffix);
                setter.set(value);
                pushLive();
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                pushToOverlay();
            }
        });
    }

    /** Builds a row of colour circles and keeps the chosen one ringed. */
    private void buildSwatches(final LinearLayout row, final int[] colors,
                               int selected, final String key) {
        row.removeAllViews();
        float density = getResources().getDisplayMetrics().density;
        final int size = Math.round(34 * density);
        final int margin = Math.round(5 * density);

        for (int i = 0; i < colors.length; i++) {
            final int color = colors[i];
            View dot = new View(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
            lp.setMargins(0, margin / 2, margin, margin / 2);
            dot.setLayoutParams(lp);
            dot.setBackground(swatchDrawable(color, color == selected));
            dot.setTag(color);
            dot.setOnClickListener(v -> {
                prefs.edit().putInt(key, color).apply();
                for (int k = 0; k < row.getChildCount(); k++) {
                    View child = row.getChildAt(k);
                    int c = (Integer) child.getTag();
                    child.setBackground(swatchDrawable(c, c == color));
                }
                pushLive();
                pushToOverlay();
            });
            row.addView(dot);
        }
    }

    private GradientDrawable swatchDrawable(int color, boolean selected) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(color);
        float density = getResources().getDisplayMetrics().density;
        d.setStroke(Math.round((selected ? 3f : 1f) * density),
                selected ? 0xFF4FC3F7 : 0x33FFFFFF);
        return d;
    }

    /** Repaints the small preview at the top of this screen. */
    private void pushLive() {
        if (preview != null) {
            preview.reload();
        }
    }

    /** Sends the new settings to the floating pendant, if it is showing. */
    private void pushToOverlay() {
        if (Prefs.enabled(this) && canDrawOverlays()) {
            OverlayService.refresh(this);
        }
    }

    private void resetDefaults() {
        boolean wasOn = Prefs.enabled(this);
        prefs.edit().clear().putBoolean(Prefs.K_ENABLED, wasOn).apply();
        File f = new File(getFilesDir(), Prefs.IMAGE_FILE);
        if (f.exists()) {
            f.delete();
        }
        Toast.makeText(this, R.string.reset_done, Toast.LENGTH_SHORT).show();
        recreate();
        if (wasOn && canDrawOverlays()) {
            OverlayService.stop(this);
            OverlayService.start(this);
        }
    }
}
