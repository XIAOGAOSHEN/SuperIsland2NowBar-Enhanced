package io.github.aragamiz.superisland2nowbar.phone;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.app.NotificationManager;
import android.app.LocaleManager;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.LocaleList;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class MainActivity extends Activity {
    private static final int REQUEST_APP_PERMISSIONS = 0x5349;
    private static final String KEY_ONBOARDING_SHOWN = "onboarding_shown";
    private static final String UI_PREFS = "si2nb_ui_preferences";
    private static final String KEY_THEME_MODE = "theme_mode";
    private static final String KEY_DYNAMIC_COLOR = "dynamic_color";
    private static final String KEY_APP_LANGUAGE = "app_language";
    private static final String STATE_CURRENT_PAGE = "ui_current_page";
    private static final String PAGE_HOME = "home";
    private static final String PAGE_GENERAL = "general";
    private static final String PAGE_CHAT = "chat";
    private static final String PAGE_APPEARANCE = "appearance";
    private static final String PAGE_DEBUG = "debug";
    private static final String PAGE_ABOUT = "about";

    // Tonal surface roles for a Material 3-inspired, borderless interface.
    private int C_BG, C_CARD, C_CARD_BORDER, C_SUB, C_ACCENT, C_GREEN, C_AMBER;
    private int C_SURFACE_ALT, C_CARD_HIGH, C_ON_SURFACE, C_ON_PRIMARY, C_TONAL, C_ERROR;
    private boolean darkTheme = true;
    private String currentPage = PAGE_HOME;

    private TextView statusTitleView;
    private TextView statusSubView;
    private View statusDot;
    private TextView nlsPermBtn;
    private Button permReqBtn;
    private TextView logoExtBtn;
    private TextView logoMonoBtn;
    private TextView chatSummaryView;
    private TextView chatModeKeywordBtn;
    private TextView chatModeAllBtn;
    private Switch chatTimeSwitch;
    private TextView debugHeaderToggle;
    private LinearLayout debugBody;
    private Switch pushWatchSwitch;
    private boolean debugExpanded = false;

    private int selectedWebSceneIdx = 0;
    private int webDemoProgress = 75;
    private Button webPickBtn;
    private TextView webProgLabel;
    private SeekBar webProgSeek;
    private long lastSeekPushMs = 0L;

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(wrapLegacyLocale(newBase));
    }

    private static Context wrapLegacyLocale(Context base) {
        if (Build.VERSION.SDK_INT >= 33) return base;
        SharedPreferences prefs = base.getSharedPreferences(UI_PREFS, MODE_PRIVATE);
        String tag = prefs.getString(KEY_APP_LANGUAGE, "system");
        if (tag == null || "system".equals(tag)) return base;
        Locale locale = Locale.forLanguageTag(tag);
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.setLocale(locale);
        config.setLayoutDirection(locale);
        return base.createConfigurationContext(config);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        applyAppearance();
        startBluetoothServiceIfPermitted();
        currentPage = savedInstanceState == null ? PAGE_HOME
                : savedInstanceState.getString(STATE_CURRENT_PAGE, PAGE_HOME);
        showPage(currentPage);
        maybeShowOnboarding();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        outState.putString(STATE_CURRENT_PAGE, currentPage);
        super.onSaveInstanceState(outState);
    }

    @Override
    public void onBackPressed() {
        if (!PAGE_HOME.equals(currentPage)) {
            showPage(PAGE_HOME);
            return;
        }
        super.onBackPressed();
    }

    private SharedPreferences uiPrefs() {
        return getSharedPreferences(UI_PREFS, MODE_PRIVATE);
    }

    private int systemColor(String name, int fallback) {
        if (Build.VERSION.SDK_INT < 31) return fallback;
        int id = getResources().getIdentifier(name, "color", "android");
        if (id == 0) return fallback;
        try {
            return getResources().getColor(id);
        } catch (RuntimeException ignored) {
            return fallback;
        }
    }

    private int resolveSystemAccent(int fallback) {
        if (Build.VERSION.SDK_INT < 31) return fallback;
        try {
            android.util.TypedValue value = new android.util.TypedValue();
            if (getTheme().resolveAttribute(android.R.attr.colorAccent, value, true)) {
                if (value.resourceId != 0) return getResources().getColor(value.resourceId);
                return value.data;
            }
        } catch (RuntimeException ignored) {
            // Some vendor builds do not expose a usable dynamic accent.
        }
        return fallback;
    }

    private void applyAppearance() {
        SharedPreferences prefs = uiPrefs();
        String mode = prefs.getString(KEY_THEME_MODE, "system");
        boolean systemDark = (getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        darkTheme = "dark".equals(mode) || (!"light".equals(mode) && systemDark);

        if (darkTheme) {
            C_BG = 0xFF141218; C_CARD = 0xFF1D1B20; C_SURFACE_ALT = 0xFF211F26;
            C_CARD_HIGH = 0xFF2B2930; C_SUB = 0xFFCAC4D0; C_ACCENT = 0xFFD0BCFF;
            C_ON_SURFACE = 0xFFE6E1E9; C_ON_PRIMARY = 0xFF381E72; C_TONAL = 0xFF4A4458;
            C_GREEN = 0xFF81C995; C_AMBER = 0xFFFFD18A; C_ERROR = 0xFFF2B8B5;
        } else {
            C_BG = 0xFFF7F2FA; C_CARD = 0xFFF2ECF4; C_SURFACE_ALT = 0xFFEEE8F0;
            C_CARD_HIGH = 0xFFE8E1EA; C_SUB = 0xFF49454F; C_ACCENT = 0xFF6750A4;
            C_ON_SURFACE = 0xFF211F26; C_ON_PRIMARY = 0xFFFFFFFF; C_TONAL = 0xFFEADDFF;
            C_GREEN = 0xFF267548; C_AMBER = 0xFF8B5000; C_ERROR = 0xFFB3261E;
        }
        C_CARD_BORDER = 0;

        if (Build.VERSION.SDK_INT >= 31 && prefs.getBoolean(KEY_DYNAMIC_COLOR, false)) {
            C_BG = systemColor(darkTheme ? "system_neutral1_900" : "system_neutral1_10", C_BG);
            C_CARD = systemColor(darkTheme ? "system_neutral1_800" : "system_neutral1_50", C_CARD);
            C_SURFACE_ALT = systemColor(darkTheme ? "system_neutral1_700" : "system_neutral1_100", C_SURFACE_ALT);
            C_CARD_HIGH = systemColor(darkTheme ? "system_neutral1_600" : "system_neutral1_200", C_CARD_HIGH);
            C_SUB = systemColor(darkTheme ? "system_neutral2_200" : "system_neutral2_700", C_SUB);
            C_ACCENT = resolveSystemAccent(C_ACCENT);
            C_ON_PRIMARY = darkTheme ? 0xFF24143F : 0xFFFFFFFF;
            C_TONAL = systemColor(darkTheme ? "system_neutral2_700" : "system_neutral2_100", C_TONAL);
        }

        if (getWindow() != null) {
            getWindow().setStatusBarColor(C_BG);
            getWindow().setNavigationBarColor(C_BG);
            View decor = getWindow().getDecorView();
            int flags = decor.getSystemUiVisibility();
            int lightFlags = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            decor.setSystemUiVisibility(darkTheme ? (flags & ~lightFlags) : (flags | lightFlags));
        }
    }

    private int dialogTheme() {
        return darkTheme ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert;
    }

    private void showPage(String page) {
        currentPage = page == null ? PAGE_HOME : page;
        statusTitleView = null; statusSubView = null; statusDot = null; nlsPermBtn = null; permReqBtn = null;
        logoExtBtn = null; logoMonoBtn = null; chatSummaryView = null; chatModeKeywordBtn = null;
        chatModeAllBtn = null; chatTimeSwitch = null; debugHeaderToggle = null; debugBody = null;
        pushWatchSwitch = null; webPickBtn = null; webProgLabel = null; webProgSeek = null;

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(C_BG);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(18), dp(20), dp(36));

        if (PAGE_HOME.equals(currentPage)) {
            buildHeader(root);
            TextView title = new TextView(this);
            title.setText(R.string.home_title);
            title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 28);
            title.setTypeface(Typeface.DEFAULT_BOLD);
            title.setTextColor(C_ON_SURFACE);
            title.setPadding(dp(2), dp(8), dp(2), dp(2));
            root.addView(title);
            TextView subtitle = new TextView(this);
            subtitle.setText(R.string.home_subtitle);
            subtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            subtitle.setTextColor(C_SUB);
            subtitle.setPadding(dp(2), 0, dp(2), dp(14));
            root.addView(subtitle);
            buildConnectionCard(root);
            buildHomeNavigationCard(root);
        } else {
            int titleRes = R.string.nav_general_title, subtitleRes = R.string.nav_general_desc;
            if (PAGE_CHAT.equals(currentPage)) {
                titleRes = R.string.nav_chat_title; subtitleRes = R.string.nav_chat_desc;
            } else if (PAGE_APPEARANCE.equals(currentPage)) {
                titleRes = R.string.appearance_title; subtitleRes = R.string.appearance_subtitle;
            } else if (PAGE_DEBUG.equals(currentPage)) {
                titleRes = R.string.nav_debug_title; subtitleRes = R.string.nav_debug_desc;
            } else if (PAGE_ABOUT.equals(currentPage)) {
                titleRes = R.string.nav_about_title; subtitleRes = R.string.nav_about_desc;
            }
            addPageHeader(root, titleRes, subtitleRes);
            if (PAGE_GENERAL.equals(currentPage)) buildGeneralAndLogoCard(root);
            else if (PAGE_CHAT.equals(currentPage)) buildChatRuleCard(root);
            else if (PAGE_APPEARANCE.equals(currentPage)) buildAppearancePage(root);
            else if (PAGE_DEBUG.equals(currentPage)) buildDebugCard(root);
            else if (PAGE_ABOUT.equals(currentPage)) buildUpdateAndAboutCard(root);
            else {
                currentPage = PAGE_HOME;
                buildHeader(root);
                buildConnectionCard(root);
                buildHomeNavigationCard(root);
            }
        }
        scroll.addView(root);
        setContentView(scroll);
        refresh();
    }

    private void addPageHeader(LinearLayout root, int titleRes, int subtitleRes) {
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(0, dp(2), 0, dp(20));
        TextView back = new TextView(this);
        back.setText("‹"); back.setTextSize(TypedValue.COMPLEX_UNIT_SP, 34);
        back.setGravity(Gravity.CENTER); back.setTextColor(C_ON_SURFACE);
        back.setBackground(roundBg(C_SURFACE_ALT, 0, dp(99)));
        LinearLayout.LayoutParams backLp = new LinearLayout.LayoutParams(dp(46), dp(46));
        backLp.rightMargin = dp(14); back.setLayoutParams(backLp);
        back.setOnClickListener(v -> showPage(PAGE_HOME));
        header.addView(back);

        LinearLayout labels = new LinearLayout(this);
        labels.setOrientation(LinearLayout.VERTICAL);
        labels.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView title = new TextView(this);
        title.setText(titleRes); title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 23);
        title.setTypeface(Typeface.DEFAULT_BOLD); title.setTextColor(C_ON_SURFACE);
        labels.addView(title);
        TextView subtitle = new TextView(this);
        subtitle.setText(subtitleRes); subtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        subtitle.setTextColor(C_SUB); subtitle.setPadding(0, dp(3), 0, 0);
        labels.addView(subtitle);
        header.addView(labels); root.addView(header);
    }

    private void buildHomeNavigationCard(LinearLayout root) {
        LinearLayout card = makeCard();
        addNavigationRow(card,R.string.nav_general_title,R.string.nav_general_desc,()->showPage(PAGE_GENERAL),true);
        addNavigationRow(card,R.string.nav_chat_title,R.string.nav_chat_desc,()->showPage(PAGE_CHAT),true);
        addNavigationRow(card,R.string.nav_appearance_title,R.string.nav_appearance_desc,()->showPage(PAGE_APPEARANCE),true);
        addNavigationRow(card,R.string.nav_debug_title,R.string.nav_debug_desc,()->showPage(PAGE_DEBUG),true);
        addNavigationRow(card,R.string.nav_about_title,R.string.nav_about_desc,()->showPage(PAGE_ABOUT),false);
        root.addView(card);
    }

    private void addNavigationRow(LinearLayout parent,int titleRes,int subtitleRes,Runnable action,boolean dividerAfter) {
        LinearLayout row=new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL); row.setPadding(dp(4),dp(12),dp(2),dp(12));
        row.setMinimumHeight(dp(68)); row.setOnClickListener(v->action.run());
        LinearLayout labels=new LinearLayout(this); labels.setOrientation(LinearLayout.VERTICAL);
        labels.setLayoutParams(new LinearLayout.LayoutParams(0,LinearLayout.LayoutParams.WRAP_CONTENT,1f));
        TextView title=new TextView(this); title.setText(titleRes); title.setTextSize(TypedValue.COMPLEX_UNIT_SP,15);
        title.setTypeface(Typeface.DEFAULT_BOLD); title.setTextColor(C_ON_SURFACE); labels.addView(title);
        TextView subtitle=new TextView(this); subtitle.setText(subtitleRes); subtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP,12);
        subtitle.setTextColor(C_SUB); subtitle.setPadding(0,dp(3),0,0); labels.addView(subtitle);
        row.addView(labels);
        TextView arrow=new TextView(this); arrow.setText("›"); arrow.setTextSize(TypedValue.COMPLEX_UNIT_SP,27);
        arrow.setTextColor(C_SUB); row.addView(arrow); parent.addView(row);
        if(dividerAfter){ View line=new View(this); line.setBackgroundColor(C_CARD_HIGH);
            parent.addView(line,new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,dp(1))); }
    }

    private void buildAppearancePage(LinearLayout root) {
        SharedPreferences prefs=uiPrefs();
        LinearLayout themeCard=makeCard(); themeCard.addView(sectionHeader(getString(R.string.theme_section)));
        RadioGroup themeGroup=new RadioGroup(this); themeGroup.setOrientation(RadioGroup.VERTICAL);
        String selectedTheme=prefs.getString(KEY_THEME_MODE,"system");
        addRadioOption(themeGroup,R.string.theme_system,"system",selectedTheme);
        addRadioOption(themeGroup,R.string.theme_light,"light",selectedTheme);
        addRadioOption(themeGroup,R.string.theme_dark,"dark",selectedTheme);
        themeGroup.setOnCheckedChangeListener((group,id)->{
            View chosen=group.findViewById(id); if(chosen==null)return;
            String value=String.valueOf(chosen.getTag());
            if(value.equals(uiPrefs().getString(KEY_THEME_MODE,"system")))return;
            uiPrefs().edit().putString(KEY_THEME_MODE,value).apply();
            applyAppearance(); showPage(PAGE_APPEARANCE);
        });
        themeCard.addView(themeGroup); root.addView(themeCard);

        LinearLayout colorCard=makeCard();
        TextView colorDesc=new TextView(this); colorDesc.setText(R.string.dynamic_color_desc);
        colorDesc.setTextSize(TypedValue.COMPLEX_UNIT_SP,12); colorDesc.setTextColor(C_SUB);
        colorDesc.setPadding(0,0,0,dp(8)); colorCard.addView(colorDesc);
        Switch dynamicColorSwitch = makeSwitchRow(colorCard,getString(R.string.dynamic_color_title),null,
                prefs.getBoolean(KEY_DYNAMIC_COLOR,false),(button,checked)->{
                    uiPrefs().edit().putBoolean(KEY_DYNAMIC_COLOR,checked).apply();
                    applyAppearance(); showPage(PAGE_APPEARANCE);
                });
        // Dynamic system palettes are available from Android 12 (API 31).
        dynamicColorSwitch.setEnabled(Build.VERSION.SDK_INT >= 31);
        root.addView(colorCard);

        LinearLayout languageCard=makeCard(); languageCard.addView(sectionHeader(getString(R.string.language_section)));
        TextView languageDesc=new TextView(this); languageDesc.setText(R.string.language_desc);
        languageDesc.setTextSize(TypedValue.COMPLEX_UNIT_SP,12); languageDesc.setTextColor(C_SUB);
        languageDesc.setPadding(0,0,0,dp(8)); languageCard.addView(languageDesc);
        RadioGroup languageGroup=new RadioGroup(this); languageGroup.setOrientation(RadioGroup.VERTICAL);
        String language=prefs.getString(KEY_APP_LANGUAGE,"system");
        addRadioOption(languageGroup,R.string.language_system,"system",language);
        addRadioOption(languageGroup,R.string.language_english,"en",language);
        addRadioOption(languageGroup,R.string.language_zh_cn,"zh-CN",language);
        addRadioOption(languageGroup,R.string.language_zh_tw,"zh-TW",language);
        addRadioOption(languageGroup,R.string.language_japanese,"ja",language);
        languageGroup.setOnCheckedChangeListener((group,id)->{
            View chosen=group.findViewById(id); if(chosen==null)return;
            String value=String.valueOf(chosen.getTag());
            if(value.equals(uiPrefs().getString(KEY_APP_LANGUAGE,"system")))return;
            uiPrefs().edit().putString(KEY_APP_LANGUAGE,value).apply();
            if(Build.VERSION.SDK_INT>=33){
                LocaleManager manager=getSystemService(LocaleManager.class);
                if(manager!=null)manager.setApplicationLocales("system".equals(value)
                        ?LocaleList.getEmptyLocaleList():LocaleList.forLanguageTags(value));
            } else recreate();
        });
        languageCard.addView(languageGroup); root.addView(languageCard);
    }

    private void addRadioOption(RadioGroup group,int labelRes,String value,String selected){
        RadioButton option=new RadioButton(this); option.setId(View.generateViewId());
        option.setText(labelRes); option.setTextSize(TypedValue.COMPLEX_UNIT_SP,14);
        option.setTextColor(C_ON_SURFACE); option.setTag(value); option.setPadding(0,dp(5),0,dp(5));
        option.setButtonTintList(new ColorStateList(
                new int[][]{{android.R.attr.state_checked},{-android.R.attr.state_checked}},
                new int[]{C_ACCENT,C_SUB}));
        option.setChecked(value.equals(selected)); group.addView(option);
    }


    private void buildHeader(LinearLayout root) {
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(4), 0, dp(4), dp(14));

        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        left.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView title = new TextView(this);
        title.setText(R.string.app_name);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(C_ON_SURFACE);
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        left.addView(title);

        TextView verBadge = new TextView(this);
        verBadge.setText("v" + GitHubUpdater.getDisplayVersion(this));
        verBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        verBadge.setTypeface(Typeface.DEFAULT_BOLD);
        verBadge.setTextColor(C_ACCENT);
        verBadge.setSingleLine(true);
        verBadge.setPadding(dp(8), dp(2), dp(8), dp(2));
        verBadge.setBackground(roundBg(C_TONAL,0,dp(99)));
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        vlp.topMargin = dp(4);
        verBadge.setLayoutParams(vlp);
        left.addView(verBadge);

        TextView sub = new TextView(this);
        sub.setText(R.string.subtitle_hero);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        sub.setTextColor(C_SUB);
        sub.setPadding(0, dp(3), 0, 0);
        left.addView(sub);
        top.addView(left);

        nlsPermBtn = new TextView(this);
        nlsPermBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        nlsPermBtn.setTypeface(Typeface.DEFAULT_BOLD);
        nlsPermBtn.setPadding(dp(10), dp(6), dp(10), dp(6));
        nlsPermBtn.setOnClickListener(v -> openNotificationAccessSettings());
        top.addView(nlsPermBtn);

        root.addView(top);
    }

    private void buildConnectionCard(LinearLayout root) {
        LinearLayout card = makeCard();
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        statusDot = new View(this);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(10), dp(10));
        dlp.rightMargin = dp(8);
        statusDot.setLayoutParams(dlp);
        row.addView(statusDot);

        statusTitleView = new TextView(this);
        statusTitleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        statusTitleView.setTypeface(Typeface.DEFAULT_BOLD);
        statusTitleView.setTextColor(C_ON_SURFACE);
        row.addView(statusTitleView);
        card.addView(row);

        statusSubView = new TextView(this);
        statusSubView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        statusSubView.setTextColor(C_SUB);
        statusSubView.setPadding(0, dp(6), 0, dp(12));
        card.addView(statusSubView);

        LinearLayout btns = new LinearLayout(this);
        btns.setOrientation(LinearLayout.HORIZONTAL);
        btns.addView(makeActionBtn(getString(R.string.btn_sync_now), true, () -> {
            SuperIslandListenerService.syncAllToWatch();
            toast(getString(R.string.toast_sync_triggered));
        }), rowWeightLp(0, dp(6)));

        btns.addView(makeActionBtn(getString(R.string.btn_bt_ping), false, () -> {
            try {
                JSONObject obj = new JSONObject();
                obj.put("type", "ping");
                obj.put("ts", System.currentTimeMillis());
                RfcommServerService.sendJson(obj);
                toast(getString(R.string.toast_ping_sent));
            } catch (Exception ignored) {}
        }), rowWeightLp(dp(6), 0));

        card.addView(btns);

        permReqBtn = makeActionBtn(getString(R.string.btn_grant_permissions), true, this::requestAppPermissions);
        permReqBtn.setBackground(roundBg(C_TONAL, 0, dp(12)));
        permReqBtn.setTextColor(C_AMBER);
        LinearLayout.LayoutParams prlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        prlp.topMargin = dp(8);
        card.addView(permReqBtn, prlp);

        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        row2.setPadding(0, dp(8), 0, 0);

        Button clearWatchBtn = makeActionBtn(getString(R.string.btn_clear_watch), false, this::clearAllWithFeedback);
        clearWatchBtn.setTextColor(C_ERROR);
        row2.addView(clearWatchBtn, rowWeightLp(0, dp(6)));

        Button guideBtn = makeActionBtn(getString(R.string.btn_watch_setup_guide), false, () -> showOnboardingDialog(true));
        guideBtn.setTextColor(C_ACCENT);
        row2.addView(guideBtn, rowWeightLp(dp(6), 0));

        card.addView(row2);

        root.addView(card);
    }

    private void clearAllWithFeedback() {
        boolean sentNow = PhoneIslandDemo.stopAllAndClear(this, true);
        toast(getString(sentNow ? R.string.toast_stopped_clear : R.string.toast_stopped_queued));
        refresh();
    }

    private void buildGeneralAndLogoCard(LinearLayout root) {
        LinearLayout card = makeCard();
        card.addView(sectionHeader(getString(R.string.sec_general_logo)));

        makeSwitchRow(card, getString(R.string.sw_auto_forward),
                getString(R.string.sw_auto_forward_desc),
                SuperIslandListenerService.isAutoForwardEnabled(this), (btn, checked) -> {
                    SuperIslandListenerService.setAutoForwardEnabled(this, checked);
                    toast(getString(checked ? R.string.toast_auto_on : R.string.toast_auto_off));
                    refresh();
                });

        makeSwitchRow(card, getString(R.string.sw_media_island),
                getString(R.string.sw_media_island_desc),
                ChatIslandRuleEngine.isMediaEnabled(this), (btn, checked) -> {
                    ChatIslandRuleEngine.setMediaEnabled(this, checked);
                    MediaIslandBridge.refreshNow(true);
                    toast(getString(checked ? R.string.toast_media_on : R.string.toast_media_off));
                    refresh();
                });

        makeSwitchRow(card, getString(R.string.sw_clear_phone),
                getString(R.string.sw_clear_phone_desc),
                ChatIslandRuleEngine.isClearPhoneOnWatchDismiss(this), (btn, checked) -> {
                    ChatIslandRuleEngine.setClearPhoneOnWatchDismiss(this, checked);
                    refresh();
                });

        TextView logoLbl = new TextView(this);
        logoLbl.setText(R.string.lbl_logo_mode);
        logoLbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        logoLbl.setTextColor(C_ON_SURFACE);
        logoLbl.setPadding(0, dp(10), 0, dp(6));
        card.addView(logoLbl);

        LinearLayout seg = new LinearLayout(this);
        seg.setOrientation(LinearLayout.HORIZONTAL);
        seg.setPadding(dp(3), dp(3), dp(3), dp(3));
        seg.setBackground(roundBg(C_SURFACE_ALT,0,dp(99)));

        logoExtBtn = makeSegBtn(getString(R.string.btn_logo_extracted), () -> {
            ChatIslandRuleEngine.setLogoMode(this, "extracted");
            toast(getString(R.string.toast_logo_extracted));
            SuperIslandListenerService.syncAllToWatch();
            refresh();
        });
        logoMonoBtn = makeSegBtn(getString(R.string.btn_logo_monogram), () -> {
            ChatIslandRuleEngine.setLogoMode(this, "monogram");
            toast(getString(R.string.toast_logo_monogram));
            SuperIslandListenerService.syncAllToWatch();
            refresh();
        });
        seg.addView(logoExtBtn, rowWeightLp(0, dp(2)));
        seg.addView(logoMonoBtn, rowWeightLp(dp(2), 0));
        card.addView(seg);

        root.addView(card);
    }

    private void buildChatRuleCard(LinearLayout root) {
        LinearLayout card = makeCard();
        card.addView(sectionHeader(getString(R.string.sec_chat_rule)));

        chatSummaryView = new TextView(this);
        chatSummaryView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        chatSummaryView.setTextColor(C_ACCENT);
        chatSummaryView.setPadding(0, 0, 0, dp(6));
        card.addView(chatSummaryView);

        makeSwitchRow(card, getString(R.string.sw_chat_enable),
                getString(R.string.sw_chat_enable_desc),
                ChatIslandRuleEngine.isChatEnabled(this), (btn, checked) -> {
                    ChatIslandRuleEngine.setChatEnabled(this, checked);
                    refresh();
                });

        TextView modeLbl = new TextView(this);
        modeLbl.setText(R.string.lbl_chat_mode);
        modeLbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        modeLbl.setTextColor(C_ON_SURFACE);
        modeLbl.setPadding(0, dp(10), 0, dp(6));
        card.addView(modeLbl);

        LinearLayout seg = new LinearLayout(this);
        seg.setOrientation(LinearLayout.HORIZONTAL);
        seg.setPadding(dp(3), dp(3), dp(3), dp(3));
        seg.setBackground(roundBg(C_SURFACE_ALT, C_CARD_BORDER, dp(99)));
        chatModeKeywordBtn = makeSegBtn(getString(R.string.btn_chat_kw), () -> {
            ChatIslandRuleEngine.setChatMode(this, ChatIslandRuleEngine.MODE_KEYWORD);
            refresh();
        });
        chatModeAllBtn = makeSegBtn(getString(R.string.btn_chat_all), () -> {
            ChatIslandRuleEngine.setChatMode(this, ChatIslandRuleEngine.MODE_ALL);
            refresh();
        });
        seg.addView(chatModeKeywordBtn, rowWeightLp(0, dp(2)));
        seg.addView(chatModeAllBtn, rowWeightLp(dp(2), 0));
        card.addView(seg);

        chatTimeSwitch = makeSwitchRow(card, getString(R.string.sw_chat_time),
                getString(R.string.sw_chat_time_desc),
                ChatIslandRuleEngine.isMatchTimeEnabled(this), (btn, checked) -> {
                    ChatIslandRuleEngine.setMatchTimeEnabled(this, checked);
                    refresh();
                });

        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        row1.setPadding(0, dp(10), 0, 0);
        row1.addView(makeActionBtn(getString(R.string.btn_kw_allow), false, this::showKeywordConfigDialog), rowWeightLp(0, dp(6)));
        row1.addView(makeActionBtn(getString(R.string.btn_kw_block), false, this::showExcludeConfigDialog), rowWeightLp(dp(6), 0));
        card.addView(row1);

        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        row2.setPadding(0, dp(8), 0, 0);
        row2.addView(makeActionBtn(getString(R.string.btn_target_apps), false, this::showTargetAppsDialog), rowWeightLp(0, dp(6)));
        row2.addView(makeActionBtn(getString(R.string.btn_auto_expire), false, this::showExpireDialog), rowWeightLp(dp(6), 0));
        card.addView(row2);

        root.addView(card);
    }

    private void buildDebugCard(LinearLayout root) {
        LinearLayout card = makeCard();
        debugHeaderToggle = new TextView(this);
        debugHeaderToggle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        debugHeaderToggle.setTypeface(Typeface.DEFAULT_BOLD);
        debugHeaderToggle.setTextColor(C_ON_SURFACE);
        debugHeaderToggle.setPadding(0, dp(2), 0, dp(2));
        debugHeaderToggle.setOnClickListener(v -> {
            debugExpanded = !debugExpanded;
            updateDebugVisibility();
        });
        card.addView(debugHeaderToggle);

        debugBody = new LinearLayout(this);
        debugBody.setOrientation(LinearLayout.VERTICAL);
        debugBody.setPadding(0, dp(10), 0, 0);

        pushWatchSwitch = makeSwitchRow(debugBody, getString(R.string.sw_demo_push),
                getString(R.string.sw_demo_push_desc), true, null);

        // Full 20-Scenario Web Prototype Demo Picker + Live SeekBar Progress Tuner
        LinearLayout webBox = new LinearLayout(this);
        webBox.setOrientation(LinearLayout.VERTICAL);
        webBox.setPadding(dp(12), dp(10), dp(12), dp(10));
        webBox.setBackground(roundBg(C_SURFACE_ALT,0,dp(18)));
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        wlp.bottomMargin = dp(8);
        webBox.setLayoutParams(wlp);

        TextView webHdr = new TextView(this);
        webHdr.setText(R.string.dbg_web_demo_title);
        webHdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        webHdr.setTypeface(Typeface.DEFAULT_BOLD);
        webHdr.setTextColor(C_ACCENT);
        webHdr.setPadding(0, 0, 0, dp(6));
        webBox.addView(webHdr);

        webPickBtn = makeActionBtn("", false, this::showWebScenePicker);
        webBox.addView(webPickBtn);

        webProgLabel = new TextView(this);
        webProgLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        webProgLabel.setTextColor(C_SUB);
        webProgLabel.setPadding(0, dp(8), 0, dp(2));
        webBox.addView(webProgLabel);

        webProgSeek = new SeekBar(this);
        webProgSeek.setMax(100);
        webProgSeek.setProgress(webDemoProgress);
        webProgSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                webDemoProgress = progress;
                updateWebDemoLabels();
                long now = System.currentTimeMillis();
                if (fromUser && (now - lastSeekPushMs) >= 180L) {
                    lastSeekPushMs = now;
                    WebSceneDemos.pushScene(MainActivity.this, selectedWebSceneIdx, webDemoProgress, pushWatchSwitch.isChecked());
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar sb) {}

            @Override
            public void onStopTrackingTouch(SeekBar sb) {
                WebSceneDemos.pushScene(MainActivity.this, selectedWebSceneIdx, webDemoProgress, pushWatchSwitch.isChecked());
            }
        });
        webBox.addView(webProgSeek);

        Button pushWebBtn = makeActionBtn(getString(R.string.dbg_push_web_demo), true, () ->
                WebSceneDemos.pushScene(this, selectedWebSceneIdx, webDemoProgress, pushWatchSwitch.isChecked()));
        LinearLayout.LayoutParams pwlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        pwlp.topMargin = dp(6);
        webBox.addView(pushWebBtn, pwlp);
        debugBody.addView(webBox);

        addDebugDemoBtn(debugBody, getString(R.string.demo_meituan), () -> startSim("meituan"));
        addDebugDemoBtn(debugBody, getString(R.string.demo_didi), () -> startSim("didi"));
        addDebugDemoBtn(debugBody, getString(R.string.demo_amap), () -> startSim("amap"));
        addDebugDemoBtn(debugBody, getString(R.string.demo_jd), () -> startSim("jd"));
        addDebugDemoBtn(debugBody, getString(R.string.demo_taobao), () -> startSim("taobao"));
        addDebugDemoBtn(debugBody, getString(R.string.demo_countdown), () -> startSim("countdown"));
        addDebugDemoBtn(debugBody, getString(R.string.demo_chat_test), this::showChatRuleTesterDialog);

        addDebugDemoBtn(debugBody, getString(R.string.demo_stop_all), this::clearAllWithFeedback);

        addDebugDemoBtn(debugBody, getString(R.string.demo_export_log), () -> {
            String path = FileLogger.exportToDownload(this);
            toast(path != null ? getString(R.string.toast_log_saved, path) : getString(R.string.toast_no_log));
        });

        card.addView(debugBody);
        root.addView(card);
        updateDebugVisibility();
        updateWebDemoLabels();
    }

    private void showWebScenePicker() {
        CharSequence[] items = new CharSequence[WebSceneDemos.SCENES.length];
        for (int i = 0; i < WebSceneDemos.SCENES.length; i++) {
            WebSceneDemos.Scene s = WebSceneDemos.SCENES[i];
            items[i] = (i + 1) + ". " + s.label;
        }
        new AlertDialog.Builder(this, dialogTheme())
                .setTitle(R.string.dbg_web_demo_title)
                .setSingleChoiceItems(items, selectedWebSceneIdx, (d, which) -> {
                    selectedWebSceneIdx = which;
                    WebSceneDemos.Scene s = WebSceneDemos.SCENES[which];
                    webDemoProgress = s.defaultProgress >= 0 ? s.defaultProgress : 50;
                    webProgSeek.setProgress(webDemoProgress);
                    updateWebDemoLabels();
                    WebSceneDemos.pushScene(this, selectedWebSceneIdx, webDemoProgress, pushWatchSwitch.isChecked());
                    d.dismiss();
                })
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private void updateWebDemoLabels() {
        WebSceneDemos.Scene s = WebSceneDemos.SCENES[selectedWebSceneIdx];
        webPickBtn.setText(getString(R.string.dbg_pick_scene, s.label));
        boolean bounded = s.defaultProgress >= 0;
        webProgSeek.setEnabled(bounded);
        webProgLabel.setText(bounded
                ? getString(R.string.dbg_progress_fmt, webDemoProgress)
                : getString(R.string.dbg_progress_none));
    }

    private void buildUpdateAndAboutCard(LinearLayout root) {
        LinearLayout card = makeCard();
        card.addView(sectionHeader(getString(R.string.sec_update_about)));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.addView(makeActionBtn(getString(R.string.btn_check_update), true, this::runUpdateCheck), rowWeightLp(0, dp(6)));
        row.addView(makeActionBtn(getString(R.string.btn_about_fmt, GitHubUpdater.getDisplayVersion(this)),
                false, this::showAboutDialog), rowWeightLp(dp(6), 0));
        card.addView(row);

        root.addView(card);
    }

    private void updateDebugVisibility() {
        debugHeaderToggle.setText(debugExpanded ? R.string.debug_expanded : R.string.debug_collapsed);
        debugBody.setVisibility(debugExpanded ? View.VISIBLE : View.GONE);
    }

    private void showKeywordConfigDialog() {
        EditText input = makeDialogEditText(ChatIslandRuleEngine.getIncludeKeywordsRaw(this),
                getString(R.string.dlg_allow_hint));
        new AlertDialog.Builder(this, dialogTheme())
                .setTitle(R.string.dlg_allow_title)
                .setMessage(R.string.dlg_allow_msg)
                .setView(wrapDialogPadding(input))
                .setPositiveButton(R.string.btn_save, (d, w) -> {
                    ChatIslandRuleEngine.setIncludeKeywordsRaw(this, input.getText().toString());
                    refresh();
                })
                .setNeutralButton(R.string.btn_reset_default, (d, w) -> {
                    ChatIslandRuleEngine.setIncludeKeywordsRaw(this, ChatIslandRuleEngine.DEFAULT_INCLUDE_KEYWORDS);
                    ChatIslandRuleEngine.setMatchTimeEnabled(this, true);
                    refresh();
                    toast(getString(R.string.toast_reset_default));
                })
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private void showExcludeConfigDialog() {
        EditText input = makeDialogEditText(ChatIslandRuleEngine.getExcludeKeywordsRaw(this),
                getString(R.string.dlg_block_hint));
        new AlertDialog.Builder(this, dialogTheme())
                .setTitle(R.string.dlg_block_title)
                .setMessage(R.string.dlg_block_msg)
                .setView(wrapDialogPadding(input))
                .setPositiveButton(R.string.btn_save, (d, w) -> {
                    ChatIslandRuleEngine.setExcludeKeywordsRaw(this, input.getText().toString());
                    refresh();
                })
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private void showTargetAppsDialog() {
        Set<String> selected = new LinkedHashSet<>(ChatIslandRuleEngine.getTargetPackages(this));
        List<String> labels = new ArrayList<>();
        List<String> pkgs = new ArrayList<>();
        PackageManager pm = getPackageManager();
        for (ChatIslandRuleEngine.AppPreset p : ChatIslandRuleEngine.BUILTIN_PRESETS) {
            boolean installed = isInstalled(pm, p.pkg);
            labels.add(p.label + (installed ? getString(R.string.tag_installed) : "") + "\n" + p.pkg);
            pkgs.add(p.pkg);
        }
        for (String saved : selected) {
            if (!pkgs.contains(saved)) {
                labels.add(getString(R.string.tag_custom_app) + "\n" + saved);
                pkgs.add(saved);
            }
        }
        boolean[] checked = new boolean[pkgs.size()];
        for (int i = 0; i < pkgs.size(); i++) checked[i] = selected.contains(pkgs.get(i));

        new AlertDialog.Builder(this, dialogTheme())
                .setTitle(R.string.dlg_apps_title)
                .setMultiChoiceItems(labels.toArray(new CharSequence[0]), checked, (d, idx, isChecked) -> checked[idx] = isChecked)
                .setPositiveButton(R.string.btn_save, (d, w) -> {
                    Set<String> next = new LinkedHashSet<>();
                    for (int i = 0; i < pkgs.size(); i++) {
                        if (checked[i]) next.add(pkgs.get(i));
                    }
                    ChatIslandRuleEngine.setTargetPackages(this, next);
                    refresh();
                })
                .setNeutralButton(R.string.btn_add_installed, (d, w) -> showInstalledAppPicker(selected))
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private void showInstalledAppPicker(Set<String> currentSelected) {
        PackageManager pm = getPackageManager();
        List<ApplicationInfo> apps = pm.getInstalledApplications(0);
        List<String> names = new ArrayList<>();
        List<String> pkgs = new ArrayList<>();
        Collections.sort(apps, (a, b) -> String.valueOf(pm.getApplicationLabel(a))
                .compareToIgnoreCase(String.valueOf(pm.getApplicationLabel(b))));
        for (ApplicationInfo ai : apps) {
            if ((ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0 && !ai.packageName.contains("mms") && !ai.packageName.contains("messaging")) {
                continue;
            }
            names.add(pm.getApplicationLabel(ai) + " (" + ai.packageName + ")");
            pkgs.add(ai.packageName);
        }
        if (pkgs.isEmpty()) {
            toast(getString(R.string.toast_no_apps));
            return;
        }
        new AlertDialog.Builder(this, dialogTheme())
                .setTitle(R.string.dlg_pick_app)
                .setItems(names.toArray(new CharSequence[0]), (d, which) -> {
                    currentSelected.add(pkgs.get(which));
                    ChatIslandRuleEngine.setTargetPackages(this, currentSelected);
                    refresh();
                    toast(getString(R.string.toast_added_app, pkgs.get(which)));
                })
                .show();
    }

    private void showExpireDialog() {
        String[] labels = {
                getString(R.string.expire_60),
                getString(R.string.expire_180),
                getString(R.string.expire_600),
                getString(R.string.expire_0)
        };
        int[] values = {60, 180, 600, 0};
        int cur = ChatIslandRuleEngine.getAutoExpireSec(this);
        int curIdx = 1;
        for (int i = 0; i < values.length; i++) if (values[i] == cur) curIdx = i;
        new AlertDialog.Builder(this, dialogTheme())
                .setTitle(R.string.dlg_expire_title)
                .setSingleChoiceItems(labels, curIdx, (d, which) -> {
                    ChatIslandRuleEngine.setAutoExpireSec(this, values[which]);
                    refresh();
                    d.dismiss();
                })
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private void showChatRuleTesterDialog() {
        EditText input = makeDialogEditText(getString(R.string.dlg_chat_test_sample), "");
        new AlertDialog.Builder(this, dialogTheme())
                .setTitle(R.string.dlg_chat_test_title)
                .setMessage(R.string.dlg_chat_test_msg)
                .setView(wrapDialogPadding(input))
                .setPositiveButton(R.string.btn_test_and_push, (d, w) -> {
                    String msg = input.getText().toString().trim();
                    android.app.Notification dummy = new android.app.Notification.Builder(this, "si2nb_link").build();
                    String pkg = "com.tencent.mm";
                    Set<String> t = ChatIslandRuleEngine.getTargetPackages(this);
                    if (!t.isEmpty()) pkg = t.iterator().next();
                    String reason = ChatIslandRuleEngine.matchReason(this, pkg, dummy, "Test", msg);
                    if (reason == null) {
                        toast(getString(R.string.toast_rule_no_match));
                        return;
                    }
                    try {
                        JSONObject j = new JSONObject();
                        j.put("type", "island_post");
                        j.put("key", "debug_chat_test");
                        j.put("app", "IM Test");
                        j.put("title", "Lin Min");
                        j.put("text", msg + " · [" + reason + "]");
                        j.put("shortText", msg.length() > 12 ? msg.substring(0, 11) + "…" : msg);
                        j.put("progress", -1);
                        j.put("progressType", "none");
                        j.put("colorReach", "#07C160");
                        j.put("iconB64", LogoGenerator.resolveBadgeIconBase64(this, pkg, "Chat", "#07C160", ChatIslandRuleEngine.getLogoMode(this)));
                        j.put("category", android.app.Notification.CATEGORY_MESSAGE);
                        RfcommServerService.sendJson(j);
                        toast(getString(R.string.toast_rule_matched, reason));
                    } catch (Exception ignored) {}
                })
                .setNegativeButton(R.string.btn_close, null)
                .show();
    }

    private void runUpdateCheck() {
        toast(getString(R.string.toast_checking_update));
        GitHubUpdater.checkAsync(this, res -> {
            if (!res.ok) {
                new AlertDialog.Builder(this, dialogTheme())
                        .setTitle(R.string.dlg_update_fail)
                        .setMessage(res.error != null ? res.error : getString(R.string.dlg_update_fail_net))
                        .setPositiveButton(R.string.btn_ok, null)
                        .show();
                return;
            }
            AlertDialog.Builder ab = new AlertDialog.Builder(this, dialogTheme());
            String notes = res.notes == null ? "" : res.notes;
            if (res.hasUpdate) {
                ab.setTitle(getString(R.string.dlg_update_new_fmt, res.latestVersion))
                        .setMessage(getString(R.string.dlg_update_msg_fmt, res.currentVersion, res.latestVersion, notes))
                        .setPositiveButton(R.string.btn_download_release, (d, w) -> openUrl(res.htmlUrl))
                        .setNegativeButton(R.string.btn_later, null);
            } else {
                ab.setTitle(getString(R.string.dlg_update_latest_fmt, res.currentVersion))
                        .setMessage(getString(R.string.dlg_update_msg_fmt, res.currentVersion, res.latestVersion, notes))
                        .setPositiveButton(R.string.btn_ok, null)
                        .setNeutralButton(R.string.btn_view_repo, (d, w) -> openUrl(GitHubUpdater.REPO_URL));
            }
            ab.show();
        });
    }

    private void showAboutDialog() {
        final Dialog dlg = new Dialog(this);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(20), dp(20), dp(16));
        box.setBackground(roundBg(C_CARD,0,dp(24)));

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);

        TextView ttl = new TextView(this);
        ttl.setText(R.string.dlg_about_title);
        ttl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        ttl.setTypeface(Typeface.DEFAULT_BOLD);
        ttl.setTextColor(C_ON_SURFACE);
        ttl.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(ttl);

        TextView vChip = new TextView(this);
        vChip.setText("v" + GitHubUpdater.getDisplayVersion(this));
        vChip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        vChip.setTypeface(Typeface.DEFAULT_BOLD);
        vChip.setTextColor(C_ACCENT);
        vChip.setPadding(dp(8), dp(2), dp(8), dp(2));
        vChip.setBackground(roundBg(C_TONAL, 0, dp(99)));
        head.addView(vChip);
        box.addView(head);

        TextView msg = new TextView(this);
        msg.setText(getString(R.string.dlg_about_body_fmt,
                GitHubUpdater.getDisplayVersion(this), GitHubUpdater.REPO_URL));
        msg.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        msg.setLineSpacing(dp(2), 1.15f);
        msg.setTextColor(C_SUB);
        msg.setPadding(0, dp(14), 0, dp(16));
        box.addView(msg);

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.addView(makeActionBtn(getString(R.string.btn_open_github), true, () -> {
            dlg.dismiss();
            openUrl(GitHubUpdater.REPO_URL);
        }), rowWeightLp(0, dp(6)));
        btnRow.addView(makeActionBtn(getString(R.string.btn_close), false, dlg::dismiss), rowWeightLp(dp(6), 0));
        box.addView(btnRow);

        ScrollView sv = new ScrollView(this);
        sv.addView(box);
        dlg.setContentView(sv);
        if (dlg.getWindow() != null) {
            int maxW = Math.round(getResources().getDisplayMetrics().widthPixels * 0.90f);
            dlg.getWindow().setLayout(maxW, LinearLayout.LayoutParams.WRAP_CONTENT);
        }
        dlg.show();
    }

    private void openUrl(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            toast(getString(R.string.err_open_browser, url));
        }
    }

    private boolean isInstalled(PackageManager pm, String pkg) {
        try {
            pm.getPackageInfo(pkg, 0);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private void startSim(String preset) {
        boolean pushWatch = pushWatchSwitch.isChecked();
        PhoneIslandDemo.startSimulation(this, preset, pushWatch);
        String scope = getString(pushWatch ? R.string.sim_scope_both : R.string.sim_scope_phone);
        toast(getString(R.string.toast_sim_started, preset, scope));
    }

    @Override
    protected void onResume() {
        super.onResume();
        startBluetoothServiceIfPermitted();
        refresh();
    }

    @Override
    public void onRequestPermissionsResult(int request, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(request, permissions, results);
        if (request != REQUEST_APP_PERMISSIONS) return;
        startBluetoothServiceIfPermitted();
        refresh();
        if (missingRuntimePermissions().isEmpty()) {
            toast(getString(R.string.toast_perms_ready));
        }
    }

    private void startBluetoothServiceIfPermitted() {
        try {
            RfcommServerService.startIfPermitted(this);
        } catch (IllegalStateException | SecurityException e) {
            Log.w(RfcommServerService.TAG, "Could not start Bluetooth service", e);
        }
    }

    private List<String> missingRuntimePermissions() {
        List<String> missing = new ArrayList<>();
        if (!RfcommServerService.hasBluetoothPermission(this)) {
            missing.add(Manifest.permission.BLUETOOTH_CONNECT);
        }
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                        != PackageManager.PERMISSION_GRANTED) {
            missing.add(Manifest.permission.POST_NOTIFICATIONS);
        }
        return missing;
    }

    private void requestAppPermissions() {
        List<String> missing = missingRuntimePermissions();
        if (missing.isEmpty()) {
            toast(getString(R.string.toast_perms_ready));
            refresh();
            return;
        }
        requestPermissions(missing.toArray(new String[0]), REQUEST_APP_PERMISSIONS);
    }

    private void openNotificationAccessSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
        } catch (ActivityNotFoundException e) {
            toast(getString(R.string.toast_open_nls_fallback));
        }
    }

    private boolean isNlsSystemGranted() {
        try {
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm == null) return false;
            return nm.isNotificationListenerAccessGranted(new ComponentName(this, SuperIslandListenerService.class));
        } catch (Throwable t) {
            return false;
        }
    }

    private void maybeShowOnboarding() {
        android.content.SharedPreferences sp = getSharedPreferences(ChatIslandRuleEngine.PREFS, MODE_PRIVATE);
        if (!sp.getBoolean(KEY_ONBOARDING_SHOWN, false)) {
            sp.edit().putBoolean(KEY_ONBOARDING_SHOWN, true).apply();
            showOnboardingDialog(false);
        }
    }

    private void showOnboardingDialog(boolean manualOpen) {
        final Dialog dlg = new Dialog(this);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(20), dp(20), dp(18));
        box.setBackground(roundBg(C_CARD, C_CARD_BORDER, dp(22)));

        TextView ttl = new TextView(this);
        ttl.setText(R.string.dlg_onboard_title);
        ttl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        ttl.setTypeface(Typeface.DEFAULT_BOLD);
        ttl.setTextColor(C_ON_SURFACE);
        box.addView(ttl);

        TextView body = new TextView(this);
        body.setText(getString(R.string.dlg_onboard_body_fmt, GitHubUpdater.REPO_URL + "/releases"));
        body.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        body.setLineSpacing(dp(3), 1.16f);
        body.setTextColor(C_SUB);
        body.setPadding(0, dp(10), 0, dp(14));
        box.addView(body);

        boolean needsRuntime = !missingRuntimePermissions().isEmpty();
        boolean needsNls = !isNlsSystemGranted();
        if (needsRuntime) {
            Button grantBtn = makeActionBtn(getString(R.string.btn_onboard_grant), true, () -> {
                dlg.dismiss();
                requestAppPermissions();
            });
            LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            glp.bottomMargin = dp(8);
            box.addView(grantBtn, glp);
        } else if (needsNls) {
            Button nlsBtn = makeActionBtn(getString(R.string.btn_onboard_nls), true, () -> {
                dlg.dismiss();
                openNotificationAccessSettings();
            });
            LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            nlp.bottomMargin = dp(8);
            box.addView(nlsBtn, nlp);
        }

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.addView(makeActionBtn(getString(R.string.btn_download_watch_apk), false, () -> {
            dlg.dismiss();
            openUrl(GitHubUpdater.REPO_URL + "/releases/latest");
        }), rowWeightLp(0, dp(6)));
        btnRow.addView(makeActionBtn(getString(manualOpen ? R.string.btn_close : R.string.btn_got_it),
                !needsRuntime && !needsNls, dlg::dismiss), rowWeightLp(dp(6), 0));
        box.addView(btnRow);

        ScrollView sv = new ScrollView(this);
        sv.addView(box);
        dlg.setContentView(sv);
        if (dlg.getWindow() != null) {
            int maxW = Math.round(getResources().getDisplayMetrics().widthPixels * 0.92f);
            dlg.getWindow().setLayout(maxW, LinearLayout.LayoutParams.WRAP_CONTENT);
        }
        dlg.show();
    }

    private void refresh() {
        boolean btOk=RfcommServerService.hasBluetoothPermission(this);
        boolean connected=btOk&&RfcommServerService.isConnected();
        boolean nlsGranted=isNlsSystemGranted();
        boolean nlsConnected=SuperIslandListenerService.nlsConnected;
        if(permReqBtn!=null)permReqBtn.setVisibility(missingRuntimePermissions().isEmpty()?View.GONE:View.VISIBLE);
        if(statusDot!=null)statusDot.setBackground(roundBg(connected?C_GREEN:(btOk&&nlsGranted?C_AMBER:C_ERROR),0,dp(99)));
        String btTitle=!btOk?getString(R.string.state_bt_ungranted)
                :(connected?getString(R.string.status_connected_fmt,RfcommServerService.statusText):RfcommServerService.statusText);
        if(connected&&RfcommServerService.isWatchSleeping())btTitle+=getString(R.string.status_sleep_paused);
        if(statusTitleView!=null)statusTitleView.setText(btTitle);
        String permText=!nlsGranted?getString(R.string.state_ungranted)
                :(nlsConnected?getString(R.string.state_granted):getString(R.string.state_granted_connecting));
        if(statusSubView!=null)statusSubView.setText(getString(R.string.status_sub_fmt,permText,RfcommServerService.lastRttText,
                SuperIslandListenerService.forwardCount,SuperIslandListenerService.lastForwardedSummary));
        if(nlsPermBtn!=null){
            if(!nlsGranted){nlsPermBtn.setText(R.string.perm_grant);nlsPermBtn.setTextColor(C_AMBER);}
            else if(nlsConnected){nlsPermBtn.setText(R.string.perm_ready);nlsPermBtn.setTextColor(C_GREEN);}
            else{nlsPermBtn.setText(R.string.perm_granted_wait);nlsPermBtn.setTextColor(C_ACCENT);}
            nlsPermBtn.setBackground(roundBg(C_TONAL,0,dp(99)));
        }
        boolean extLogo=!"monogram".equals(ChatIslandRuleEngine.getLogoMode(this));
        if(logoExtBtn!=null)styleSegBtn(logoExtBtn,extLogo);
        if(logoMonoBtn!=null)styleSegBtn(logoMonoBtn,!extLogo);
        boolean kwMode=!ChatIslandRuleEngine.MODE_ALL.equals(ChatIslandRuleEngine.getChatMode(this));
        if(chatModeKeywordBtn!=null)styleSegBtn(chatModeKeywordBtn,kwMode);
        if(chatModeAllBtn!=null)styleSegBtn(chatModeAllBtn,!kwMode);
        if(chatTimeSwitch!=null)chatTimeSwitch.setEnabled(kwMode&&ChatIslandRuleEngine.isChatEnabled(this));
        if(chatSummaryView!=null)chatSummaryView.setText(ChatIslandRuleEngine.summaryLine(this));
    }

    private LinearLayout makeCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(15), dp(14), dp(15), dp(15));
        card.setBackground(roundBg(C_CARD,0,dp(24)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(12);
        card.setLayoutParams(lp);
        return card;
    }

    private TextView sectionHeader(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(C_ON_SURFACE);
        tv.setPadding(0, 0, 0, dp(8));
        return tv;
    }

    private Switch makeSwitchRow(LinearLayout parent,String title,String desc,boolean initial,
                                 android.widget.CompoundButton.OnCheckedChangeListener listener){
        LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(0,dp(8),0,dp(8));
        LinearLayout texts=new LinearLayout(this);texts.setOrientation(LinearLayout.VERTICAL);
        texts.setLayoutParams(new LinearLayout.LayoutParams(0,LinearLayout.LayoutParams.WRAP_CONTENT,1f));
        TextView label=new TextView(this);label.setText(title);label.setTextSize(TypedValue.COMPLEX_UNIT_SP,14);
        label.setTextColor(C_ON_SURFACE);texts.addView(label);
        if(desc!=null&&!desc.isEmpty()){TextView detail=new TextView(this);detail.setText(desc);
            detail.setTextSize(TypedValue.COMPLEX_UNIT_SP,12);detail.setTextColor(C_SUB);
            detail.setPadding(0,dp(2),dp(8),0);texts.addView(detail);}
        row.addView(texts);
        Switch sw=new Switch(this);
        sw.setThumbTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked},{-android.R.attr.state_checked}},new int[]{C_ACCENT,C_SUB}));
        sw.setTrackTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked},{-android.R.attr.state_checked}},new int[]{C_TONAL,C_CARD_HIGH}));
        sw.setChecked(initial);if(listener!=null)sw.setOnCheckedChangeListener(listener);
        row.addView(sw);parent.addView(row);return sw;
    }

    private Button makeActionBtn(String label,boolean primary,Runnable action){
        Button button=new Button(this);button.setText(label);button.setTextSize(TypedValue.COMPLEX_UNIT_SP,12.5f);
        button.setAllCaps(false);button.setTextColor(primary?C_ON_PRIMARY:C_ON_SURFACE);
        button.setTypeface(Typeface.DEFAULT_BOLD);button.setPadding(dp(14),dp(8),dp(14),dp(8));
        button.setMinimumHeight(dp(44));button.setBackground(roundBg(primary?C_ACCENT:C_SURFACE_ALT,0,dp(99)));
        button.setOnClickListener(v->{action.run();refresh();});return button;
    }

    private void addDebugDemoBtn(LinearLayout parent, String label, Runnable action) {
        Button b = makeActionBtn(label, false, action);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(6);
        b.setLayoutParams(lp);
        parent.addView(b);
    }

    private TextView makeSegBtn(String label, Runnable onClick) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setGravity(Gravity.CENTER);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(dp(8), dp(7), dp(8), dp(7));
        tv.setOnClickListener(v -> onClick.run());
        return tv;
    }

    private void styleSegBtn(TextView tv,boolean active){
        tv.setTextColor(active?C_ON_PRIMARY:C_SUB);
        tv.setBackground(roundBg(active?C_ACCENT:Color.TRANSPARENT,0,dp(99)));
    }

    private EditText makeDialogEditText(String initial, String hint) {
        android.view.ContextThemeWrapper darkCtx = new android.view.ContextThemeWrapper(
                this, dialogTheme());
        EditText et = new EditText(darkCtx);
        et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        et.setTextColor(C_ON_SURFACE);
        et.setHintTextColor(C_SUB);
        et.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        et.setPadding(dp(12), dp(10), dp(12), dp(10));
        et.setBackground(roundBg(C_SURFACE_ALT,0,dp(12)));
        et.setText(initial);
        et.setHint(hint);
        return et;
    }

    private View wrapDialogPadding(View v) {
        LinearLayout box = new LinearLayout(this);
        box.setPadding(dp(20), dp(10), dp(20), dp(4));
        box.addView(v, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        return box;
    }

    private LinearLayout.LayoutParams rowWeightLp(int left, int right) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.leftMargin = left;
        lp.rightMargin = right;
        return lp;
    }

    private GradientDrawable roundBg(int fill, int stroke, int radiusPx) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(radiusPx);
        if (stroke != 0) d.setStroke(dp(1), stroke);
        return d;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }
}
