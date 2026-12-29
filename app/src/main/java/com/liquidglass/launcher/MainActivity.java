package com.liquidglass.launcher;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * LiquidGlass Launcher MainActivity:
 * - NO App Drawer Mode (100% pure iOS-style paginated home screens + floating crystal glass dock).
 * - 3D Depth Effect (sensor parallax across wallpaper, clock, icons, dock & search pill).
 * - Wallpaper Depth Effect + Adaptive Mode (luminance/color analysis + RAM-tier auto-scaling).
 * - Built-in Transparent Glass Clock + Photo 10 Rainbow Prismatic Search Pill.
 * - Glass Folders, Spotlight Search Overlay, Quick Control Panel, Liquid Glass Transparent Mode.
 * - Synthesized Liquid Glass Sound FX + universal Android 5.0–16 (32-bit & 64-bit) support.
 */
public class MainActivity extends Activity {
    private static final int REQ_PICK_WALLPAPER = 1001;

    private Prefs prefs;
    private SoundManager sound;
    private AdaptiveEngine adaptive;
    private LayoutStore layoutStore;
    private DepthSensorManager depthSensor;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService bg = Executors.newSingleThreadExecutor();

    private FrameLayout root;
    private ImageView wallpaperView;
    private View depthVignette;
    private FrameLayout pagerHost;
    private LinearLayout dotsRow;
    private RainbowSearchPillView searchPill;
    private FrameLayout dockContainer;
    private LinearLayout dockRow;
    private ClockWidgetView clockWidget;
    private TextView quickGlassPill;

    private ControlPanelOverlay controlOverlay;
    private SearchOverlay searchOverlay;
    private FolderOverlay folderOverlay;

    private Bitmap activeWallpaper;
    private Bitmap blurredWallpaper;
    private List<AppItem> installedApps = new ArrayList<>();
    private final List<View> pageViews = new ArrayList<>();
    private int currentPage = 0;
    private float dragOffsetPx = 0f;
    private int pageWidth = 1080;

    private float tiltX = 0f, tiltY = 0f;
    private GestureDetector bgGestures;

    private final Runnable clockTicker = new Runnable() {
        @Override public void run() {
            if (clockWidget != null && prefs.isShowClock()) {
                clockWidget.invalidate();
            }
            mainHandler.postDelayed(this, 20000L);
        }
    };

    private final BroadcastReceiver pkgReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            loadInstalledAppsAsync(false);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setupEdgeToEdge();

        prefs = new Prefs(this);
        sound = SoundManager.getInstance(this);
        adaptive = new AdaptiveEngine();
        layoutStore = new LayoutStore(prefs);

        buildViewHierarchy();
        setContentView(root);

        depthSensor = new DepthSensorManager(this, new DepthSensorManager.Listener() {
            @Override public void onTiltChanged(float tx, float ty) {
                tiltX = tx;
                tiltY = ty;
                applyParallax();
            }
        });

        loadWallpaperAsync();
        loadInstalledAppsAsync(true);
        registerPkgReceiver();
    }

    private void setupEdgeToEdge() {
        try {
            Window w = getWindow();
            w.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS);
            w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
            w.setStatusBarColor(Color.TRANSPARENT);
            w.setNavigationBarColor(Color.TRANSPARENT);
            int flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
            w.getDecorView().setSystemUiVisibility(flags);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                w.setNavigationBarContrastEnforced(false);
                w.setStatusBarContrastEnforced(false);
            }
        } catch (Throwable ignored) {
        }
    }

    private void buildViewHierarchy() {
        root = new FrameLayout(this);
        root.setClipChildren(false);

        // Layer 0: Wallpaper with subtle overscan for 3D depth parallax
        wallpaperView = new ImageView(this);
        wallpaperView.setScaleType(ImageView.ScaleType.CENTER_CROP);
        wallpaperView.setScaleX(1.12f);
        wallpaperView.setScaleY(1.12f);
        root.addView(wallpaperView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Layer 0.5: Subtle wallpaper depth vignette
        depthVignette = new View(this);
        GradientDrawable vig = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x22000000, 0x00000000, 0x00000000, 0x36000000});
        depthVignette.setBackground(vig);
        root.addView(depthVignette, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Top tiny floating Glass Mode quick toggle pill
        quickGlassPill = new TextView(this);
        quickGlassPill.setText("✦ Glass");
        quickGlassPill.setTextColor(Color.WHITE);
        quickGlassPill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        quickGlassPill.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        quickGlassPill.setPadding(dp(11), dp(5), dp(11), dp(5));
        quickGlassPill.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                sound.playClearMode();
                sound.haptic(v, false);
                prefs.setLiquidGlassMode(!prefs.isLiquidGlassMode());
                pulseView(v);
                refreshAllVisuals(false, true, false);
                Toast.makeText(MainActivity.this,
                        prefs.isLiquidGlassMode() ? "Liquid Glass Transparent ON" : "Liquid Glass Classic ON",
                        Toast.LENGTH_SHORT).show();
            }
        });
        quickGlassPill.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) {
                sound.playLongPress();
                openControlPanel();
                return true;
            }
        });
        FrameLayout.LayoutParams qplp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.END);
        qplp.topMargin = getStatusBarHeight() + dp(6);
        qplp.rightMargin = dp(16);
        root.addView(quickGlassPill, qplp);

        // Layer 1 & 2: Paged Home Screen container (NO App Drawer!)
        LinearLayout vertical = new LinearLayout(this);
        vertical.setOrientation(LinearLayout.VERTICAL);
        vertical.setPadding(0, getStatusBarHeight() + dp(10), 0, getNavBarHeight() + dp(10));
        root.addView(vertical, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        pagerHost = new PageTouchFrame(this);
        vertical.addView(pagerHost, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // Page indicator dots
        dotsRow = new LinearLayout(this);
        dotsRow.setOrientation(LinearLayout.HORIZONTAL);
        dotsRow.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(22));
        dlp.bottomMargin = dp(4);
        vertical.addView(dotsRow, dlp);

        // Layer 3: Iconic Photo 10 Rainbow Liquid Glass Search Pill
        searchPill = new RainbowSearchPillView(this);
        searchPill.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                sound.playTap();
                sound.haptic(v, false);
                pulseView(v);
                openSearchOverlay();
            }
        });
        LinearLayout.LayoutParams splp = new LinearLayout.LayoutParams(dp(172), dp(48));
        splp.gravity = Gravity.CENTER_HORIZONTAL;
        splp.bottomMargin = dp(10);
        vertical.addView(searchPill, splp);

        // Layer 3: Floating Clear Crystal Glass Dock Pill (Photo 7!)
        dockContainer = new FrameLayout(this);
        dockRow = new LinearLayout(this);
        dockRow.setOrientation(LinearLayout.HORIZONTAL);
        dockRow.setGravity(Gravity.CENTER);
        dockRow.setPadding(dp(12), dp(8), dp(12), dp(8));
        dockContainer.addView(dockRow, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams dclp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dclp.leftMargin = dp(16);
        dclp.rightMargin = dp(16);
        vertical.addView(dockContainer, dclp);

        // Transparent Clock Widget instance (placed cleanly at top of Page 0)
        clockWidget = new ClockWidgetView(this);
        clockWidget.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                sound.playTap();
                openClockOrSettings();
            }
        });
        clockWidget.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) {
                sound.playLongPress();
                openSettings(false);
                return true;
            }
        });

        // Gestures on empty background
        bgGestures = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDoubleTap(MotionEvent e) {
                if (prefs.isDoubleTapControl()) {
                    sound.playFolder(true);
                    openControlPanel();
                    return true;
                }
                return false;
            }
            @Override public void onLongPress(MotionEvent e) {
                sound.playLongPress();
                sound.haptic(root, true);
                showHomeContextMenu();
            }
            @Override public boolean onFling(MotionEvent e1, MotionEvent e2, float vx, float vy) {
                if (e1 != null && e2 != null && prefs.isSwipeDownSearch()) {
                    float dy = e2.getY() - e1.getY();
                    float dx = Math.abs(e2.getX() - e1.getX());
                    if (dy > dp(90) && dy > dx * 1.4f && Math.abs(vy) > 400f) {
                        sound.playSwipe();
                        openSearchOverlay();
                        return true;
                    }
                    if (dy < -dp(95) && Math.abs(dy) > dx * 1.4f && Math.abs(vy) > 400f) {
                        sound.playSwipe();
                        openControlPanel();
                        return true;
                    }
                }
                return false;
            }
        });
    }

    private void loadWallpaperAsync() {
        final int tier = LiquidGlassApp.get() != null ? LiquidGlassApp.get().getEffectiveRamTier(prefs) : 1;
        bg.execute(new Runnable() {
            @Override public void run() {
                final Bitmap wp = WallpaperHelper.loadWallpaperBitmap(MainActivity.this, prefs, tier);
                adaptive.analyze(wp);
                final Bitmap blur = (wp != null && prefs.getBlurIntensity() > 10)
                        ? BlurHelper.fastBlur(wp,
                                LiquidGlassApp.get() != null ? LiquidGlassApp.get().getBlurDownscale(tier) : 8,
                                Math.max(2, (int) ((prefs.getBlurIntensity() / 100f)
                                        * (LiquidGlassApp.get() != null ? LiquidGlassApp.get().getBlurRadius(tier) : 10))))
                        : null;
                mainHandler.post(new Runnable() {
                    @Override public void run() {
                        if (activeWallpaper != null && activeWallpaper != wp && !activeWallpaper.isRecycled()) {
                            // Keep alive briefly? Replace cleanly
                        }
                        activeWallpaper = wp;
                        blurredWallpaper = blur;
                        if (wp != null) {
                            wallpaperView.setVisibility(View.VISIBLE);
                            wallpaperView.setImageBitmap(wp);
                        } else {
                            wallpaperView.setVisibility(View.GONE);
                        }
                        depthVignette.setVisibility(prefs.isWallpaperDepth() ? View.VISIBLE : View.GONE);
                        applyChromeStyles();
                        renderHomeAndDock();
                    }
                });
            }
        });
    }

    private void loadInstalledAppsAsync(final boolean firstLoad) {
        bg.execute(new Runnable() {
            @Override public void run() {
                List<AppItem> list = new ArrayList<>();
                try {
                    PackageManager pm = getPackageManager();
                    List<ResolveInfo> ris = GlassIconFactory.queryLauncherApps(MainActivity.this);
                    String myPkg = getPackageName();
                    for (ResolveInfo ri : ris) {
                        if (ri == null || ri.activityInfo == null) continue;
                        String pkg = ri.activityInfo.packageName;
                        if (myPkg.equals(pkg)) continue; // don't duplicate launcher inside itself
                        String cls = ri.activityInfo.name;
                        CharSequence lbl = ri.loadLabel(pm);
                        list.add(AppItem.forApp(pkg, cls, lbl != null ? lbl.toString() : pkg));
                    }
                    Collections.sort(list, new Comparator<AppItem>() {
                        @Override public int compare(AppItem a, AppItem b) {
                            return a.label.compareToIgnoreCase(b.label);
                        }
                    });
                } catch (Throwable ignored) {
                }
                final List<AppItem> finalList = list;
                mainHandler.post(new Runnable() {
                    @Override public void run() {
                        installedApps = finalList;
                        layoutStore.loadAndSync(installedApps);
                        applyChromeStyles();
                        renderHomeAndDock();
                        if (firstLoad) {
                            pagerHost.setAlpha(0f);
                            pagerHost.animate().alpha(1f).setDuration(260).start();
                        }
                    }
                });
            }
        });
    }

    private void refreshAllVisuals(boolean reloadWallpaper, boolean rebuildIcons, boolean relayoutGrid) {
        if (rebuildIcons) GlassIconFactory.getInstance(this).clearCache();
        if (reloadWallpaper) {
            loadWallpaperAsync();
        } else {
            applyChromeStyles();
            if (relayoutGrid || rebuildIcons || true) {
                renderHomeAndDock();
            }
        }
    }

    private void applyChromeStyles() {
        ThemeConfig.ThemePreset theme = ThemeConfig.getTheme(prefs.getThemeId());
        boolean transparent = prefs.isLiquidGlassMode();

        // Quick Liquid Glass Toggle Pill
        quickGlassPill.setText(transparent ? "✦ Glass ON" : "◈ Glass");
        int qFill = transparent ? ThemeConfig.withAlpha(prefs.getAccentColor(), 135) : 0x42000000;
        quickGlassPill.setBackground(new GlassDrawable(dp(16), qFill, 0xEEFFFFFF,
                prefs.getAccentColor(), dp(1.1f), theme.rainbowEdge && transparent, transparent));

        // Search pill
        searchPill.setVisibility(prefs.isShowSearchPill() ? View.VISIBLE : View.GONE);
        searchPill.configure(prefs.isRainbowSearchPill(), adaptive.isLightWallpaper && !theme.preferDarkGlass,
                prefs.getAccentColor());

        // Floating Crystal Glass Dock (Photo 7!)
        dockContainer.setVisibility(prefs.isShowDock() ? View.VISIBLE : View.GONE);
        int dockFill = adaptive.resolveGlassFill(prefs, theme, !transparent);
        dockContainer.setBackground(new GlassDrawable(dp(30), dockFill, theme.rimColor,
                prefs.getAccentColor(), dp(transparent ? 1.5f : 1.2f),
                theme.rainbowEdge && transparent, transparent));

        clockWidget.configure(prefs, theme, adaptive);
    }

    private void renderHomeAndDock() {
        ThemeConfig.ThemePreset theme = ThemeConfig.getTheme(prefs.getThemeId());
        int tier = LiquidGlassApp.get() != null ? LiquidGlassApp.get().getEffectiveRamTier(prefs) : 1;

        // Render Dock
        dockRow.removeAllViews();
        int maxDock = Math.max(4, prefs.getDockSize());
        int dockIconPx = dp(52 * (prefs.getIconSizePct() / 100f));
        for (int i = 0; i < Math.min(maxDock, layoutStore.dock.size()); i++) {
            final AppItem item = layoutStore.dock.get(i);
            View cell = createIconCell(item, dockIconPx, false, true, theme, tier);
            dockRow.addView(cell, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }

        // Partition home items across pages (NO app drawer!)
        int cols = Math.max(4, prefs.getColumns());
        int rows = Math.max(4, prefs.getRows());
        int page0Cap = prefs.isShowClock() ? Math.max(cols, cols * (rows - 2)) : cols * rows;
        int otherCap = cols * rows;

        List<List<AppItem>> pages = new ArrayList<>();
        int cursor = 0;
        int total = layoutStore.homeItems.size();
        if (total == 0) {
            pages.add(new ArrayList<AppItem>());
        } else {
            int pIdx = 0;
            while (cursor < total) {
                int cap = (pIdx == 0) ? page0Cap : otherCap;
                int end = Math.min(total, cursor + cap);
                pages.add(new ArrayList<>(layoutStore.homeItems.subList(cursor, end)));
                cursor = end;
                pIdx++;
            }
        }

        if (currentPage >= pages.size()) currentPage = Math.max(0, pages.size() - 1);

        pagerHost.removeAllViews();
        pageViews.clear();
        if (clockWidget.getParent() instanceof ViewGroup) {
            ((ViewGroup) clockWidget.getParent()).removeView(clockWidget);
        }

        int iconDp = (cols >= 5 ? 50 : 58) * prefs.getIconSizePct() / 100;
        int iconPx = dp(iconDp);

        for (int p = 0; p < pages.size(); p++) {
            LinearLayout page = new LinearLayout(this);
            page.setOrientation(LinearLayout.VERTICAL);
            page.setPadding(dp(12), dp(6), dp(12), dp(4));

            if (p == 0 && prefs.isShowClock()) {
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(138));
                clp.topMargin = dp(8);
                clp.bottomMargin = dp(10);
                page.addView(clockWidget, clp);
            }

            List<AppItem> pItems = pages.get(p);
            int maxRows = (p == 0 && prefs.isShowClock()) ? Math.max(1, rows - 2) : rows;
            for (int r = 0; r < maxRows; r++) {
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                for (int c = 0; c < cols; c++) {
                    int idx = r * cols + c;
                    if (idx < pItems.size()) {
                        AppItem item = pItems.get(idx);
                        View cell = createIconCell(item, iconPx, prefs.isShowLabels(), false, theme, tier);
                        row.addView(cell, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                    } else {
                        View empty = new View(this);
                        row.addView(empty, new LinearLayout.LayoutParams(0, dp(10), 1f));
                    }
                }
                page.addView(row, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
            }

            FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            pagerHost.addView(page, plp);
            pageViews.add(page);
        }

        renderDots(pages.size());
        updatePageTransforms(0f);
    }

    private View createIconCell(final AppItem item, int iconPx, boolean showLabel,
                                final boolean inDock, ThemeConfig.ThemePreset theme, int tier) {
        final LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER_HORIZONTAL);
        cell.setPadding(dp(2), dp(2), dp(2), dp(2));

        ImageView iv = new ImageView(this);
        Bitmap iconBmp = GlassIconFactory.getInstance(this).getIcon(item, prefs, theme, adaptive, tier);
        iv.setImageBitmap(iconBmp);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        cell.addView(iv, new LinearLayout.LayoutParams(iconPx, iconPx));

        if (showLabel) {
            TextView tv = new TextView(this);
            tv.setText(item.label);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.2f);
            tv.setSingleLine(true);
            tv.setEllipsize(TextUtils.TruncateAt.END);
            tv.setGravity(Gravity.CENTER);
            tv.setTextColor(adaptive.resolveLabelTextColor(prefs, theme));
            tv.setShadowLayer(dp(3), 0, dp(1), adaptive.resolveLabelShadowColor(prefs, theme));
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tlp.topMargin = dp(3);
            cell.addView(tv, tlp);
        }

        cell.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (prefs.isDynamicEffect()) pulseView(v);
                sound.haptic(v, false);
                if (item.isFolder()) {
                    sound.playFolder(true);
                    openFolderOverlay(item);
                } else {
                    if (inDock) sound.playDock();
                    else sound.playTap();
                    launchApp(item);
                }
            }
        });

        cell.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) {
                sound.playLongPress();
                sound.haptic(v, true);
                showItemMenu(item, inDock);
                return true;
            }
        });
        return cell;
    }

    private void renderDots(int count) {
        dotsRow.removeAllViews();
        if (count <= 1) return;
        for (int i = 0; i < count; i++) {
            final int target = i;
            View d = new View(this);
            boolean active = (i == currentPage);
            GradientDrawable gd = new GradientDrawable();
            gd.setCornerRadius(dp(4));
            gd.setColor(active ? prefs.getAccentColor() : 0x77FFFFFF);
            d.setBackground(gd);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    dp(active ? 18 : 7), dp(7));
            lp.setMargins(dp(4), 0, dp(4), 0);
            d.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (target != currentPage) {
                        sound.playSwipe();
                        animateToPage(target);
                    }
                }
            });
            dotsRow.addView(d, lp);
        }
    }

    private void updatePageTransforms(float dragPx) {
        int w = pagerHost.getWidth();
        if (w <= 0) w = getResources().getDisplayMetrics().widthPixels;
        pageWidth = w;
        int trans = prefs.getPageTransition();

        for (int i = 0; i < pageViews.size(); i++) {
            View pv = pageViews.get(i);
            float offset = (i - currentPage) * w + dragPx;
            float norm = Math.max(-1.5f, Math.min(1.5f, offset / Math.max(1f, w)));
            float abs = Math.abs(norm);

            pv.setVisibility(abs < 1.3f ? View.VISIBLE : View.INVISIBLE);
            pv.setTranslationX(offset);
            pv.setRotationY(0f);
            pv.setScaleX(1f);
            pv.setScaleY(1f);
            pv.setAlpha(1f);

            switch (trans) {
                case ThemeConfig.TRANS_DEPTH:
                    float sc = 1f - abs * 0.14f;
                    pv.setScaleX(sc);
                    pv.setScaleY(sc);
                    pv.setAlpha(Math.max(0.25f, 1f - abs * 0.62f));
                    break;
                case ThemeConfig.TRANS_CUBE:
                    pv.setCameraDistance(w * 8f);
                    pv.setRotationY(norm * -26f);
                    pv.setAlpha(Math.max(0.35f, 1f - abs * 0.5f));
                    break;
                case ThemeConfig.TRANS_FLIP:
                    pv.setCameraDistance(w * 9f);
                    pv.setRotationY(norm * 18f);
                    pv.setScaleY(1f - abs * 0.08f);
                    break;
                case ThemeConfig.TRANS_GLIDE:
                    pv.setAlpha(Math.max(0.3f, 1f - abs * 0.55f));
                    break;
                default: // Smooth Slide
                    break;
            }
        }
        applyParallax();
    }

    private void animateToPage(int target) {
        target = Math.max(0, Math.min(pageViews.size() - 1, target));
        final int oldPage = currentPage;
        final float startDrag = dragOffsetPx + (oldPage - target) * pageWidth;
        currentPage = target;
        dragOffsetPx = 0f;
        renderDots(pageViews.size());

        android.animation.ValueAnimator anim = android.animation.ValueAnimator.ofFloat(startDrag, 0f);
        anim.setDuration(290);
        anim.setInterpolator(new DecelerateInterpolator(2.1f));
        anim.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(android.animation.ValueAnimator a) {
                updatePageTransforms((Float) a.getAnimatedValue());
            }
        });
        anim.start();
    }

    private void applyParallax() {
        float depthScale = prefs.isDepthEffect() ? (prefs.getDepthStrength() / 100f) : 0f;
        float wpPageShift = 0f;
        if (prefs.isWallpaperDepth() && pageViews.size() > 1) {
            float prog = (currentPage - dragOffsetPx / Math.max(1f, pageWidth)) / (pageViews.size() - 1);
            wpPageShift = (prog - 0.5f) * -dp(26);
        }
        wallpaperView.setTranslationX(wpPageShift + tiltX * depthScale * -dp(18));
        wallpaperView.setTranslationY(tiltY * depthScale * -dp(16));

        float iconDx = tiltX * depthScale * dp(6);
        float iconDy = tiltY * depthScale * dp(5);
        pagerHost.setTranslationX(iconDx);
        pagerHost.setTranslationY(iconDy);

        clockWidget.setTilt(tiltX, tiltY);
        searchPill.setTiltShift(tiltX * depthScale);

        dockContainer.setTranslationX(tiltX * depthScale * dp(9));
        dockContainer.setTranslationY(tiltY * depthScale * dp(6));
    }

    private void launchApp(AppItem item) {
        try {
            Intent intent = new Intent(Intent.ACTION_MAIN);
            intent.addCategory(Intent.CATEGORY_LAUNCHER);
            intent.setComponent(new ComponentName(item.packageName, item.className));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            sound.playOpen();
            startActivity(intent);
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        } catch (Throwable t) {
            try {
                Intent fallback = getPackageManager().getLaunchIntentForPackage(item.packageName);
                if (fallback != null) {
                    startActivity(fallback);
                    return;
                }
            } catch (Throwable ignored) {}
            Toast.makeText(this, "Could not open " + item.label, Toast.LENGTH_SHORT).show();
        }
    }

    private void openClockOrSettings() {
        try {
            Intent clock = new Intent(Intent.ACTION_MAIN);
            clock.addCategory(Intent.CATEGORY_APP_CALENDAR);
            startActivity(new Intent(android.provider.AlarmClock.ACTION_SHOW_ALARMS));
        } catch (Throwable t) {
            openSettings(false);
        }
    }

    private void showItemMenu(final AppItem item, final boolean inDock) {
        List<String> opts = new ArrayList<>();
        if (item.isFolder()) {
            opts.add("Open Folder");
            opts.add("Launcher Settings");
            ContextMenuOverlay.show(this, item.label, opts.toArray(new String[0]), prefs, sound,
                    new ContextMenuOverlay.Action() {
                        @Override public void onSelect(int idx) {
                            if (idx == 0) openFolderOverlay(item);
                            else openSettings(false);
                        }
                    });
            return;
        }
        opts.add("Open");
        opts.add("App Info");
        if (!inDock) opts.add("Pin to Dock");
        if (!inDock) opts.add("Move Left");
        if (!inDock) opts.add("Move Right");
        opts.add("Group into Folder");
        opts.add("Hide from Home");
        opts.add("Uninstall");

        final String[] arr = opts.toArray(new String[0]);
        ContextMenuOverlay.show(this, item.label, arr, prefs, sound, new ContextMenuOverlay.Action() {
            @Override public void onSelect(int idx) {
                String choice = arr[idx];
                if ("Open".equals(choice)) launchApp(item);
                else if ("App Info".equals(choice)) openAppInfo(item);
                else if ("Pin to Dock".equals(choice)) {
                    layoutStore.pinToDock(item, Math.max(4, prefs.getDockSize()));
                    renderHomeAndDock();
                } else if ("Move Left".equals(choice)) {
                    layoutStore.moveHomeItem(item, -1);
                    renderHomeAndDock();
                } else if ("Move Right".equals(choice)) {
                    layoutStore.moveHomeItem(item, 1);
                    renderHomeAndDock();
                } else if ("Group into Folder".equals(choice)) {
                    pickFolderTarget(item);
                } else if ("Hide from Home".equals(choice)) {
                    layoutStore.hideApp(item);
                    renderHomeAndDock();
                    Toast.makeText(MainActivity.this, "Hidden. Restore in Settings → Unhide All.", Toast.LENGTH_SHORT).show();
                } else if ("Uninstall".equals(choice)) {
                    uninstallApp(item);
                }
            }
        });
    }

    private void pickFolderTarget(final AppItem source) {
        final List<AppItem> candidates = new ArrayList<>();
        List<String> names = new ArrayList<>();
        for (AppItem x : layoutStore.homeItems) {
            if (x == source) continue;
            candidates.add(x);
            names.add(x.isFolder() ? "Folder: " + x.label : "New folder with " + x.label);
            if (names.size() >= 12) break;
        }
        if (candidates.isEmpty()) return;
        ContextMenuOverlay.show(this, "Add " + source.label + " to...", names.toArray(new String[0]),
                prefs, sound, new ContextMenuOverlay.Action() {
                    @Override public void onSelect(int idx) {
                        AppItem target = candidates.get(idx);
                        if (target.isFolder()) {
                            layoutStore.moveToFolder(source, target);
                        } else {
                            layoutStore.createFolderWith(target, source, "Glass Folder");
                        }
                        sound.playFolder(true);
                        renderHomeAndDock();
                    }
                });
    }

    private void showHomeContextMenu() {
        String glassLabel = prefs.isLiquidGlassMode()
                ? "Turn OFF Transparent Glass Mode"
                : "Turn ON Liquid Glass Transparent Mode";
        String[] opts = new String[]{glassLabel, "Control Panel", "Change Wallpaper", "Launcher Settings"};
        ContextMenuOverlay.show(this, "LiquidGlass Home", opts, prefs, sound, new ContextMenuOverlay.Action() {
            @Override public void onSelect(int idx) {
                if (idx == 0) {
                    prefs.setLiquidGlassMode(!prefs.isLiquidGlassMode());
                    sound.playClearMode();
                    refreshAllVisuals(false, true, false);
                } else if (idx == 1) openControlPanel();
                else if (idx == 2) openSettings(true);
                else openSettings(false);
            }
        });
    }

    private void openAppInfo(AppItem item) {
        try {
            Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + item.packageName));
            startActivity(i);
        } catch (Throwable ignored) {}
    }

    private void uninstallApp(AppItem item) {
        try {
            Intent i = new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + item.packageName));
            startActivity(i);
        } catch (Throwable ignored) {}
    }

    private void setOverlayBlur(boolean blurred) {
        if (wallpaperView == null) return;
        if (blurred && blurredWallpaper != null && !blurredWallpaper.isRecycled()) {
            wallpaperView.setImageBitmap(blurredWallpaper);
        } else if (activeWallpaper != null && !activeWallpaper.isRecycled()) {
            wallpaperView.setImageBitmap(activeWallpaper);
        }
    }

    private void openControlPanel() {
        closeOverlays();
        setOverlayBlur(true);
        if (controlOverlay == null) {
            controlOverlay = new ControlPanelOverlay(this, prefs, new ControlPanelOverlay.Callbacks() {
                @Override public void onToggleLiquidGlass() {
                    prefs.setLiquidGlassMode(!prefs.isLiquidGlassMode());
                    sound.playClearMode();
                    refreshAllVisuals(false, true, false);
                    controlOverlay.refresh(ThemeConfig.getTheme(prefs.getThemeId()), adaptive);
                }
                @Override public void onToggleDepth() {
                    prefs.setDepthEffect(!prefs.isDepthEffect());
                    sound.playToggle(prefs.isDepthEffect());
                    applyParallax();
                    controlOverlay.refresh(ThemeConfig.getTheme(prefs.getThemeId()), adaptive);
                }
                @Override public void onToggleAdaptive() {
                    prefs.setAdaptiveMode(!prefs.isAdaptiveMode());
                    sound.playToggle(prefs.isAdaptiveMode());
                    refreshAllVisuals(false, true, false);
                    controlOverlay.refresh(ThemeConfig.getTheme(prefs.getThemeId()), adaptive);
                }
                @Override public void onCycleSound() {
                    int next = (prefs.getSoundPack() + 1) % ThemeConfig.SOUND_PACK_NAMES.length;
                    prefs.setSoundPack(next);
                    if (next != ThemeConfig.SOUND_OFF) sound.playToggle(true);
                    controlOverlay.refresh(ThemeConfig.getTheme(prefs.getThemeId()), adaptive);
                }
                @Override public void onOpenWallpaper() { openSettings(true); }
                @Override public void onOpenSettings() { openSettings(false); }
                @Override public void onDismiss() { closeOverlays(); }
            });
        }
        controlOverlay.refresh(ThemeConfig.getTheme(prefs.getThemeId()), adaptive);
        controlOverlay.setAlpha(0f);
        root.addView(controlOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        controlOverlay.animate().alpha(1f).setDuration(190).start();
    }

    private void openSearchOverlay() {
        closeOverlays();
        setOverlayBlur(true);
        if (searchOverlay == null) {
            searchOverlay = new SearchOverlay(this, new SearchOverlay.Listener() {
                @Override public void onAppSelected(AppItem app) {
                    closeOverlays();
                    launchApp(app);
                }
                @Override public void onDismiss() { closeOverlays(); }
            });
        }
        int tier = LiquidGlassApp.get() != null ? LiquidGlassApp.get().getEffectiveRamTier(prefs) : 1;
        searchOverlay.show(installedApps, prefs, ThemeConfig.getTheme(prefs.getThemeId()), adaptive, tier);
        searchOverlay.setAlpha(0f);
        root.addView(searchOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        searchOverlay.animate().alpha(1f).setDuration(170).start();
    }

    private void openFolderOverlay(AppItem folder) {
        closeOverlays();
        setOverlayBlur(true);
        if (folderOverlay == null) {
            folderOverlay = new FolderOverlay(this, new FolderOverlay.Listener() {
                @Override public void onLaunch(AppItem app) {
                    closeOverlays();
                    launchApp(app);
                }
                @Override public void onRemoveChild(AppItem f, AppItem child) {
                    layoutStore.removeFromFolder(f, child);
                    sound.playFolder(false);
                    closeOverlays();
                    renderHomeAndDock();
                }
                @Override public void onRenamed(AppItem f, String newName) {
                    f.label = newName;
                    layoutStore.save();
                    renderHomeAndDock();
                }
                @Override public void onDismiss() {
                    sound.playFolder(false);
                    closeOverlays();
                }
            });
        }
        int tier = LiquidGlassApp.get() != null ? LiquidGlassApp.get().getEffectiveRamTier(prefs) : 1;
        folderOverlay.show(folder, prefs, ThemeConfig.getTheme(prefs.getThemeId()), adaptive, tier);
        folderOverlay.setAlpha(0f);
        root.addView(folderOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        folderOverlay.animate().alpha(1f).setDuration(180).start();
    }

    private void closeOverlays() {
        setOverlayBlur(false);
        if (controlOverlay != null && controlOverlay.getParent() != null) root.removeView(controlOverlay);
        if (searchOverlay != null && searchOverlay.getParent() != null) {
            searchOverlay.hideKeyboard();
            root.removeView(searchOverlay);
        }
        if (folderOverlay != null && folderOverlay.getParent() != null) root.removeView(folderOverlay);
    }

    private void openSettings(boolean jumpToWallpaper) {
        SettingsDialog.show(this, prefs, sound, new SettingsDialog.Listener() {
            @Override public void onSettingsChanged(boolean reloadWp, boolean rebuildIcons, boolean relayout) {
                refreshAllVisuals(reloadWp, rebuildIcons, relayout);
            }
            @Override public void onPickCustomWallpaper() {
                pickCustomWallpaper();
            }
            @Override public void onUnhideAll() {
                layoutStore.unhideAll();
                loadInstalledAppsAsync(false);
            }
            @Override public void onResetLayout() {
                layoutStore.resetLayout();
                loadInstalledAppsAsync(false);
            }
        }, jumpToWallpaper);
    }

    private void pickCustomWallpaper() {
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("image/*");
            startActivityForResult(intent, REQ_PICK_WALLPAPER);
        } catch (Throwable t) {
            try {
                Intent fallback = new Intent(Intent.ACTION_GET_CONTENT);
                fallback.setType("image/*");
                startActivityForResult(Intent.createChooser(fallback, "Select Wallpaper"), REQ_PICK_WALLPAPER);
            } catch (Throwable ignored) {
                Toast.makeText(this, "No gallery app found", Toast.LENGTH_SHORT).show();
            }
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PICK_WALLPAPER && resultCode == RESULT_OK && data != null && data.getData() != null) {
            final Uri uri = data.getData();
            bg.execute(new Runnable() {
                @Override public void run() {
                    final String saved = WallpaperHelper.saveCustomWallpaper(MainActivity.this, uri);
                    mainHandler.post(new Runnable() {
                        @Override public void run() {
                            if (saved != null) {
                                prefs.setCustomWallpaperPath(saved);
                                prefs.setWallpaperId("custom");
                                sound.playClearMode();
                                loadWallpaperAsync();
                                Toast.makeText(MainActivity.this, "Custom wallpaper applied!", Toast.LENGTH_SHORT).show();
                            } else {
                                Toast.makeText(MainActivity.this, "Could not load selected image", Toast.LENGTH_SHORT).show();
                            }
                        }
                    });
                }
            });
        }
    }

    private void pulseView(View v) {
        v.animate().scaleX(0.89f).scaleY(0.89f).setDuration(80).withEndAction(new Runnable() {
            @Override public void run() {
                v.animate().scaleX(1f).scaleY(1f).setDuration(220)
                        .setInterpolator(new OvershootInterpolator(2.2f)).start();
            }
        }).start();
    }

    private void registerPkgReceiver() {
        try {
            IntentFilter f = new IntentFilter();
            f.addAction(Intent.ACTION_PACKAGE_ADDED);
            f.addAction(Intent.ACTION_PACKAGE_REMOVED);
            f.addAction(Intent.ACTION_PACKAGE_REPLACED);
            f.addDataScheme("package");
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(pkgReceiver, f, Context.RECEIVER_EXPORTED);
            } else {
                registerReceiver(pkgReceiver, f);
            }
        } catch (Throwable ignored) {}
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (prefs.isDepthEffect()) depthSensor.start();
        mainHandler.removeCallbacks(clockTicker);
        mainHandler.post(clockTicker);
        if (clockWidget != null) clockWidget.invalidate();
    }

    @Override
    protected void onPause() {
        super.onPause();
        depthSensor.stop();
        mainHandler.removeCallbacks(clockTicker);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        try { unregisterReceiver(pkgReceiver); } catch (Throwable ignored) {}
        try { bg.shutdownNow(); } catch (Throwable ignored) {}
    }

    @Override
    public void onBackPressed() {
        if ((controlOverlay != null && controlOverlay.getParent() != null)
                || (searchOverlay != null && searchOverlay.getParent() != null)
                || (folderOverlay != null && folderOverlay.getParent() != null)) {
            closeOverlays();
            return;
        }
        if (currentPage != 0) {
            sound.playSwipe();
            animateToPage(0);
        }
        // Launcher stays alive on Home press/Back press
    }

    private int dp(float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private int getStatusBarHeight() {
        int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
        return id > 0 ? getResources().getDimensionPixelSize(id) : dp(28);
    }

    private int getNavBarHeight() {
        int id = getResources().getIdentifier("navigation_bar_height", "dimen", "android");
        return id > 0 ? getResources().getDimensionPixelSize(id) : dp(20);
    }

    /**
     * Custom smooth horizontal paging container with velocity fling and gesture forwarding.
     */
    private class PageTouchFrame extends FrameLayout {
        private float downX, downY;
        private boolean dragging = false;
        private VelocityTracker vt;
        private final int slop = dp(10);

        PageTouchFrame(Context ctx) {
            super(ctx);
        }

        @Override
        public boolean onInterceptTouchEvent(MotionEvent ev) {
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = ev.getX();
                    downY = ev.getY();
                    dragging = false;
                    if (vt != null) vt.recycle();
                    vt = VelocityTracker.obtain();
                    vt.addMovement(ev);
                    break;
                case MotionEvent.ACTION_MOVE:
                    if (vt != null) vt.addMovement(ev);
                    float dx = Math.abs(ev.getX() - downX);
                    float dy = Math.abs(ev.getY() - downY);
                    if (dx > slop && dx > dy * 1.15f && pageViews.size() > 1) {
                        dragging = true;
                        return true;
                    }
                    if (dy > dp(42) && dy > dx * 1.6f) {
                        return true;
                    }
                    break;
            }
            return false;
        }

        @Override
        public boolean onTouchEvent(MotionEvent ev) {
            bgGestures.onTouchEvent(ev);
            if (vt == null) vt = VelocityTracker.obtain();
            vt.addMovement(ev);
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_MOVE:
                    if (dragging || Math.abs(ev.getX() - downX) > slop) {
                        dragging = true;
                        float dx = ev.getX() - downX;
                        // Soft elastic resistance on edges
                        if ((currentPage == 0 && dx > 0) || (currentPage == pageViews.size() - 1 && dx < 0)) {
                            dx *= 0.28f;
                        }
                        dragOffsetPx = dx;
                        updatePageTransforms(dx);
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (dragging) {
                        vt.computeCurrentVelocity(1000);
                        float vx = vt.getXVelocity();
                        float dx = ev.getX() - downX;
                        int next = currentPage;
                        if (dx < -pageWidth * 0.24f || vx < -550f) next++;
                        else if (dx > pageWidth * 0.24f || vx > 550f) next--;
                        next = Math.max(0, Math.min(pageViews.size() - 1, next));
                        if (next != currentPage) sound.playSwipe();
                        animateToPage(next);
                        dragging = false;
                    }
                    if (vt != null) { vt.recycle(); vt = null; }
                    return true;
            }
            return true;
        }
    }
}
