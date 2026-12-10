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
    private static final String KEY_LANG = "app_lang";
    private static final String KEY_PHOTO_SIZE = "photo_max_dim";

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
    private int activeTab = 0;

    private int currentPhotoTarget = 1;

    private String damagePhotoBase64 = "";
    private ImageView ivDamagePreview;
    private TextView tvDamageStatus;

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
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD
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

            String welcomeMsg = tr("እንኳን ደህና መጡ፡ ", "Welcome, ", "Baga nagaan dhuftan: ") + name;
            Toast.makeText(this, welcomeMsg, Toast.LENGTH_SHORT).show();
            buildMainWorkspace();
        });

        rootLayout.addView(body);
    }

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
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD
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

        Button btnCorrectivePhoto = makeSecondaryButton(tr("📷 የተወሰደ ማስተካከያ በፎቶ አንሳ", "📷 Capture Corrective Photo", "📷 Suuraa Sirreeffamaa Kaasi"));
        btnCorrectivePhoto.setOnClickListener(v -> openCameraForTarget(2));

        LinearLayout correctivePhotoBox = new LinearLayout(this);
        correctivePhotoBox.setOrientation(LinearLayout.VERTICAL);
        correctivePhotoBox.addView(btnCorrectivePhoto);
        correctivePhotoBox.addView(tvCorrectiveStatus);
        correctivePhotoBox.addView(ivCorrectivePreview);
        formContainer.addView(makeCard(tr("14. የተወሰደ ማስተካከያ በፎቶ", "14. Corrective Photo", "14. Suuraa Tarkaanfii Sirreeffamaa"), correctivePhotoBox));

        EditText etNoWarning = makeInput(
                tr("ማስጠንቀቂያ ካልተሰጠ ምክንያቱን ያስገቡ", "Reason if no warning given", "Sababa akeekkachiisni hin kennamneef galchi"),
                InputType.TYPE_CLASS_TEXT
        );
        formContainer.addView(makeCard(tr("15. ማስጠንቀቂያ ያልተሰጠበት ምክንያት", "15. Reason for No Warning", "15. Sababa Akeekkachiisa Dhabuu"), etNoWarning));

        EditText etDistance = makeInput(
                tr("ለምሳሌ፡- 5.2 km", "e.g., 5.2 km", "fkn., 5.2 km"),
                InputType.TYPE_CLASS_TEXT
        );
        formContainer.addView(makeCard(tr("16. የተሸፈነ ርቀት (Distance Coverage)", "16. Distance Coverage", "16. Fageenya Haguuggame"), etDistance));

        TextView tvGps = makeGpsBox();
        formContainer.addView(makeCard(tr("17. GPS / መጋጠሚያ (ራስ-ሰር)", "17. GPS Coordinates (Auto)", "17. GPS / Qindeessaa (Ofumaan)"), tvGps));

        TextView tvResult = makeResultBox();
        Button btnSubmit = makeSubmitButton(tr("የፓትሮል ሪፖርት አስገባ", "Submit Patrol Report", "Gabaasa Eegumsaa Ergi"));
        formContainer.addView(btnSubmit);
        formContainer.addView(tvResult);

        btnSubmit.setOnClickListener(v -> {
            String expertName = etExpertName.getText().toString().trim();
            String specificLoc = etSpecificLoc.getText().toString().trim();
            if (expertName.isEmpty()) {
                etExpertName.setError(tr("እባክዎ የባለሙያውን ስም ያስገቡ", "Please enter officer name", "Maaloo maqaa ogeessaa galchaa"));
                etExpertName.requestFocus();
                return;
            }
            if (specificLoc.isEmpty()) {
                etSpecificLoc.setError(tr("እባክዎ ጥፋቱ የተፈጸመበትን ልዩ ቦታ ያስገቡ", "Please enter specific location", "Maaloo bakka addaa galchaa"));
                etSpecificLoc.requestFocus();
                return;
            }

            String coordinates = fetchCurrentCoordinates();
            tvGps.setText(coordinates);

            String patrolDate = etPatrolDate.getText().toString().trim();
            String team = spTeam.getSelectedItem().toString();
            String subCity = spSubCity.getSelectedItem().toString();
            String woreda = spWoreda.getSelectedItem().toString();
            String responsible = etResponsible.getText().toString().trim();
            String roadNo = etRoadNo.getText().toString().trim();
            String violationType = etViolationType.getText().toString().trim();
            String damageLevel = spDamageLevel.getSelectedItem().toString();
            String actionTaken = spActionTaken.getSelectedItem().toString();
            String corrective = spCorrective.getSelectedItem().toString();
            String noWarning = etNoWarning.getText().toString().trim();
            String distance = etDistance.getText().toString().trim();
            long nowMs = System.currentTimeMillis();
            JSONObject payload = new JSONObject();
            try {
                payload.put("form_type", "patrol");
                payload.put("expert_name", expertName);
                payload.put("patrol_date", patrolDate);
                payload.put("patrol_team", team);
                payload.put("sub_city", subCity);
                payload.put("woreda", woreda);
                payload.put("responsible_party", responsible);
                payload.put("road_number", roadNo);
                payload.put("specific_location", specificLoc);
                payload.put("violation_type", violationType);
                payload.put("violation_photo_base64", violationPhotoBase64);
                payload.put("violation_photo_name", "violation_" + nowMs + ".jpg");
                payload.put("damage_level", damageLevel);
                payload.put("action_taken", actionTaken);
                payload.put("corrective_action", corrective);
                payload.put("corrective_photo_base64", correctivePhotoBase64);
                payload.put("corrective_photo_name", "corrective_" + nowMs + ".jpg");
                payload.put("no_warning_reason", noWarning);
                payload.put("distance_coverage", distance);
                payload.put("coordinates", coordinates);
            } catch (Exception ignored) {}

            int photoCount = (violationPhotoBase64.isEmpty() ? 0 : 1) + (correctivePhotoBase64.isEmpty() ? 0 : 1);
            String summary = tr("✓ የፓትሮል ሪፖርት ተመዝግቧል!\n\n", "✓ Patrol report submitted!\n\n", "✓ Gabaasni eegumsaa galmaa'eera!\n\n")
                    + tr("• ባለሙያ፡ ", "• Officer: ", "• Ogeessa: ") + expertName + "\n"
                    + tr("• ቀን፡ ", "• Date: ", "• Guyyaa: ") + patrolDate + "\n"
                    + tr("• ቡድን፡ ", "• Team: ", "• Garee: ") + team + "\n"
                    + tr("• ልዩ ቦታ፡ ", "• Location: ", "• Bakka: ") + specificLoc + "\n"
                    + tr("• የተያያዙ ፎቶዎች፡ ", "• Photos: ", "• Suuraa: ") + photoCount + "\n"
                    + "• GPS: " + coordinates;

            submitPayload(payload, summary, btnSubmit, tr("የፓትሮል ሪፖርት አስገባ", "Submit Patrol Report", "Gabaasa Eegumsaa Ergi"), tvResult, () -> {
                etResponsible.setText("");
                etRoadNo.setText("");
                etSpecificLoc.setText("");
                etViolationType.setText("");
                etNoWarning.setText("");
                etDistance.setText("");
                violationPhotoBase64 = "";
                correctivePhotoBase64 = "";
                ivViolationPreview.setVisibility(View.GONE);
                ivCorrectivePreview.setVisibility(View.GONE);
                tvViolationStatus.setText(tr("ምንም ፎቶ አልተነሳም (አማራጭ)", "No photo captured (Optional)", "Suuraan hin kaafamne (Filannoo)"));
                tvCorrectiveStatus.setText(tr("ምንም ፎቶ አልተነሳም (አማራጭ)", "No photo captured (Optional)", "Suuraan hin kaafamne (Filannoo)"));
            });
        });
    }

    private void buildFuelForm() {
        EditText etPlate = makeInput(
                tr("ለምሳሌ፡- AA-3-12345 ወይም Mach-04", "e.g., AA-3-12345 or Mach-04", "fkn., AA-3-12345 ykn Mach-04"),
                InputType.TYPE_CLASS_TEXT
        );
        formContainer.addView(makeCard(tr("1. የመኪና / ማሽነሪ ታርጋ ወይም መለያ *", "1. Vehicle / Machinery Plate or ID *", "1. Taarikaa Ykn Eenyummaa Maashinarii *"), etPlate));

        Spinner spVehicleType = makeSpinner(new String[]{
                "Grader",
                "Dozer",
                "Excavator",
                "Dump Truck",
                "Roller / Compactor",
                tr("ሌላ ማሽነሪ / ተሽከርካሪ", "Other Machinery / Vehicle", "Maashinarii / Konkolaataa Biraa")
        });
        formContainer.addView(makeCard(tr("2. የማሽነሪው / ተሽከርካሪው ዓይነት *", "2. Machinery / Vehicle Type *", "2. Gosa Maashinarii / Konkolaataa *"), spVehicleType));
                Spinner spFuelType = makeSpinner(new String[]{
                tr("ናፍጣ (Diesel)", "Diesel", "Naaftaa (Diesel)"),
                tr("ቤንዚን (Petrol)", "Petrol", "Benzii (Petrol)")
        });
        formContainer.addView(makeCard(tr("3. የነዳጅ ዓይነት *", "3. Fuel Type *", "3. Gosa Boba'aa *"), spFuelType));

        EditText etLiters = makeInput(
                tr("ለምሳሌ፡- 150", "e.g., 150", "fkn., 150"),
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL
        );
        formContainer.addView(makeCard(tr("4. የተሞላው የነዳጅ መጠን (በሊትር) *", "4. Fuel Volume (Liters) *", "4. Hamma Boba'aa (Liitiraan) *"), etLiters));

        EditText etOdometer = makeInput(
                tr("የኪሎሜትር ወይም የሰዓት ንባብ", "KM or Hour meter reading", "Dubbisa KM ykn Sa'aatii"),
                InputType.TYPE_CLASS_TEXT
        );
        formContainer.addView(makeCard(tr("5. የኪሎሜትር / ሰዓት ንባብ", "5. Odometer / Hour Reading", "5. Dubbisa Odometer / Sa'aatii"), etOdometer));

        EditText etStation = makeInput(
                tr("የመሥሪያ ቤት ዴፖ ወይም የማደያ ስም", "Depot or fuel station name", "Maqaa Buufata Boba'aa / Depot"),
                InputType.TYPE_CLASS_TEXT
        );
        formContainer.addView(makeCard(tr("6. የነዳጅ ማደያ / ዴፖ", "6. Fuel Station / Depot", "6. Buufata Boba'aa / Depot"), etStation));

        EditText etVoucher = makeInput(
                tr("የደረሰኝ / ኩፖን ቁጥር", "Receipt / Coupon / Voucher No.", "Lakkoofsa Kuupoonii / Naxxantee"),
                InputType.TYPE_CLASS_TEXT
        );
        formContainer.addView(makeCard(tr("7. የደረሰኝ / ኩፖን ቁጥር", "7. Voucher / Coupon No.", "7. Lakkoofsa Kuupoonii"), etVoucher));

        EditText etOperator = makeInput(
                tr("የአሽከርካሪው / ኦፕሬተሩ ስም", "Driver / Operator name", "Maqaa Konkolaachisaa / Operator"),
                InputType.TYPE_CLASS_TEXT
        );
        String savedName = prefs.getString(KEY_USER_NAME, "");
        if (!savedName.isEmpty()) etOperator.setText(savedName);
        formContainer.addView(makeCard(tr("8. የአሽከርካሪው / ኦፕሬተሩ ስም *", "8. Driver / Operator Name *", "8. Maqaa Konkolaachisaa / Operator *"), etOperator));

        EditText etNotes = makeInput(
                tr("ተጨማሪ ማብራሪያ...", "Additional notes...", "Ibsa dabalataa..."),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
        );
        etNotes.setMinLines(2);
        formContainer.addView(makeCard(tr("9. ተጨማሪ ማብራሪያ", "9. Additional Notes", "9. Ibsa Dabalataa"), etNotes));

        TextView tvGps = makeGpsBox();
        formContainer.addView(makeCard(tr("10. GPS / መጋጠሚያ (ራስ-ሰር)", "10. GPS Coordinates (Auto)", "10. GPS / Qindeessaa (Ofumaan)"), tvGps));

        TextView tvResult = makeResultBox();
        Button btnSubmit = makeSubmitButton(tr("የነዳጅ መረጃ አስገባ", "Submit Fuel Log", "Galmee Boba'aa Ergi"));
        formContainer.addView(btnSubmit);
        formContainer.addView(tvResult);

        btnSubmit.setOnClickListener(v -> {
            String plate = etPlate.getText().toString().trim();
            String liters = etLiters.getText().toString().trim();
            String operator = etOperator.getText().toString().trim();

            if (plate.isEmpty()) {
                etPlate.setError(tr("እባክዎ ታርጋ ወይም መለያ ያስገቡ", "Please enter plate or ID", "Maaloo taarikaa ykn ID galchaa"));
                etPlate.requestFocus();
                return;
            }
            if (liters.isEmpty()) {
                etLiters.setError(tr("እባክዎ የተሞላውን ሊትር ያስገቡ", "Please enter liters", "Maaloo hamma liitiraa galchaa"));
                etLiters.requestFocus();
                return;
            }
            if (operator.isEmpty()) {
                etOperator.setError(tr("እባክዎ የአሽከርካሪውን/ኦፕሬተሩን ስም ያስገቡ", "Please enter operator name", "Maaloo maqaa operator galchaa"));
                etOperator.requestFocus();
                return;
            }

            String coordinates = fetchCurrentCoordinates();
            tvGps.setText(coordinates);
            String vehicleType = spVehicleType.getSelectedItem().toString();
            String fuelType = spFuelType.getSelectedItem().toString();
            String odometer = etOdometer.getText().toString().trim();
            String station = etStation.getText().toString().trim();
            String voucher = etVoucher.getText().toString().trim();
            String notes = etNotes.getText().toString().trim();

            JSONObject payload = new JSONObject();
            try {
                payload.put("form_type", "fuel");
                payload.put("plate_number", plate);
                payload.put("vehicle_type", vehicleType);
                payload.put("fuel_type", fuelType);
                payload.put("liters", liters);
                payload.put("odometer", odometer);
                payload.put("fuel_station", station);
                payload.put("voucher_number", voucher);
                payload.put("operator_name", operator);
                payload.put("coordinates", coordinates);
                payload.put("notes", notes);
            } catch (Exception ignored) {}

            String summary = tr("✓ የነዳጅ መረጃ ተመዝግቧል!\n\n", "✓ Fuel log submitted!\n\n", "✓ Galmeen boba'aa galmaa'eera!\n\n")
                    + tr("• ታርጋ/መለያ፡ ", "• Plate/ID: ", "• Taarikaa/ID: ") + plate + " (" + vehicleType + ")\n"
                    + tr("• ነዳጅ፡ ", "• Fuel: ", "• Boba'aa: ") + liters + " L (" + fuelType + ")\n"
                    + tr("• ኦፕሬተር፡ ", "• Operator: ", "• Operator: ") + operator + "\n"
                    + "• GPS: " + coordinates;

            submitPayload(payload, summary, btnSubmit, tr("የነዳጅ መረጃ አስገባ", "Submit Fuel Log", "Galmee Boba'aa Ergi"), tvResult, () -> {
                etPlate.setText("");
                etLiters.setText("");
                etOdometer.setText("");
                etStation.setText("");
                etVoucher.setText("");
                etNotes.setText("");
            });
        });
    }

    private Bitmap resizeBitmap(Bitmap src, int maxDim) {
        int w = src.getWidth();
        int h = src.getHeight();
        if (w <= maxDim && h <= maxDim) return src;
        float scale = Math.min((float) maxDim / w, (float) maxDim / h);
        int newW = Math.round(w * scale);
        int newH = Math.round(h * scale);
        return Bitmap.createScaledBitmap(src, newW, newH, true);
    }

    private String bitmapToBase64(Bitmap bitmap, int quality) {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, baos);
        return Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP);
    }

    private interface OnClearFields {
        void clear();
    }

    private void submitPayload(
            JSONObject payload,
            String summaryText,
            Button btnSubmit,
            String defaultBtnText,
            TextView tvResult,
            OnClearFields onClear
    ) {
        String targetUrl = prefs.getString(KEY_WEB_APP_URL, DEFAULT_WEB_APP_URL).trim();
        if (targetUrl.isEmpty()) {
            Toast.makeText(this, tr("Web App URL አልተገባም", "Web App URL missing", "Web App URL hin galmoofne"), Toast.LENGTH_LONG).show();
            return;
        }

        btnSubmit.setEnabled(false);
        btnSubmit.setText(tr("እየተላከ ነው...", "Sending...", "Ergaa jira..."));

        new Thread(() -> {
            HttpURLConnection conn = null;
            try {
                URL url = new URL(targetUrl);
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                conn.setInstanceFollowRedirects(true);
                conn.setDoOutput(true);
                conn.setConnectTimeout(30000);
                conn.setReadTimeout(30000);
                try (OutputStream os = conn.getOutputStream()) {
                    byte[] input = payload.toString().getBytes(StandardCharsets.UTF_8);
                    os.write(input, 0, input.length);
                    os.flush();
                }

                int code = conn.getResponseCode();
                InputStream stream = (code >= 200 && code < 300) ? conn.getInputStream() : conn.getErrorStream();
                StringBuilder sb = new StringBuilder();
                if (stream != null) {
                    try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                        String line;
                        while ((line = reader.readLine()) != null) {
                            sb.append(line);
                        }
                    }
                }
                String responseText = sb.toString();

                runOnUiThread(() -> {
                    btnSubmit.setEnabled(true);
                    btnSubmit.setText(defaultBtnText);
                    if (code >= 200 && code < 300 && !responseText.contains("\"status\":\"error\"")) {
                        tvResult.setText(summaryText);
                        tvResult.setVisibility(View.VISIBLE);
                        onClear.clear();
                        Toast.makeText(this, tr("መረጃው በትክክል ተልኳል", "Data sent successfully", "Odeeffannoon milkaa'inaan ergameera"), Toast.LENGTH_SHORT).show();
                    } else {
                        String errCodeMsg = tr("መላክ አልተሳካም (HTTP ", "Send failed (HTTP ", "Erguun hin milkoofne (HTTP ") + code + ")";
                        Toast.makeText(this, errCodeMsg, Toast.LENGTH_LONG).show();
                    }
                });
            } catch (Exception e) {
                String err = e.getMessage() != null ? e.getMessage() : tr("የኔትወርክ ችግር", "Network error", "Rakkina neetworkii");
                String fullErrMsg = tr("መላክ አልተሳካም፡ ", "Send failed: ", "Erguun hin milkoofne: ") + err;
                runOnUiThread(() -> {
                    btnSubmit.setEnabled(true);
                    btnSubmit.setText(defaultBtnText);
                    Toast.makeText(this, fullErrMsg, Toast.LENGTH_LONG).show();
                });
            } finally {
                if (conn != null) conn.disconnect();
            }
        }).start();
    }

    private void ensureAppPermissions() {
        String[] needed = new String[]{
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
                Manifest.permission.CAMERA
        };
        boolean allGranted = true;
        for (String perm : needed) {
            if (ContextCompat.checkSelfPermission(this, perm) != PackageManager.PERMISSION_GRANTED) {
                allGranted = false;
                break;
            }
        }
        if (!allGranted) {
            ActivityCompat.requestPermissions(this, needed, PERMISSIONS_REQUEST_CODE);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == PERMISSIONS_REQUEST_CODE) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                    && (activeTab == 1 || activeTab == 0)) {
                try {
                    takePhotoLauncher.launch(null);
                } catch (Exception ignored) {}
            } else if (prefs.getBoolean(KEY_LOGGED_IN, false)) {
                switchTab(activeTab);
            }
        }
    }

    private String fetchCurrentCoordinates() {
        boolean fine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        boolean coarse = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        if (!fine && !coarse) return tr("ፈቃድ አልተሰጠም", "Permission denied", "Hayyamni hin kennamne");

        try {
            LocationManager lm = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
            if (lm == null) return tr("GPS አልተገኘም", "GPS unavailable", "GPS hin argamne");

            Location best = null;
            for (String provider : lm.getProviders(true)) {
                Location loc = lm.getLastKnownLocation(provider);
                if (loc != null && (best == null || loc.getAccuracy() < best.getAccuracy())) {
                    best = loc;
                }
            }
            if (best != null) {
                return String.format(Locale.US, "%.6f, %.6f", best.getLatitude(), best.getLongitude());
            }
            return tr("GPS አልተገኘም (Location ያብሩ)", "GPS unavailable (Enable Location)", "GPS hin argamne (Location bani)");
        } catch (Exception e) {
            return tr("GPS አልተገኘም", "GPS unavailable", "GPS hin argamne");
        }
    }

    private EditText makeDatePickerInput() {
        EditText et = makeInput(tr("ቀን ይምረጡ", "Pick date", "Guyyaa filadhu"), InputType.TYPE_CLASS_TEXT);
        et.setFocusable(false);
        et.setClickable(true);
        Calendar cal = Calendar.getInstance();
        String today = String.format(Locale.US, "%02d/%02d/%04d",
                cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH), cal.get(Calendar.YEAR));
        et.setText(today);
        et.setOnClickListener(v -> new DatePickerDialog(this, (view, year, month, dayOfMonth) -> {
            String picked = String.format(Locale.US, "%02d/%02d/%04d", month + 1, dayOfMonth, year);
            et.setText(picked);
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show());
        return et;
    }

    private Spinner makeSpinner(String[] items) {
        Spinner sp = new Spinner(this);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, items);
        sp.setAdapter(adapter);
        sp.setBackground(makeFieldBox(FIELD_BG, BORDER_SOFT, 10));
        sp.setPadding(dp(10), dp(6), dp(10), dp(6));
        return sp;
    }

    private TextView makeGpsBox() {
        TextView tv = new TextView(this);
        tv.setText(fetchCurrentCoordinates());
        tv.setTextSize(13.5f);
        tv.setTextColor(Color.parseColor(TEXT_DARK));
        tv.setBackground(makeFieldBox(FIELD_BG, BORDER_SOFT, 10));
        tv.setPadding(dp(12), dp(12), dp(12), dp(12));
        return tv;
    }

    private Button makeSecondaryButton(String text) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setTextColor(Color.parseColor(PRIMARY_DARK));
        btn.setTextSize(13.5f);
        btn.setTypeface(null, Typeface.BOLD);
        btn.setAllCaps(false);
        btn.setBackground(makeFieldBox("#E0F2F1", PRIMARY_ACCENT, 10));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(46));
        btn.setLayoutParams(params);
        return btn;
    }

    private Button makeSubmitButton(String text) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setTextColor(Color.WHITE);
        btn.setTextSize(15.5f);
        btn.setTypeface(null, Typeface.BOLD);
        btn.setBackground(makeFieldBox(PRIMARY_ACCENT, PRIMARY_DARK, 12));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(52));
        params.setMargins(0, dp(4), 0, dp(14));
        btn.setLayoutParams(params);
        return btn;
    }
        private TextView makeResultBox() {
        TextView tv = new TextView(this);
        tv.setTextSize(13.5f);
        tv.setTextColor(Color.parseColor("#064E3B"));
        tv.setBackground(makeFieldBox("#D1FAE5", "#34D399", 12));
        tv.setPadding(dp(14), dp(14), dp(14), dp(14));
        tv.setVisibility(View.GONE);
        return tv;
    }

    private LinearLayout makeCard(String labelText, View fieldView) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(makeFieldBox(CARD_WHITE, BORDER_SOFT, 14));
        card.setPadding(dp(14), dp(12), dp(14), dp(14));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, 0, 0, dp(12));
        card.setLayoutParams(params);

        TextView label = new TextView(this);
        label.setText(labelText);
        label.setTextSize(13.5f);
        label.setTypeface(null, Typeface.BOLD);
        label.setTextColor(Color.parseColor(TEXT_DARK));
        label.setPadding(0, 0, 0, dp(8));
        card.addView(label);
        card.addView(fieldView);
        return card;
    }

    private EditText makeInput(String hint, int inputType) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setInputType(inputType);
        et.setTextColor(Color.parseColor(TEXT_DARK));
        et.setHintTextColor(Color.parseColor(TEXT_MUTED));
        et.setTextSize(14f);
        et.setBackground(makeFieldBox(FIELD_BG, BORDER_SOFT, 10));
        et.setPadding(dp(12), dp(12), dp(12), dp(12));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        et.setLayoutParams(params);
        return et;
    }

    private GradientDrawable makeFieldBox(String fillHex, String strokeHex, int radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(Color.parseColor(fillHex));
        gd.setStroke(dp(1), Color.parseColor(strokeHex));
        gd.setCornerRadius(dp(radiusDp));
        return gd;
    }

    private int dp(int value) {
        float density = getResources().getDisplayMetrics().density;
        return Math.round(value * density);
    }
}
