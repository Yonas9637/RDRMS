package com.aacra.rdrms;

import android.Manifest;
import android.app.DatePickerDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.location.Location;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Calendar;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    private static final int PERMISSIONS_REQUEST_CODE = 1001;

    private static final String PREFS_NAME = "rdrms_prefs";
    private static final String KEY_LOGGED_IN = "is_logged_in";
    private static final String KEY_USER_NAME = "user_name";
    private static final String KEY_USER_PIN = "user_pin";
    private static final String KEY_WEB_APP_URL = "web_app_url";
    private static final String KEY_LANG = "app_lang"; // "am", "en", "om"
    private static final String KEY_PHOTO_SIZE = "photo_max_dim"; // 640, 800, 1024

    private static final String DEFAULT_WEB_APP_URL = "https://script.google.com/macros/s/AKfycbxPrSe4-TJW68aUSh0g-neM7Qu7xCfM1YcEuWcMITz9mNnhc8hY-I2dcpAtRZApMOjd/exec";
    private static final String DEFAULT_PIN = "1234";

    private static final String PRIMARY_DARK = "#004D40";
    private static final String PRIMARY_ACCENT = "#00796B";
    private static final String BG_SOFT = "#E9F0EE";
    private static final String CARD_WHITE = "#FFFFFF";
    private static final String FIELD_BG = "#F4F8F7";
    private static final String BORDER_SOFT = "#C8D8D5";
    private static final String TEXT_DARK = "#102A27";
    private static final String TEXT_MUTED = "#526B67";

    private SharedPreferences prefs;
    private String currentLang = "am";

    private ScrollView mainScrollView;
    private LinearLayout rootLayout;
    private LinearLayout formContainer;
    private LinearLayout tabBar;
    private Button tabDamage, tabPatrol, tabFuel, btnOpenSettings;
    private TextView tvBadge, tvTitle, tvSubtitle;
    private int activeTab = 0; // 0=damage, 1=patrol, 2=fuel, 3=settings

    // Photo target: 1 = patrol violation, 2 = patrol corrective, 3 = road damage
    private int currentPhotoTarget = 1;

    // Road damage photo state
    private String damagePhotoBase64 = "";
    private ImageView ivDamagePreview;
    private TextView tvDamageStatus;

    // Patrol photo state
    private String violationPhotoBase64 = "";
    private String correctivePhotoBase64 = "";
    private ImageView ivViolationPreview;
    private TextView tvViolationStatus;
    private ImageView ivCorrectivePreview;
    private TextView tvCorrectiveStatus;
    private final ActivityResultLauncher<Void> takePhotoLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicturePreview(), bitmap -> {
                try {
                    if (bitmap != null) {
                        int maxDim = prefs.getInt(KEY_PHOTO_SIZE, 640);
                        Bitmap resized = resizeBitmap(bitmap, maxDim);
                        String base64 = bitmapToBase64(resized, 60);
                        if (currentPhotoTarget == 1) {
                            violationPhotoBase64 = base64;
                            if (ivViolationPreview != null) {
                                ivViolationPreview.setImageBitmap(resized);
                                ivViolationPreview.setVisibility(View.VISIBLE);
                            }
                            if (tvViolationStatus != null) {
                                tvViolationStatus.setText(tr("✓ የጥፋቱ ፎቶ ተነስቷል", "✓ Violation photo captured", "✓ Suuraan dogoggoraa kaafameera"));
                            }
                        } else if (currentPhotoTarget == 2) {
                            correctivePhotoBase64 = base64;
                            if (ivCorrectivePreview != null) {
                                ivCorrectivePreview.setImageBitmap(resized);
                                ivCorrectivePreview.setVisibility(View.VISIBLE);
                            }
                            if (tvCorrectiveStatus != null) {
                                tvCorrectiveStatus.setText(tr("✓ የማስተካከያው ፎቶ ተነስቷል", "✓ Corrective photo captured", "✓ Suuraan sirreeffamaa kaafameera"));
                            }
                        } else {
                            damagePhotoBase64 = base64;
                            if (ivDamagePreview != null) {
                                ivDamagePreview.setImageBitmap(resized);
                                ivDamagePreview.setVisibility(View.VISIBLE);
                            }
                            if (tvDamageStatus != null) {
                                tvDamageStatus.setText(tr("✓ የብልሽቱ ፎቶ ተነስቷል", "✓ Damage photo captured", "✓ Suuraan miidhaa kaafameera"));
                            }
                        }
                    } else {
                        Toast.makeText(this, tr("ፎቶ አልተነሳም", "No photo captured", "Suuraan hin kaafamne"), Toast.LENGTH_SHORT).show();
                    }
                } catch (Exception e) {
                    Toast.makeText(this, tr("ፎቶ ማስቀመጥ ላይ ችግር ተፈጠረ", "Error saving photo", "Suuraa olkaa'uu irratti rakkoon uumameera"), Toast.LENGTH_SHORT).show();
                }
            });

    private String tr(String am, String en, String om) {
        if ("en".equals(currentLang)) return en;
        if ("om".equals(currentLang)) return om;
        return am;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        currentLang = prefs.getString(KEY_LANG, "am");

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            Window window = getWindow();
            window.setStatusBarColor(Color.parseColor(PRIMARY_DARK));
        }

        mainScrollView = new ScrollView(this);
        mainScrollView.setBackgroundColor(Color.parseColor(BG_SOFT));
        mainScrollView.setFillViewport(true);

        rootLayout = new LinearLayout(this);
        rootLayout.setOrientation(LinearLayout.VERTICAL);
        mainScrollView.addView(rootLayout);
        setContentView(mainScrollView);

        ensureAppPermissions();

        if (prefs.getBoolean(KEY_LOGGED_IN, false)) {
            buildMainWorkspace();
        } else {
            buildLoginScreen();
        }
    }

    // ==================== LOGIN SCREEN ====================
    private void buildLoginScreen() {
        rootLayout.removeAllViews();
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setBackgroundColor(Color.parseColor(PRIMARY_DARK));
        header.setPadding(dp(20), dp(24), dp(20), dp(24));

        TextView badge = new TextView(this);
        badge.setText("RDRMS • WEST ADDIS ABABA");
        badge.setTextSize(11f);
        badge.setTypeface(null, Typeface.BOLD);
        badge.setTextColor(Color.parseColor("#A7FFEB"));
        header.addView(badge);

        TextView title = new TextView(this);
        title.setText(tr("የመግቢያ ገጽ (Login)", "Sign In (Login)", "Seensa (Login)"));
        title.setTextSize(22f);
        title.setTypeface(null, Typeface.BOLD);
        title.setTextColor(Color.WHITE);
        title.setPadding(0, dp(4), 0, 0);
        header.addView(title);

        TextView sub = new TextView(this);
        sub.setText(tr("ቋንቋ ይምረጡና በስምዎ ወይም በPIN ይግቡ", "Select language and sign in with your name & PIN", "Afaan filadhuutii maqaa fi PIN keetiin seeni"));
        sub.setTextSize(13f);
        sub.setTextColor(Color.parseColor("#E0F2F1"));
        sub.setPadding(0, dp(4), 0, 0);
        header.addView(sub);

        rootLayout.addView(header);

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(16), dp(18), dp(16), dp(24));

        // Language selector card on Login too
        Spinner spLang = makeSpinner(new String[]{"አማርኛ (Amharic)", "English", "Afaan Oromoo"});
        if ("en".equals(currentLang)) spLang.setSelection(1);
        else if ("om".equals(currentLang)) spLang.setSelection(2);
        else spLang.setSelection(0);

        spLang.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            boolean first = true;
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                if (first) { first = false; return; }
                String picked = pos == 1 ? "en" : (pos == 2 ? "om" : "am");
                if (!picked.equals(currentLang)) {
                    currentLang = picked;
                    prefs.edit().putString(KEY_LANG, currentLang).apply();
                    buildLoginScreen();
                }
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
        body.addView(makeCard(tr("ቋንቋ / Language / Afaan", "Language / ቋንቋ / Afaan", "Afaan / ቋንቋ / Language"), spLang));

        EditText etName = makeInput(
                tr("የባለሙያ ስም ያስገቡ", "Enter officer name", "Maqaa ogeessaa galchi"),
                InputType.TYPE_CLASS_TEXT
        );
        String savedName = prefs.getString(KEY_USER_NAME, "");
        if (!savedName.isEmpty()) etName.setText(savedName);
        body.addView(makeCard(tr("1. የተጠቃሚ ስም *", "1. Officer Name *", "1. Maqaa Fayyadamaa *"), etName));

        EditText etPin = makeInput(
                tr("PIN ያስገቡ (ነባር፡ 1234)", "Enter PIN (Default: 1234)", "PIN galchi (Dursee: 1234)"),
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_PASSWORD
        );
        body.addView(makeCard(tr("2. የመግቢያ PIN *", "2. Access PIN *", "2. PIN Seensaa *"), etPin));

        Button btnLogin = makeSubmitButton(tr("ግባ (Login)", "Login", "Seeni (Login)"));
        body.addView(btnLogin);

        TextView tvHint = new TextView(this);
        tvHint.setText(tr(
                "ማሳሰቢያ፡ ነባር PIN 1234 ነው፤ ከገቡ በኋላ በSettings ውስጥ መቀየር ይችላሉ።",
                "Note: Default PIN is 1234; you can change it later in Settings.",
                "Hubachiisa: PIN dursee 1234 dha; erga seentanii booda Settings keessatti jijjiiruu dandeessu."
        ));
        tvHint.setTextSize(12.5f);
        tvHint.setTextColor(Color.parseColor(TEXT_MUTED));
        tvHint.setPadding(dp(4), dp(4), dp(4), 0);
        body.addView(tvHint);
        btnLogin.setOnClickListener(v -> {
            String name = etName.getText().toString().trim();
            String pin = etPin.getText().toString().trim();
            String expectedPin = prefs.getString(KEY_USER_PIN, DEFAULT_PIN);

            if (name.isEmpty()) {
                etName.setError(tr("እባክዎ ስም ያስገቡ", "Please enter your name", "Maaloo maqaa keessan galchaa"));
                etName.requestFocus();
                return;
            }
            if (!pin.equals(expectedPin)) {
                etPin.setError(tr("የተሳሳተ PIN ነው", "Incorrect PIN", "PIN dogoggoraadha"));
                etPin.requestFocus();
                return;
            }

            prefs.edit()
                    .putBoolean(KEY_LOGGED_IN, true)
                    .putString(KEY_USER_NAME, name)
                    .apply();

            Toast.makeText(this, tr("እንኳን ደህና መጡ፡ " + name, "Welcome, " + name, "Baga nagaan dhuftan: " + name), Toast.LENGTH_SHORT).show();
            buildMainWorkspace();
        });

        rootLayout.addView(body);
    }

    // ==================== MAIN WORKSPACE ====================
    private void buildMainWorkspace() {
        rootLayout.removeAllViews();

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setBackgroundColor(Color.parseColor(PRIMARY_DARK));
        header.setPadding(dp(20), dp(18), dp(20), dp(18));

        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);

        tvBadge = new TextView(this);
        tvBadge.setTextSize(11f);
        tvBadge.setTypeface(null, Typeface.BOLD);
        tvBadge.setTextColor(Color.parseColor("#A7FFEB"));
        LinearLayout.LayoutParams badgeParams = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        tvBadge.setLayoutParams(badgeParams);
        topRow.addView(tvBadge);

        btnOpenSettings = new Button(this);
        btnOpenSettings.setText("⚙ Settings");
        btnOpenSettings.setTextSize(11.5f);
        btnOpenSettings.setTypeface(null, Typeface.BOLD);
        btnOpenSettings.setAllCaps(false);
        btnOpenSettings.setTextColor(Color.WHITE);
        btnOpenSettings.setBackground(makeFieldBox(PRIMARY_ACCENT, "#80CBC4", 8));
        btnOpenSettings.setPadding(dp(10), dp(4), dp(10), dp(4));
        btnOpenSettings.setOnClickListener(v -> switchTab(3));
        topRow.addView(btnOpenSettings);

        header.addView(topRow);

        tvTitle = new TextView(this);
        tvTitle.setTextSize(20f);
        tvTitle.setTypeface(null, Typeface.BOLD);
        tvTitle.setTextColor(Color.WHITE);
        tvTitle.setPadding(0, dp(4), 0, 0);
        header.addView(tvTitle);

        tvSubtitle = new TextView(this);
        tvSubtitle.setTextSize(13f);
        tvSubtitle.setTextColor(Color.parseColor("#E0F2F1"));
        tvSubtitle.setPadding(0, dp(4), 0, 0);
        header.addView(tvSubtitle);

        rootLayout.addView(header);

        tabBar = new LinearLayout(this);
        tabBar.setOrientation(LinearLayout.HORIZONTAL);
        tabBar.setBackgroundColor(Color.parseColor("#D8E6E3"));
        tabBar.setPadding(dp(10), dp(10), dp(10), dp(10));

        tabDamage = makeTabButton(tr("የመንገድ ብልሽት", "Road Damage", "Miidhaa Daandii"));
        tabPatrol = makeTabButton(tr("ፓትሮልና ክትትል", "Patrol", "Eegumsa"));
        tabFuel = makeTabButton(tr("የነዳጅ ክትትል", "Fuel Log", "Boba'aa"));

        tabBar.addView(tabDamage);
        tabBar.addView(tabPatrol);
        tabBar.addView(tabFuel);
        rootLayout.addView(tabBar);

        formContainer = new LinearLayout(this);
        formContainer.setOrientation(LinearLayout.VERTICAL);
        formContainer.setPadding(dp(16), dp(14), dp(16), dp(24));
        rootLayout.addView(formContainer);

        tabDamage.setOnClickListener(v -> switchTab(0));
        tabPatrol.setOnClickListener(v -> switchTab(1));
        tabFuel.setOnClickListener(v -> switchTab(2));
        switchTab(activeTab == 3 ? 0 : activeTab);
    }

    private void openCameraForTarget(int target) {
        try {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                currentPhotoTarget = target;
                ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.CAMERA}, PERMISSIONS_REQUEST_CODE);
                return;
            }
            currentPhotoTarget = target;
            takePhotoLauncher.launch(null);
        } catch (Exception e) {
            Toast.makeText(this, tr("ካሜራ መክፈት አልተቻለም", "Unable to open camera", "Kaameeraa banuun hin danda'amne"), Toast.LENGTH_SHORT).show();
        }
    }

    private Button makeTabButton(String text) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setTextSize(11f);
        btn.setTypeface(null, Typeface.BOLD);
        btn.setAllCaps(false);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                0, dp(44), 1f);
        params.setMargins(dp(3), 0, dp(3), 0);
        btn.setLayoutParams(params);
        return btn;
    }

    private void updateTabStyles() {
        Button[] tabs = {tabDamage, tabPatrol, tabFuel};
        for (int i = 0; i < tabs.length; i++) {
            if (i == activeTab) {
                tabs[i].setBackground(makeFieldBox(PRIMARY_ACCENT, PRIMARY_DARK, 8));
                tabs[i].setTextColor(Color.WHITE);
            } else {
                tabs[i].setBackground(makeFieldBox(CARD_WHITE, BORDER_SOFT, 8));
                tabs[i].setTextColor(Color.parseColor(TEXT_DARK));
            }
        }
    }

    private void switchTab(int tabIndex) {
        activeTab = tabIndex;
        updateTabStyles();
        formContainer.removeAllViews();

        if (tabIndex == 0) {
            tabBar.setVisibility(View.VISIBLE);
            tvBadge.setText("RDRMS • ROAD DAMAGE REPORTING");
            tvTitle.setText(tr("የመንገድ ብልሽት ጥቆማ ፎርም", "Road Damage Report Form", "Gabaasa Miidhaa Daandii"));
            tvSubtitle.setText(tr("የመንገድ ችግር ሲያጋጥም መረጃውን በትክክል ይሙሉ", "Report road issues accurately with photo & GPS", "Rakkoo daandii suuraa fi GPS waliin sirriitti galmeessaa"));
            buildRoadDamageForm();
        } else if (tabIndex == 1) {
            tabBar.setVisibility(View.VISIBLE);
            tvBadge.setText("WEST ADDIS ABABA • INFRASTRUCTURE PATROL");
            tvTitle.setText(tr("የመንገድ መሠረተ ልማት ጥበቃና ክትትል ቅጽ", "Infrastructure Patrol & Monitoring", "Eegumsa fi Hordoffii Bu'uura Misoomaa"));
            tvSubtitle.setText(tr("የፓትሮልና የክትትል መረጃ በትክክል ይመዝግቡ", "Log patrol findings, actions & photos", "Bu'aa eegumsaa, tarkaanfii fi suuraa galmeessaa"));
            buildPatrolForm();
        } else if (tabIndex == 2) {
            tabBar.setVisibility(View.VISIBLE);
            tvBadge.setText("RDRMS • HEAVY VEHICLE FUEL LOG");
            tvTitle.setText(tr("የከባድ መኪና የነዳጅ ክትትል ቅጽ", "Heavy Vehicle Fuel Log", "Galmee Boba'aa Konkolaataa Guddaa"));
            tvSubtitle.setText(tr("የማሽነሪ/ከባድ መኪና የነዳጅ አሞላልና ንባብ ይመዝግቡ", "Record machinery/truck refueling & readings", "Guutuu boba'aa maashinarii/konkolaataa galmeessaa"));
            buildFuelForm();
        } else {
            tabBar.setVisibility(View.GONE);
            tvBadge.setText("RDRMS • APPLICATION SETTINGS");
            tvTitle.setText(tr("ቅንብሮች (Settings)", "Settings", "Qindaa'ina (Settings)"));
            tvSubtitle.setText(tr("ቋንቋ፣ Web App URL፣ የፎቶ መጠንና የተጠቃሚ መለያ", "Language, Web App URL, photo size & account", "Afaan, Web App URL, guddina suuraa fi herrega"));
            buildSettingsScreen();
        }
    }

    // ==================== SETTINGS SCREEN ====================
    private void buildSettingsScreen() {
        Button btnBack = makeSecondaryButton(tr("← ወደ ፎርሞች ተመለስ", "← Back to Forms", "← Gara Unkaatti Deebi'i"));
        btnBack.setOnClickListener(v -> switchTab(0));
        formContainer.addView(btnBack);
        Spinner spLang = makeSpinner(new String[]{"አማርኛ (Amharic)", "English", "Afaan Oromoo"});
        if ("en".equals(currentLang)) spLang.setSelection(1);
        else if ("om".equals(currentLang)) spLang.setSelection(2);
        else spLang.setSelection(0);
        formContainer.addView(makeCard(tr("1. የአፕ ቋንቋ (Language / Afaan)", "1. App Language / ቋንቋ / Afaan", "1. Afaan Appii / ቋንቋ / Language"), spLang));

        EditText etUserName = makeInput(
                tr("የባለሙያ ስም", "Officer Name", "Maqaa Ogeessaa"),
                InputType.TYPE_CLASS_TEXT
        );
        etUserName.setText(prefs.getString(KEY_USER_NAME, ""));
        formContainer.addView(makeCard(tr("2. የባለሙያ ስም (Default Name)", "2. Default Officer Name", "2. Maqaa Ogeessaa Dursee"), etUserName));

        EditText etPin = makeInput(
                tr("አዲስ PIN ያስገቡ", "New Access PIN", "PIN Haaraa Galchi"),
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_PASSWORD
        );
        etPin.setText(prefs.getString(KEY_USER_PIN, DEFAULT_PIN));
        formContainer.addView(makeCard(tr("3. የመግቢያ PIN", "3. Access PIN", "3. PIN Seensaa"), etPin));

        EditText etUrl = makeInput("https://script.google.com/macros/s/.../exec", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        etUrl.setText(prefs.getString(KEY_WEB_APP_URL, DEFAULT_WEB_APP_URL));
        formContainer.addView(makeCard(tr("4. Google Apps Script Web App URL", "4. Google Apps Script Web App URL", "4. Google Apps Script Web App URL"), etUrl));

        Spinner spPhotoSize = makeSpinner(new String[]{
                "640px (Fast / ፈጣን)",
                "800px (Balanced / መካከለኛ)",
                "1024px (Clear / ጥራት ያለው)"
        });
        int savedSize = prefs.getInt(KEY_PHOTO_SIZE, 640);
        if (savedSize >= 1024) spPhotoSize.setSelection(2);
        else if (savedSize >= 800) spPhotoSize.setSelection(1);
        else spPhotoSize.setSelection(0);
        formContainer.addView(makeCard(tr("5. የፎቶ መጠን (Photo Resolution)", "5. Photo Resolution", "5. Guddina Suuraa"), spPhotoSize));

        Button btnSave = makeSubmitButton(tr("ቅንብሮችን አስቀምጥ", "Save Settings", "Qindaa'ina Olkaa'i"));
        btnSave.setOnClickListener(v -> {
            String newLang = spLang.getSelectedItemPosition() == 1 ? "en"
                    : (spLang.getSelectedItemPosition() == 2 ? "om" : "am");
            String newName = etUserName.getText().toString().trim();
            String newPin = etPin.getText().toString().trim();
            if (newPin.isEmpty()) newPin = DEFAULT_PIN;
            String newUrl = etUrl.getText().toString().trim();
            if (newUrl.isEmpty()) newUrl = DEFAULT_WEB_APP_URL;

            int posSize = spPhotoSize.getSelectedItemPosition();
            int newMaxDim = posSize == 2 ? 1024 : (posSize == 1 ? 800 : 640);

            currentLang = newLang;
            prefs.edit()
                    .putString(KEY_LANG, newLang)
                    .putString(KEY_USER_NAME, newName)
                    .putString(KEY_USER_PIN, newPin)
                    .putString(KEY_WEB_APP_URL, newUrl)
                    .putInt(KEY_PHOTO_SIZE, newMaxDim)
                    .apply();

            Toast.makeText(this, tr("ቅንብሮች ተቀምጠዋል", "Settings saved", "Qindaa'inni olkaa'ameera"), Toast.LENGTH_SHORT).show();
            buildMainWorkspace();
            switchTab(3);
        });
        formContainer.addView(btnSave);

        Button btnLogout = makeSecondaryButton(tr("ውጣ (Logout)", "Logout", "Ba'i (Logout)"));
        btnLogout.setOnClickListener(v -> {
            prefs.edit().putBoolean(KEY_LOGGED_IN, false).apply();
            buildLoginScreen();
        });
        LinearLayout.LayoutParams logoutParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(46));
        logoutParams.setMargins(0, dp(6), 0, 0);
        btnLogout.setLayoutParams(logoutParams);
        formContainer.addView(btnLogout);
    }
    // ==================== 1. ROAD DAMAGE FORM ====================
    private void buildRoadDamageForm() {
        damagePhotoBase64 = "";

        EditText etLocation = makeInput(
                tr("ለምሳሌ፡- ቦሌ መድኃኔዓለም / ሜክሲኮ", "e.g., Bole Medhanialem / Mexico", "fkn., Boolee / Meeksiko"),
                InputType.TYPE_CLASS_TEXT
        );
        formContainer.addView(makeCard(tr("1. የመንገዱ ስም / አካባቢ *", "1. Road Name / Area *", "1. Maqaa Daandii / Naannoo *"), etLocation));

        Spinner spType = makeSpinner(new String[]{
                tr("ጉድጓድ (Pothole)", "Pothole", "Boolla Daandii (Pothole)"),
                tr("ስንጥቅ / መሰንጠቅ", "Crack / Fissure", "Dhoqqee / Tarsa'uu"),
                tr("የጎርፍ ወይም የውሃ ጉዳት", "Flood / Water Damage", "Miidhaa Lolaa / Bishaanii"),
                tr("የመንገድ ጠርዝ / ዳርቻ መጎዳት", "Shoulder / Edge Damage", "Miidhaa Qarqara Daandii"),
                tr("ሌላ ብልሽት", "Other Damage", "Miidhaa Kan Biraa")
        });
        formContainer.addView(makeCard(tr("2. የብልሽቱ ዓይነት *", "2. Damage Type *", "2. Gosa Miidhaa *"), spType));

        LinearLayout severityBox = new LinearLayout(this);
        severityBox.setOrientation(LinearLayout.VERTICAL);
        Spinner spSeverity = makeSpinner(new String[]{
                tr("መካከለኛ", "Medium", "Giddugaleessa"),
                tr("ከፍተኛ (ለተሽከርካሪ አደገኛ)", "High (Hazardous)", "Olaanaa (Bal Yorkoo)"),
                tr("አስቸኳይ ጥገና የሚያስፈልገው", "Urgent Repair", "Suphaa Ariifachiisaa")
        });
        severityBox.addView(spSeverity);

        TextView tvSeverityTag = new TextView(this);
        tvSeverityTag.setTextSize(12.5f);
        tvSeverityTag.setTypeface(null, Typeface.BOLD);
        tvSeverityTag.setGravity(Gravity.CENTER);
        tvSeverityTag.setPadding(dp(10), dp(6), dp(10), dp(6));
        LinearLayout.LayoutParams tagParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tagParams.setMargins(0, dp(10), 0, 0);
        tvSeverityTag.setLayoutParams(tagParams);
        severityBox.addView(tvSeverityTag);

        spSeverity.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (position == 2) {
                    tvSeverityTag.setText(tr("ደረጃ፡ አስቸኳይ", "Level: Urgent", "Sadarkaa: Ariifachiisaa"));
                    tvSeverityTag.setTextColor(Color.parseColor("#991B1B"));
                    tvSeverityTag.setBackground(makeFieldBox("#FEE2E2", "#F87171", 20));
                } else if (position == 1) {
                    tvSeverityTag.setText(tr("ደረጃ፡ ከፍተኛ", "Level: High", "Sadarkaa: Olaanaa"));
                    tvSeverityTag.setTextColor(Color.parseColor("#9A3412"));
                    tvSeverityTag.setBackground(makeFieldBox("#FFEDD5", "#FB923C", 20));
                } else {
                    tvSeverityTag.setText(tr("ደረጃ፡ መካከለኛ", "Level: Medium", "Sadarkaa: Giddugaleessa"));
                    tvSeverityTag.setTextColor(Color.parseColor("#004D40"));
                    tvSeverityTag.setBackground(makeFieldBox("#CCFBF1", "#2DD4BF", 20));
                }
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
        formContainer.addView(makeCard(tr("3. የብልሽቱ ሁኔታ / አስቸኳይነት *", "3. Severity / Urgency *", "3. Haala / Ariifachiisummaa *"), severityBox));

        ivDamagePreview = new ImageView(this);
        ivDamagePreview.setAdjustViewBounds(true);
        ivDamagePreview.setMaxHeight(dp(200));
        ivDamagePreview.setVisibility(View.GONE);
        LinearLayout.LayoutParams prevParamsD = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        prevParamsD.setMargins(0, dp(8), 0, 0);
        ivDamagePreview.setLayoutParams(prevParamsD);
        tvDamageStatus = new TextView(this);
        tvDamageStatus.setText(tr("ምንም ፎቶ አልተነሳም (አማራጭ)", "No photo captured (Optional)", "Suuraan hin kaafamne (Filannoo)"));
        tvDamageStatus.setTextSize(12.5f);
        tvDamageStatus.setTextColor(Color.parseColor(TEXT_MUTED));
        tvDamageStatus.setPadding(0, dp(6), 0, 0);

        Button btnDamagePhoto = makeSecondaryButton(tr("📷 የብልሽቱን ፎቶ አንሳ", "📷 Capture Damage Photo", "📷 Suuraa Miidhaa Kaasi"));
        btnDamagePhoto.setOnClickListener(v -> openCameraForTarget(3));

        LinearLayout damagePhotoBox = new LinearLayout(this);
        damagePhotoBox.setOrientation(LinearLayout.VERTICAL);
        damagePhotoBox.addView(btnDamagePhoto);
        damagePhotoBox.addView(tvDamageStatus);
        damagePhotoBox.addView(ivDamagePreview);
        formContainer.addView(makeCard(tr("4. የብልሽቱ ፎቶ ማስረጃ", "4. Damage Photo Evidence", "4. Ragaa Suuraa Miidhaa"), damagePhotoBox));

        EditText etNotes = makeInput(
                tr("ስለ ብልሽቱ አጭር መግለጫ ያስገቡ...", "Enter brief description...", "Ibsa gabaabaa miidhaa galchi..."),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
        );
        etNotes.setMinLines(3);
        etNotes.setGravity(Gravity.TOP | Gravity.START);
        formContainer.addView(makeCard(tr("5. ተጨማሪ ማብራሪያ", "5. Additional Notes", "5. Ibsa Dabalataa"), etNotes));

        EditText etReporter = makeInput(
                tr("ለምሳሌ፡- 09...", "e.g., 09...", "fkn., 09..."),
                InputType.TYPE_CLASS_PHONE
        );
        String savedName = prefs.getString(KEY_USER_NAME, "");
        if (!savedName.isEmpty()) etReporter.setText(savedName);
        formContainer.addView(makeCard(tr("6. ጠቋሚ ስም ወይም ስልክ", "6. Reporter Name or Phone", "6. Maqaa Ykn Bilbila Gabaasaa"), etReporter));

        TextView tvGps = makeGpsBox();
        formContainer.addView(makeCard(tr("7. GPS / መጋጠሚያ (ራስ-ሰር)", "7. GPS Coordinates (Auto)", "7. GPS / Qindeessaa (Ofumaan)"), tvGps));

        TextView tvResult = makeResultBox();
        Button btnSubmit = makeSubmitButton(tr("ጥቆማ አስገባ", "Submit Report", "Gabaasa Ergi"));
        formContainer.addView(btnSubmit);
        formContainer.addView(tvResult);

        btnSubmit.setOnClickListener(v -> {
            String location = etLocation.getText().toString().trim();
            if (location.isEmpty()) {
                etLocation.setError(tr("እባክዎ የመንገዱን ስም ወይም አካባቢ ያስገቡ", "Please enter road name or area", "Maaloo maqaa daandii ykn naannoo galchaa"));
                etLocation.requestFocus();
                return;
            }
            String coordinates = fetchCurrentCoordinates();
            tvGps.setText(coordinates);

            String type = spType.getSelectedItem().toString();
            String severity = spSeverity.getSelectedItem().toString();
            String notesDisplay = etNotes.getText().toString().trim().isEmpty()
                    ? tr("ምንም ማብራሪያ አልተሰጠም", "No notes provided", "Ibsi hin kennamne")
                    : etNotes.getText().toString().trim();
            String reporterDisplay = etReporter.getText().toString().trim().isEmpty()
                    ? tr("አልተጠቀሰም", "Not specified", "Hin ibsamne")
                    : etReporter.getText().toString().trim();

            long nowMs = System.currentTimeMillis();
            JSONObject payload = new JSONObject();
            try {
                payload.put("form_type", "road_damage");
                payload.put("road_name", location);
                payload.put("issue_type", type);
                payload.put("severity", severity);
                payload.put("description", notesDisplay);
                payload.put("damage_photo_base64", damagePhotoBase64);
                payload.put("damage_photo_name", "damage_" + nowMs + ".jpg");
                payload.put("coordinates", coordinates);
                payload.put("reporter", reporterDisplay);
            } catch (Exception ignored) {}
            int photoCount = damagePhotoBase64.isEmpty() ? 0 : 1;
            String summary = tr("✓ ጥቆማ በሚገባ ተመዝግቧል!\n\n", "✓ Report submitted successfully!\n\n", "✓ Gabaasni milkaa'inaan galmaa'eera!\n\n")
                    + tr("• አካባቢ፡ ", "• Area: ", "• Naannoo: ") + location + "\n"
                    + tr("• ዓይነት፡ ", "• Type: ", "• Gosa: ") + type + "\n"
                    + tr("• ሁኔታ፡ ", "• Severity: ", "• Haala: ") + severity + "\n"
                    + tr("• የተያያዘ ፎቶ፡ ", "• Photos: ", "• Suuraa: ") + photoCount + "\n"
                    + tr("• ማብራሪያ፡ ", "• Notes: ", "• Ibsa: ") + notesDisplay + "\n"
                    + tr("• ጠቋሚ፡ ", "• Reporter: ", "• Gabaasaa: ") + reporterDisplay + "\n"
                    + "• GPS: " + coordinates;

            submitPayload(payload, summary, btnSubmit, tr("ጥቆማ አስገባ", "Submit Report", "Gabaasa Ergi"), tvResult, () -> {
                etLocation.setText("");
                etNotes.setText("");
                damagePhotoBase64 = "";
                ivDamagePreview.setVisibility(View.GONE);
                tvDamageStatus.setText(tr("ምንም ፎቶ አልተነሳም (አማራጭ)", "No photo captured (Optional)", "Suuraan hin kaafamne (Filannoo)"));
            });
        });
    }

    // ==================== 2. PATROL FORM ====================
    private void buildPatrolForm() {
        violationPhotoBase64 = "";
        correctivePhotoBase64 = "";

        EditText etExpertName = makeInput(
                tr("የባለሙያ ሙሉ ስም ያስገቡ", "Enter officer full name", "Maqaa guutuu ogeessaa galchi"),
                InputType.TYPE_CLASS_TEXT
        );
        String savedName = prefs.getString(KEY_USER_NAME, "");
        if (!savedName.isEmpty()) etExpertName.setText(savedName);
        formContainer.addView(makeCard(tr("1. የባለሙያ ስም *", "1. Officer Name *", "1. Maqaa Ogeessaa *"), etExpertName));

        EditText etPatrolDate = makeDatePickerInput();
        formContainer.addView(makeCard(tr("2. ፓትሮል የተደረገበት ቀን *", "2. Patrol Date *", "2. Guyyaa Eegumsaa *"), etPatrolDate));

        Spinner spTeam = makeSpinner(new String[]{
                tr("ቡድን 1", "Team 1", "Garee 1"),
                tr("ቡድን 2", "Team 2", "Garee 2"),
                tr("ቡድን 3", "Team 3", "Garee 3"),
                tr("ቡድን 4", "Team 4", "Garee 4")
        });
        formContainer.addView(makeCard(tr("3. ፓትሮል ያደረገው ቡድን *", "3. Patrol Team *", "3. Garee Eegumsaa *"), spTeam));

        Spinner spSubCity = makeSpinner(new String[]{
                tr("1. አዲስ ከተማ ክፍለ ከተማ", "1. Addis Ketema Sub-City", "1. Kutaa Magaalaa Addis Katamaa"),
                tr("2. ኮልፌ ቀራኒዮ ክፍለ ከተማ", "2. Kolfe Keranio Sub-City", "2. Kutaa Magaalaa Qolfee Qaraaniiyoo")
        });
        formContainer.addView(makeCard(tr("4. ክፍለ ከተማ *", "4. Sub-City *", "4. Kutaa Magaalaa *"), spSubCity));

        String[] woredas = new String[15];
        for (int i = 0; i < 15; i++) {
            woredas[i] = String.valueOf(i + 1);
        }
        Spinner spWoreda = makeSpinner(woredas);
        formContainer.addView(makeCard(tr("5. ወረዳ (1 - 15) *", "5. Woreda (1 - 15) *", "5. Aanaa / Woreda (1 - 15) *"), spWoreda));

        EditText etResponsible = makeInput(
                tr("ጉዳት ያደረሰውን አካል / ድርጅት ያስገቡ", "Enter responsible party/org", "Qaama / dhaabbata miidhaa geessise galchi"),
                InputType.TYPE_CLASS_TEXT
        );
        formContainer.addView(makeCard(tr("6. ጉዳት ያደረሰው አካል", "6. Responsible Party", "6. Qaama Miidhaa Geessise"), etResponsible));

        EditText etRoadNo = makeInput(
                tr("የመንገድ ቁጥር ወይም ዋና መንገድ", "Road number or main road", "Lakkoofsa daandii ykn daandii guddaa"),
                InputType.TYPE_CLASS_TEXT
        );
        formContainer.addView(makeCard(tr("7. ፓትሮል የተደረገበት ቦታ (የመንገድ ቁጥር)", "7. Patrol Location (Road No.)", "7. Bakka Eegumsaa (Lakkoofsa Daandii)"), etRoadNo));
        EditText etSpecificLoc = makeInput(
                tr("ጥፋቱ የተፈጸመበት ልዩ ቦታ", "Specific location of violation", "Bakka addaa dogoggorri itti raawwatame"),
                InputType.TYPE_CLASS_TEXT
        );
        formContainer.addView(makeCard(tr("8. ጥፋቱ የተፈጸመበት (ልዩ ቦታ) *", "8. Specific Location *", "8. Bakka Addaa *"), etSpecificLoc));

        EditText etViolationType = makeInput(
                tr("በመንገዱ ላይ የደረሰ የጥፋት ዓይነት", "Type of road violation", "Gosa dogoggora daandii irratti mudate"),
                InputType.TYPE_CLASS_TEXT
        );
        formContainer.addView(makeCard(tr("9. በመንገዱ ላይ የደረሰ የጥፋት ዓይነት", "9. Violation Type", "9. Gosa Dogoggoraa"), etViolationType));

        ivViolationPreview = new ImageView(this);
        ivViolationPreview.setAdjustViewBounds(true);
        ivViolationPreview.setMaxHeight(dp(200));
        ivViolationPreview.setVisibility(View.GONE);
        LinearLayout.LayoutParams prevParams1 = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        prevParams1.setMargins(0, dp(8), 0, 0);
        ivViolationPreview.setLayoutParams(prevParams1);

        tvViolationStatus = new TextView(this);
        tvViolationStatus.setText(tr("ምንም ፎቶ አልተነሳም (አማራጭ)", "No photo captured (Optional)", "Suuraan hin kaafamne (Filannoo)"));
        tvViolationStatus.setTextSize(12.5f);
        tvViolationStatus.setTextColor(Color.parseColor(TEXT_MUTED));
        tvViolationStatus.setPadding(0, dp(6), 0, 0);

        Button btnViolationPhoto = makeSecondaryButton(tr("📷 የጥፋቱን ፎቶ አንሳ", "📷 Capture Violation Photo", "📷 Suuraa Dogoggoraa Kaasi"));
        btnViolationPhoto.setOnClickListener(v -> openCameraForTarget(1));

        LinearLayout violationPhotoBox = new LinearLayout(this);
        violationPhotoBox.setOrientation(LinearLayout.VERTICAL);
        violationPhotoBox.addView(btnViolationPhoto);
        violationPhotoBox.addView(tvViolationStatus);
        violationPhotoBox.addView(ivViolationPreview);
        formContainer.addView(makeCard(tr("10. የጥፋቱ ዓይነት በፎቶ", "10. Violation Photo", "10. Suuraa Dogoggoraa"), violationPhotoBox));

        Spinner spDamageLevel = makeSpinner(new String[]{
                tr("ከፍተኛ", "High", "Olaanaa"),
                tr("መጠነኛ ያለበት", "Moderate", "Giddugaleessa"),
                tr("ዝቅተኛ", "Low", "Gadi aanaa")
        });
        formContainer.addView(makeCard(tr("11. የመንገዱ ጉዳት መጠን", "11. Road Damage Level", "11. Sadarkaa Miidhaa Daandii"), spDamageLevel));

        Spinner spActionTaken = makeSpinner(new String[]{
                tr("የቃል ማስጠንቀቂያ ተሰጥቷል", "Verbal warning given", "Akeekkachiisni afaanii kennameera"),
                tr("የጽሑፍ ማስጠንቀቂያ ተሰጥቷል", "Written warning given", "Akeekkachiisni barreeffamaa kennameera")
        });
        formContainer.addView(makeCard(tr("12. የተወሰደ እርምጃ", "12. Action Taken", "12. Tarkaanfii Fudhatame"), spActionTaken));

        Spinner spCorrective = makeSpinner(new String[]{
                tr("ጉዳት ያደረሰው አካል የጉዳት ካሳ ተጠይቋል", "Compensation requested", "Kaffaltiin beenyaa gaafatameera"),
                tr("ንብረቱ እንዲወረስ ተደርጓል", "Property confiscated", "Qabeenyi akka dhaalamu taasifameera")
        });
        formContainer.addView(makeCard(tr("13. የተወሰደ ማስተካከያ", "13. Corrective Action", "13. Tarkaanfii Sirreeffamaa"), spCorrective));

        ivCorrectivePreview = new ImageView(this);
        ivCorrectivePreview.setAdjustViewBounds(true);
        ivCorrectivePreview.setMaxHeight(dp(200));
        ivCorrectivePreview.setVisibility(View.GONE);
        LinearLayout.LayoutParams prevParams2 = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        prevParams2.setMargins(0, dp(8), 0, 0);
        ivCorrectivePreview.setLayoutParams(prevParams2);
        tvCorrectiveStatus = new TextView(this);
        tvCorrectiveStatus.setText(tr("ምንም ፎቶ አልተነሳም (አማራጭ)", "No photo captured (Optional)", "Suuraan hin kaafamne (Filannoo)"));
        tvCorrectiveStatus.setTextSize(12.5f);
        tvCorrectiveStatus.setTextColor(Color.parseColor(TEXT_MUTED));
        tvCorrectiveStatus.setPadding(0, dp(6), 0, 0);

        Button btnCorrectivePhoto = makeSecondaryButton(tr("📷 የተወሰደ ማስተካከያ በፎቶ አንሳ", "📷 Capture Corrective Photo",
