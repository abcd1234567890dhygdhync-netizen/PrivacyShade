package com.privacyshade.app;

import android.Manifest;
import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.WindowInsets;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private static final int REQ_NOTIF = 2001;

    private TextView tvStatusBadge;
    private LinearLayout cardPermission;
    private PreviewView previewView;

    private LinearLayout btnPower;
    private TextView tvPowerTitle;
    private TextView tvPowerHint;
    private ImageView btnPauseToggle;

    private TextView[] presetChips;
    private TextView[] modeChips;
    private TextView[] colorChips;

    private SeekBar sbOpacity, sbWidth, sbSoftness, sbPos, sbDim;
    private TextView tvOpacityVal, tvWidthVal, tvSoftnessVal, tvPosVal, tvDimVal;
    private LinearLayout groupBandPos;
    private TextView tvWidthLabel;

    private Switch swBubble, swSafeTouch;

    private boolean isUpdatingUI = false;

    private final BroadcastReceiver stateReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            refreshPowerStateUI();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        applySystemBarInsets();
        bindViews();
        wireListeners();
        loadPrefsIntoUI();
        refreshPermissionAndPowerUI();
    }

    private void applySystemBarInsets() {
        final View root = findViewById(R.id.root_container);
        final int baseStart = root.getPaddingStart();
        final int baseEnd = root.getPaddingEnd();
        final int baseTop = root.getPaddingTop();
        final int baseBot = root.getPaddingBottom();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            root.setOnApplyWindowInsetsListener((v, insets) -> {
                android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
                v.setPadding(
                        baseStart + bars.left,
                        baseTop + bars.top,
                        baseEnd + bars.right,
                        baseBot + bars.bottom
                );
                return insets;
            });
        }
    }

    private void bindViews() {
        tvStatusBadge = findViewById(R.id.tv_status_badge);
        cardPermission = findViewById(R.id.card_permission);
        previewView = findViewById(R.id.preview_view);

        btnPower = findViewById(R.id.btn_power);
        tvPowerTitle = findViewById(R.id.tv_power_title);
        tvPowerHint = findViewById(R.id.tv_power_hint);
        btnPauseToggle = findViewById(R.id.btn_pause_toggle);

        presetChips = new TextView[]{
                findViewById(R.id.preset_transit),
                findViewById(R.id.preset_office),
                findViewById(R.id.preset_night),
                findViewById(R.id.preset_typing)
        };

        modeChips = new TextView[]{
                findViewById(R.id.mode_sides),
                findViewById(R.id.mode_band),
                findViewById(R.id.mode_frame),
                findViewById(R.id.mode_mesh)
        };

        colorChips = new TextView[]{
                findViewById(R.id.color_black),
                findViewById(R.id.color_navy),
                findViewById(R.id.color_slate),
                findViewById(R.id.color_warm)
        };

        sbOpacity = findViewById(R.id.sb_opacity);
        sbWidth = findViewById(R.id.sb_width);
        sbSoftness = findViewById(R.id.sb_softness);
        sbPos = findViewById(R.id.sb_pos);
        sbDim = findViewById(R.id.sb_dim);

        tvOpacityVal = findViewById(R.id.tv_opacity_val);
        tvWidthVal = findViewById(R.id.tv_width_val);
        tvSoftnessVal = findViewById(R.id.tv_softness_val);
        tvPosVal = findViewById(R.id.tv_pos_val);
        tvDimVal = findViewById(R.id.tv_dim_val);
        tvWidthLabel = findViewById(R.id.tv_width_label);
        groupBandPos = findViewById(R.id.group_band_pos);

        swBubble = findViewById(R.id.sw_bubble);
        swSafeTouch = findViewById(R.id.sw_safe_touch);
    }

    private void wireListeners() {
        findViewById(R.id.btn_grant_permission).setOnClickListener(v -> openOverlayPermissionSettings());

        btnPower.setOnClickListener(v -> {
            if (!Settings.canDrawOverlays(this)) {
                openOverlayPermissionSettings();
                return;
            }
            if (Prefs.isActive(this)) {
                PrivacyService.sendCommand(this, PrivacyService.CMD_STOP);
            } else {
                requestNotificationPermissionIfNeeded();
                PrivacyService.sendCommand(this, PrivacyService.CMD_START);
            }
            v.postDelayed(this::refreshPowerStateUI, 80);
        });

        btnPauseToggle.setOnClickListener(v -> {
            if (Prefs.isActive(this)) {
                PrivacyService.sendCommand(this, PrivacyService.CMD_TOGGLE_PAUSE);
                v.postDelayed(this::refreshPowerStateUI, 80);
            }
        });

        for (int i = 0; i < presetChips.length; i++) {
            final int idx = i;
            presetChips[i].setOnClickListener(v -> {
                Prefs.applyPreset(this, idx);
                loadPrefsIntoUI();
                highlightPresetChip(idx);
                pushLiveUpdate();
            });
        }

        for (int i = 0; i < modeChips.length; i++) {
            final int mode = i;
            modeChips[i].setOnClickListener(v -> {
                Prefs.setMode(this, mode);
                highlightPresetChip(-1);
                updateModeUI(mode);
                previewView.updateFromPrefs(this);
                pushLiveUpdate();
            });
        }

        for (int i = 0; i < colorChips.length; i++) {
            final int colorId = i;
            colorChips[i].setOnClickListener(v -> {
                Prefs.setColorId(this, colorId);
                highlightPresetChip(-1);
                updateColorChips(colorId);
                previewView.updateFromPrefs(this);
                pushLiveUpdate();
            });
        }

        SeekBar.OnSeekBarChangeListener sliderListener = new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (!fromUser || isUpdatingUI) return;
                highlightPresetChip(-1);
                int id = seekBar.getId();
                if (id == R.id.sb_opacity) {
                    int val = progress + 10;
                    Prefs.setOpacity(MainActivity.this, val);
                    tvOpacityVal.setText(val + "%");
                } else if (id == R.id.sb_width) {
                    int val = progress + 8;
                    Prefs.setWidth(MainActivity.this, val);
                    tvWidthVal.setText(val + "%");
                } else if (id == R.id.sb_softness) {
                    Prefs.setSoftness(MainActivity.this, progress);
                    tvSoftnessVal.setText(progress + "%");
                } else if (id == R.id.sb_pos) {
                    int val = progress + 10;
                    Prefs.setBandPos(MainActivity.this, val);
                    tvPosVal.setText(val + "%");
                } else if (id == R.id.sb_dim) {
                    Prefs.setExtraDim(MainActivity.this, progress);
                    tvDimVal.setText(progress + "%");
                }
                previewView.updateFromPrefs(MainActivity.this);
                pushLiveUpdate();
            }

            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        };

        sbOpacity.setOnSeekBarChangeListener(sliderListener);
        sbWidth.setOnSeekBarChangeListener(sliderListener);
        sbSoftness.setOnSeekBarChangeListener(sliderListener);
        sbPos.setOnSeekBarChangeListener(sliderListener);
        sbDim.setOnSeekBarChangeListener(sliderListener);

        swBubble.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isUpdatingUI) return;
            Prefs.setBubbleEnabled(this, isChecked);
            pushLiveUpdate();
        });
        findViewById(R.id.row_bubble).setOnClickListener(v -> swBubble.toggle());

        swSafeTouch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isUpdatingUI) return;
            Prefs.setSafeTouchEnabled(this, isChecked);
            pushLiveUpdate();
        });
        findViewById(R.id.row_safe_touch).setOnClickListener(v -> swSafeTouch.toggle());
    }

    private void loadPrefsIntoUI() {
        isUpdatingUI = true;
        int mode = Prefs.getMode(this);
        int opacity = Prefs.getOpacity(this);
        int width = Prefs.getWidth(this);
        int softness = Prefs.getSoftness(this);
        int bandPos = Prefs.getBandPos(this);
        int dim = Prefs.getExtraDim(this);
        int colorId = Prefs.getColorId(this);

        sbOpacity.setProgress(opacity - 10);
        tvOpacityVal.setText(opacity + "%");

        sbWidth.setProgress(width - 8);
        tvWidthVal.setText(width + "%");

        sbSoftness.setProgress(softness);
        tvSoftnessVal.setText(softness + "%");

        sbPos.setProgress(bandPos - 10);
        tvPosVal.setText(bandPos + "%");

        sbDim.setProgress(dim);
        tvDimVal.setText(dim + "%");

        swBubble.setChecked(Prefs.isBubbleEnabled(this));
        swSafeTouch.setChecked(Prefs.isSafeTouchEnabled(this));

        updateModeUI(mode);
        updateColorChips(colorId);
        previewView.updateFromPrefs(this);
        isUpdatingUI = false;
    }

    private void updateModeUI(int mode) {
        updateChipSelection(modeChips, mode);
        groupBandPos.setVisibility(mode == Prefs.MODE_BAND ? View.VISIBLE : View.GONE);
        if (mode == Prefs.MODE_BAND) {
            tvWidthLabel.setText("مساحة التعتيم فوق وتحت");
        } else if (mode == Prefs.MODE_FRAME) {
            tvWidthLabel.setText("قوة الإطار حول المنتصف");
        } else {
            tvWidthLabel.setText("عرض التعتيم من كل جنب");
        }
    }

    private void updateColorChips(int colorId) {
        updateChipSelection(colorChips, colorId);
    }

    private void highlightPresetChip(int selectedIdx) {
        updateChipSelection(presetChips, selectedIdx);
    }

    private void updateChipSelection(TextView[] chips, int selectedIdx) {
        int activeText = Color.parseColor("#FF2DD4BF");
        int normalText = Color.parseColor("#FF94A3B8");
        for (int i = 0; i < chips.length; i++) {
            boolean selected = (i == selectedIdx);
            chips[i].setBackgroundResource(selected ? R.drawable.bg_chip_selected : R.drawable.bg_chip);
            chips[i].setTextColor(selected ? activeText : normalText);
        }
    }

    private void pushLiveUpdate() {
        if (Prefs.isActive(this)) {
            PrivacyService.sendCommand(this, PrivacyService.CMD_UPDATE);
        }
    }

    private void refreshPermissionAndPowerUI() {
        boolean hasOverlay = Settings.canDrawOverlays(this);
        cardPermission.setVisibility(hasOverlay ? View.GONE : View.VISIBLE);
        refreshPowerStateUI();
    }

    private void refreshPowerStateUI() {
        boolean hasOverlay = Settings.canDrawOverlays(this);
        boolean active = hasOverlay && Prefs.isActive(this);
        boolean paused = active && Prefs.isPaused(this);

        if (!active) {
            tvStatusBadge.setText(R.string.status_off);
            tvStatusBadge.setTextColor(Color.parseColor("#FF94A3B8"));
            btnPower.setBackgroundResource(R.drawable.bg_power_on);
            tvPowerTitle.setText("تشغيل ستار الخصوصية");
            tvPowerHint.setText(R.string.power_hint_off);
            btnPauseToggle.setVisibility(View.GONE);
        } else if (paused) {
            tvStatusBadge.setText(R.string.status_paused);
            tvStatusBadge.setTextColor(Color.parseColor("#FFF59E0B"));
            btnPower.setBackgroundResource(R.drawable.bg_power_paused);
            tvPowerTitle.setText("إيقاف الستار نهائيًا");
            tvPowerHint.setText("متوقف مؤقتًا • اضغط أيقونة العين للاستئناف");
            btnPauseToggle.setVisibility(View.VISIBLE);
            btnPauseToggle.setImageResource(R.drawable.ic_eye_off);
        } else {
            tvStatusBadge.setText(R.string.status_on);
            tvStatusBadge.setTextColor(Color.parseColor("#FF10B981"));
            btnPower.setBackgroundResource(R.drawable.bg_power_off);
            tvPowerTitle.setText("إيقاف ستار الخصوصية");
            tvPowerHint.setText(R.string.power_hint_on);
            btnPauseToggle.setVisibility(View.VISIBLE);
            btnPauseToggle.setImageResource(R.drawable.ic_eye_open);
        }
        previewView.updateFromPrefs(this);
    }

    private void openOverlayPermissionSettings() {
        try {
            Intent intent = new Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName())
            );
            startActivity(intent);
        } catch (Throwable t) {
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION));
            } catch (Throwable ignored) {
                Toast.makeText(this, "افتح إعدادات التطبيقات واسمح بالظهور فوق التطبيقات", Toast.LENGTH_LONG).show();
            }
        }
    }

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIF);
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        IntentFilter filter = new IntentFilter(PrivacyService.ACTION_STATE_CHANGED);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(stateReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(stateReceiver, filter);
        }
        refreshPermissionAndPowerUI();
    }

    @Override
    protected void onPause() {
        super.onPause();
        try {
            unregisterReceiver(stateReceiver);
        } catch (Throwable ignored) {}
    }
}
