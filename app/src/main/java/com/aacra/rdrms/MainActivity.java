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
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    private static final String PREFS_NAME = "rdrms_prefs";
    private static final String KEY_LANG = "lang"; // 0 = Amharic, 1 = English, 2 = Afaan Oromoo
    private static final String KEY_USER_NAME = "user_name";
    private static final String KEY_USER_PIN_HASH = "user_pin_hash";
    private static final String KEY_LOGGED_IN = "logged_in";
    private static final String KEY_WEB_APP_URL = "web_app_url";

    private static final String DEFAULT_PIN = "1234";
    private static final String DEFAULT_WEB_APP_URL = "https://script.google.com/macros/s/REPLACE_WITH_YOUR_DEPLOYMENT_ID/exec";

    private static final int BG_PRIMARY = Color.parseColor("#0F172A");
    private static final int BG_CARD = Color.parseColor("#1E293B");
    private static final int BG_INPUT = Color.parseColor("#0B1220");
    private static final int BORDER_COLOR = Color.parseColor("#334155");
    private static final int ACCENT_BLUE = Color.parseColor("#2563EB");
    private static final int ACCENT_GREEN = Color.parseColor("#16A34A");
    private static final int TEXT_PRIMARY = Color.parseColor("#F8FAFC");
    private static final int TEXT_MUTED = Color.parseColor("#94A3B8");

    private SharedPreferences prefs;
    private int currentLang = 0;
    private String currentScreen = "login"; // login, home, patrol, fuel, damage, settings

    private Bitmap capturedBitmap;
    private ImageView ivPreview;
    private TextView tvPhotoStatus;
    private TextView tvLocationValue;
    private String currentLocationLink = "";

    private final ActivityResultLauncher<Void> takePhotoLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicturePreview(), bitmap -> {
                if (bitmap != null) {
                    capturedBitmap = bitmap;
                    if (ivPreview != null) {
                        ivPreview.setImageBitmap(bitmap);
                        ivPreview.setVisibility(View.VISIBLE);
                    }
                    if (tvPhotoStatus != null) {
                        tvPhotoStatus.setText(tr(
                                "ፎቶ ተነስቷል (ለመላክ ዝግጁ)",
                                "Photo captured (ready to upload)",
                                "Suuraan ka'eera (erguuf qophiidha)"
                        ));
                    }
                }
            });
            private final ActivityResultLauncher<String[]> requestPermissionsLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                Boolean cam = result.get(Manifest.permission.CAMERA);
                if (Boolean.TRUE.equals(cam)) {
                    takePhotoLauncher.launch(null);
                } else {
                    fetchLocationLink();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Window window = getWindow();
        if (window != null) {
            window.setStatusBarColor(BG_PRIMARY);
            window.setNavigationBarColor(BG_PRIMARY);
        }

        prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        currentLang = prefs.getInt(KEY_LANG, 0);

        if (!prefs.contains(KEY_USER_PIN_HASH)) {
            prefs.edit().putString(KEY_USER_PIN_HASH, hashPin(DEFAULT_PIN)).apply();
        }

        boolean loggedIn = prefs.getBoolean(KEY_LOGGED_IN, false);
        String savedName = prefs.getString(KEY_USER_NAME, "").trim();
        renderScreen(loggedIn && !savedName.isEmpty() ? "home" : "login");
    }

    private String tr(String am, String en, String om) {
        if (currentLang == 1) return en;
        if (currentLang == 2) return om;
        return am;
    }

    private int dp(int value) {
        float density = getResources().getDisplayMetrics().density;
        return Math.round(value * density);
    }

    private String hashPin(String pin) {
        if (pin == null) return "";
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(pin.trim().getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : bytes) {
                String h = Integer.toHexString(0xff & b);
                if (h.length() == 1) sb.append('0');
                sb.append(h);
            }
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }

    private void renderScreen(String screen) {
        currentScreen = screen;
        capturedBitmap = null;
        currentLocationLink = "";

        ScrollView scrollView = new ScrollView(this);
        scrollView.setBackgroundColor(BG_PRIMARY);
        scrollView.setFillViewport(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG_PRIMARY);
        root.setPadding(dp(16), dp(18), dp(16), dp(28));
        scrollView.addView(root);

        LinearLayout headerCard = makeCard(
                tr("RDRMS — የመንገድ መረጃ ሥርዓት", "RDRMS — Road Data System", "RDRMS — Sirna Odeeffannoo Daandii"),
                tr("ምዕራብ አዲስ አበባ መንገድ ኔትዎርክ ማኔጅመንት", "West Addis Ababa Road Network Management", "Bulchiinsa Neetwoorkii Daandii Addis Ababaa Dhihaa"),
                null
        );
        root.addView(headerCard);

        if ("login".equals(screen)) {
            buildLoginScreen(root);
        } else if ("home".equals(screen)) {
            buildHomeScreen(root);
        } else if ("patrol".equals(screen)) {
            buildReportForm(root, "patrol", tr("የመንገድ ፓትሮል ሪፖርት", "Road Patrol Report", "Gabaasa Patroolii Daandii"));
        } else if ("fuel".equals(screen)) {
            buildReportForm(root, "fuel", tr("የከባድ መኪና ነዳጅ ክትትል", "Heavy Vehicle Fuel Log", "Galmee Boba'aa Konkolaataa Guddaa"));
        } else if ("damage".equals(screen)) {
            buildReportForm(root, "damage", tr("የመንገድ ብልሽት ሪፖርት", "Road Damage Report", "Gabaasa Miidhama Daandii"));
        } else if ("settings".equals(screen)) {
            buildSettingsScreen(root);
        }

        setContentView(scrollView);
    }
        private LinearLayout makeLanguageCard() {
        Spinner spLang = makeSpinner(new String[]{
                "አማርኛ (Amharic)",
                "English",
                "Afaan Oromoo"
        });
        spLang.setSelection(currentLang, false);
        spLang.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (position != currentLang) {
                    currentLang = position;
                    prefs.edit().putInt(KEY_LANG, currentLang).apply();
                    renderScreen(currentScreen);
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        return makeCard(
                tr("ቋንቋ ይምረጡ", "Select Language", "Afaan Filadhu"),
                tr("አማርኛ / English / Afaan Oromoo", "Amharic / English / Afaan Oromoo", "Afaan Oromoo / Amharic / English"),
                spLang
        );
    }

    private void buildLoginScreen(LinearLayout body) {
        body.addView(makeLanguageCard());

        EditText etName = makeInput(
                tr("የባለሙያ ስም ያስገቡ", "Enter officer name", "Maqaa ogeessaa galchi"),
                InputType.TYPE_CLASS_TEXT
        );
        String savedName = prefs.getString(KEY_USER_NAME, "");
        if (!savedName.isEmpty()) {
            etName.setText(savedName);
        }
        body.addView(makeCard(
                tr("1. የተጠቃሚ ስም", "1. Officer Name", "1. Maqaa Fayyadamaa"),
                null,
                etName
        ));

        EditText etPin = makeInput(
                tr("PIN ያስገቡ (ነባሪ: 1234)", "Enter PIN (Default: 1234)", "PIN galchi (Dursee: 1234)"),
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD
        );
        body.addView(makeCard(
                tr("2. የመግቢያ PIN", "2. Access PIN", "2. PIN Seensaa"),
                null,
                etPin
        ));

        Button btnLogin = makePrimaryButton(tr("ግባ (Login)", "Login", "Seeni (Login)"), ACCENT_BLUE);
        body.addView(btnLogin);

        TextView tvHint = new TextView(this);
        tvHint.setText(tr(
                "ማሳሰቢያ፡ ነባሪ PIN 1234 ሆኖ ከገቡ በኋላ በSettings ውስጥ መቀየር ይችላሉ። PIN በSHA-256 ተጠብቆ ይቀመጣል።",
                "Note: Default PIN is 1234; you can change it in Settings. PIN is stored as a SHA-256 hash.",
                "Hubachiisa: PIN dursee 1234 dha; erga seentanii booda Settings keessatti jijjiiruu dandeessu. PIN SHA-256 dhaan eegama."
        ));
        tvHint.setTextSize(12.5f);
        tvHint.setTextColor(TEXT_MUTED);
        tvHint.setPadding(dp(4), dp(8), dp(4), dp(4));
        body.addView(tvHint);

        btnLogin.setOnClickListener(v -> {
            String name = etName.getText().toString().trim();
            String pin = etPin.getText().toString().trim();

            if (name.isEmpty()) {
                Toast.makeText(this, tr("እባክዎ ስም ያስገቡ", "Please enter your name", "Maaloo maqaa galchi"), Toast.LENGTH_SHORT).show();
                return;
            }
            if (pin.isEmpty()) {
                Toast.makeText(this, tr("እባክዎ PIN ያስገቡ", "Please enter your PIN", "Maaloo PIN galchi"), Toast.LENGTH_SHORT).show();
                return;
            }

            String expectedHash = prefs.getString(KEY_USER_PIN_HASH, hashPin(DEFAULT_PIN));
            String enteredHash = hashPin(pin);

            if (!enteredHash.isEmpty() && enteredHash.equals(expectedHash)) {
                prefs.edit()
                        .putString(KEY_USER_NAME, name)
                        .putBoolean(KEY_LOGGED_IN, true)
                        .apply();
                renderScreen("home");
            } else {
                Toast.makeText(this, tr("የተሳሳተ PIN ነው", "Invalid PIN", "PIN dogoggora"), Toast.LENGTH_SHORT).show();
            }
        });
    }
        private void buildHomeScreen(LinearLayout body) {
        String officer = prefs.getString(KEY_USER_NAME, "");
        body.addView(makeCard(
                tr("እንኳን ደህና መጡ", "Welcome", "Baga Nagaan Dhuftan"),
                tr("ባለሙያ፡ ", "Officer: ", "Ogeessa: ") + officer,
                null
        ));

        Button btnPatrol = makePrimaryButton(
                tr("1. የመንገድ ፓትሮል ሪፖርት", "1. Road Patrol Report", "1. Gabaasa Patroolii Daandii"),
                ACCENT_BLUE
        );
        btnPatrol.setOnClickListener(v -> renderScreen("patrol"));
        body.addView(btnPatrol);

        Button btnFuel = makePrimaryButton(
                tr("2. የከባድ መኪና ነዳጅ ክትትል", "2. Heavy Vehicle Fuel Log", "2. Galmee Boba'aa Konkolaataa Guddaa"),
                ACCENT_GREEN
        );
        btnFuel.setOnClickListener(v -> renderScreen("fuel"));
        body.addView(btnFuel);

        Button btnDamage = makePrimaryButton(
                tr("3. የመንገድ ብልሽት ሪፖርት", "3. Road Damage Report", "3. Gabaasa Miidhama Daandii"),
                Color.parseColor("#D97706")
        );
        btnDamage.setOnClickListener(v -> renderScreen("damage"));
        body.addView(btnDamage);

        Button btnSettings = makeSecondaryButton(
                tr("ቅንብሮች (Settings & PIN)", "Settings & PIN", "Qindaa'ina & PIN")
        );
        btnSettings.setOnClickListener(v -> renderScreen("settings"));
        body.addView(btnSettings);

        Button btnLogout = makeSecondaryButton(
                tr("ውጣ (Logout)", "Logout", "Ba'i (Logout)")
        );
        btnLogout.setOnClickListener(v -> {
            prefs.edit().putBoolean(KEY_LOGGED_IN, false).apply();
            renderScreen("login");
        });
        body.addView(btnLogout);
    }

    private void buildReportForm(LinearLayout body, String reportType, String title) {
        String[] woredas = new String[15];
        for (int i = 0; i < 15; i++) {
            int wNum = i + 1;
            woredas[i] = tr("ወረዳ " + wNum, "Woreda " + wNum, "Aanaa " + wNum);
        }
        Spinner spWoreda = makeSpinner(woredas);
        body.addView(makeCard(
                tr("ወረዳ (1 - 15)", "Woreda (1 - 15)", "Aanaa (1 - 15)"),
                null,
                spWoreda
        ));

        EditText etDate = makeInput(
                tr("ቀን ይምረጡ", "Select date", "Guyyaa filadhu"),
                InputType.TYPE_CLASS_TEXT
        );
        etDate.setFocusable(false);
        String today = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        etDate.setText(today);
        etDate.setOnClickListener(v -> {
            Calendar cal = Calendar.getInstance();
            new DatePickerDialog(this, (view, year, month, dayOfMonth) -> {
                String picked = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, dayOfMonth);
                etDate.setText(picked);
            }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
        });
        body.addView(makeCard(tr("ቀን", "Date", "Guyyaa"), null, etDate));

        EditText etExtra = makeInput(
                "fuel".equals(reportType)
                        ? tr("የተሰጠ ነዳጅ (ሊትር) / የመኪና ታርጋ", "Fuel (Liters) / Plate No.", "Boba'aa (Liitira) / Lakkoofsa Gabatee")
                        : tr("የቦታ ስም ወይም የመንገድ ሁኔታ", "Location / Road condition", "Bakka ykn haala daandii"),
                InputType.TYPE_CLASS_TEXT
        );
        body.addView(makeCard(
                "fuel".equals(reportType)
                        ? tr("የነዳጅ እና የተሽከርካሪ መረጃ", "Fuel & Vehicle Details", "Odeeffannoo Boba'aa fi Konkolaataa")
                        : tr("ዝርዝር መረጃ", "Details", "Bal'ina Odeeffannoo"),
                null,
                etExtra
        ));

        EditText etNotes = makeInput(
                tr("ተጨማሪ ማስታወሻ", "Additional notes", "Yaada dabalataa"),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
        );
        body.addView(makeCard(tr("ማስታወሻ", "Notes", "Yaadannoo"), null, etNotes));
        LinearLayout mediaBox = new LinearLayout(this);
        mediaBox.setOrientation(LinearLayout.VERTICAL);

        Button btnPhoto = makeSecondaryButton(tr("ፎቶ አንሳ (Camera)", "Capture Photo", "Suuraa Kaasi"));
        btnPhoto.setOnClickListener(v -> startCameraWithPermission());
        mediaBox.addView(btnPhoto);

        tvPhotoStatus = new TextView(this);
        tvPhotoStatus.setText(tr("ምንም ፎቶ አልተነሳም", "No photo captured yet", "Suuraan hin kaafamne"));
        tvPhotoStatus.setTextColor(TEXT_MUTED);
        tvPhotoStatus.setTextSize(12.5f);
        tvPhotoStatus.setPadding(0, dp(6), 0, dp(6));
        mediaBox.addView(tvPhotoStatus);

        ivPreview = new ImageView(this);
        ivPreview.setVisibility(View.GONE);
        ivPreview.setAdjustViewBounds(true);
        ivPreview.setMaxHeight(dp(180));
        mediaBox.addView(ivPreview);

        Button btnLoc = makeSecondaryButton(tr("የGPS አድራሻ ውሰድ", "Get GPS Location Link", "Geessituu GPS Fudhadhu"));
        btnLoc.setOnClickListener(v -> fetchLocationLink());
        mediaBox.addView(btnLoc);

        tvLocationValue = new TextView(this);
        tvLocationValue.setText(tr("GPS አልተያዘም", "Location not captured", "Bakki GPS hin qabamne"));
        tvLocationValue.setTextColor(TEXT_MUTED);
        tvLocationValue.setTextSize(12.5f);
        tvLocationValue.setPadding(0, dp(6), 0, 0);
        mediaBox.addView(tvLocationValue);

        body.addView(makeCard(
                tr("ፎቶ እና የGPS መገኛ", "Photo & GPS Location", "Suuraa fi Bakka GPS"),
                null,
                mediaBox
        ));

        Button btnSubmit = makePrimaryButton(
                tr("ሪፖርት ላክ (Submit)", "Submit Report", "Gabaasa Ergi (Submit)"),
                ACCENT_GREEN
        );
        btnSubmit.setOnClickListener(v -> {
            String officer = prefs.getString(KEY_USER_NAME, "").trim();
            String woreda = spWoreda.getSelectedItem() != null ? spWoreda.getSelectedItem().toString() : "";
            String dateVal = etDate.getText().toString().trim();
            String extraVal = etExtra.getText().toString().trim();
            String notesVal = etNotes.getText().toString().trim();
            String webUrl = prefs.getString(KEY_WEB_APP_URL, DEFAULT_WEB_APP_URL).trim();

            if (extraVal.isEmpty()) {
                Toast.makeText(this, tr("እባክዎ ዋናውን መረጃ ይሙሉ", "Please fill the main field", "Maaloo odeeffannoo ijoo guuti"), Toast.LENGTH_SHORT).show();
                return;
            }
            if (webUrl.isEmpty() || webUrl.contains("REPLACE_WITH_YOUR_DEPLOYMENT_ID")) {
                Toast.makeText(this, tr("በSettings ውስጥ ትክክለኛ የWeb App URL ያስገቡ", "Set a valid Web App URL in Settings", "Settings keessatti URL Web App sirrii galchi"), Toast.LENGTH_LONG).show();
                return;
            }

            String photoBase64 = "";
            if (capturedBitmap != null) {
                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                capturedBitmap.compress(Bitmap.CompressFormat.JPEG, 70, baos);
                photoBase64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP);
            }

            String jsonPayload = buildJsonPayload(
                    reportType, officer, woreda, dateVal, extraVal, notesVal, currentLocationLink, photoBase64
            );

            btnSubmit.setEnabled(false);
            Toast.makeText(this, tr("በመላክ ላይ...", "Sending report...", "Ergaa jira..."), Toast.LENGTH_SHORT).show();

            new Thread(() -> {
                boolean ok = postJson(webUrl, jsonPayload);
                runOnUiThread(() -> {
                    btnSubmit.setEnabled(true);
                    if (ok) {
                        Toast.makeText(this, tr("ሪፖርቱ በተሳካ ሁኔታ ተልኳል", "Report submitted successfully", "Gabaasni milkaa'inaan ergameera"), Toast.LENGTH_LONG).show();
                        renderScreen("home");
                    } else {
                        Toast.makeText(this, tr("መላክ አልተቻለም፤ ኢንተርኔት ወይም URL ያረጋግጡ", "Failed to send; check internet or URL", "Erguun hin danda'amne; interneetii ykn URL mirkaneessi"), Toast.LENGTH_LONG).show();
                    }
                });
            }).start();
        });
        body.addView(btnSubmit);

        Button btnBack = makeSecondaryButton(tr("ወደ መነሻ ተመለስ", "Back to Home", "Gara Fuula Jalqabaatti Deebi'i"));
        btnBack.setOnClickListener(v -> renderScreen("home"));
        body.addView(btnBack);
    }

    private void buildSettingsScreen(LinearLayout body) {
        body.addView(makeLanguageCard());

        EditText etName = makeInput(
                tr("የባለሙያ ስም", "Officer name", "Maqaa ogeessaa"),
                InputType.TYPE_CLASS_TEXT
        );
        etName.setText(prefs.getString(KEY_USER_NAME, ""));
        body.addView(makeCard(tr("የባለሙያ ስም", "Officer Name", "Maqaa Ogeessaa"), null, etName));

        EditText etNewPin = makeInput(
                tr("አዲስ PIN (ቢያንስ 4 አሃዝ)", "New PIN (at least 4 digits)", "PIN haaraa (diijitii 4 ol)"),
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD
        );
        body.addView(makeCard(
                tr("PIN ቀይር (ባዶ ከተተወ አይቀየርም)", "Change PIN (leave blank to keep current)", "PIN Jijjiiri (duwwaa yoo ta'e hin jijjiiramu)"),
                null,
                etNewPin
        ));

        EditText etUrl = makeInput(
                "https://script.google.com/macros/s/.../exec",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI
        );
        etUrl.setText(prefs.getString(KEY_WEB_APP_URL, DEFAULT_WEB_APP_URL));
        body.addView(makeCard(
                tr("Google Apps Script Web App URL", "Google Apps Script Web App URL", "URL Web App Google Apps Script"),
                null,
                etUrl
        ));

        Button btnSave = makePrimaryButton(tr("ቅንብሮችን አስቀምጥ", "Save Settings", "Qindaa'ina Ol Kaa'i"), ACCENT_BLUE);
        btnSave.setOnClickListener(v -> {
            String newName = etName.getText().toString().trim();
            String newPin = etNewPin.getText().toString().trim();
            String newUrl = etUrl.getText().toString().trim();

            SharedPreferences.Editor editor = prefs.edit();
            if (!newName.isEmpty()) {
                editor.putString(KEY_USER_NAME, newName);
            }
            if (!newPin.isEmpty()) {
                if (newPin.length() < 4) {
                    Toast.makeText(this, tr("PIN ቢያንስ 4 አሃዝ መሆን አለበት", "PIN must be at least 4 digits", "PIN yoo xiqqaate diijitii 4 ta'uu qaba"), Toast.LENGTH_SHORT).show();
                    return;
                }
                editor.putString(KEY_USER_PIN_HASH, hashPin(newPin));
            }
            if (!newUrl.isEmpty()) {
                editor.putString(KEY_WEB_APP_URL, newUrl);
            }
            editor.apply();

            Toast.makeText(this, tr("ቅንብሮች ተቀምጠዋል", "Settings saved", "Qindaa'inni ol kaa'ameera"), Toast.LENGTH_SHORT).show();
            renderScreen("home");
        });
        body.addView(btnSave);

        Button btnBack = makeSecondaryButton(tr("ወደ መነሻ ተመለስ", "Back to Home", "Gara Fuula Jalqabaatti Deebi'i"));
        btnBack.setOnClickListener(v -> renderScreen("home"));
        body.addView(btnBack);
    }

    private void startCameraWithPermission() {
        List<String> needed = new ArrayList<>();
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            needed.add(Manifest.permission.CAMERA);
        }
        if (needed.isEmpty()) {
            takePhotoLauncher.launch(null);
        } else {
            requestPermissionsLauncher.launch(needed.toArray(new String[0]));
        }
    }
        private void fetchLocationLink() {
        boolean fineOk = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        boolean coarseOk = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;

        if (!fineOk && !coarseOk) {
            requestPermissionsLauncher.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            });
            return;
        }

        LocationManager lm = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        Location best = null;
        if (lm != null) {
            for (String provider : lm.getProviders(true)) {
                try {
                    Location loc = lm.getLastKnownLocation(provider);
                    if (loc != null && (best == null || loc.getAccuracy() < best.getAccuracy())) {
                        best = loc;
                    }
                } catch (SecurityException ignored) {
                }
            }
        }

        if (best != null) {
            currentLocationLink = String.format(
                    Locale.US,
                    "https://maps.google.com/?q=%.6f,%.6f",
                    best.getLatitude(),
                    best.getLongitude()
            );
            if (tvLocationValue != null) {
                tvLocationValue.setText(currentLocationLink);
                tvLocationValue.setTextColor(TEXT_PRIMARY);
            }
        } else {
            Toast.makeText(this, tr("የGPS ምልክት አልተገኘም፤ ከውጭ ሆነው እንደገና ይሞክሩ", "GPS signal not available; try outdoors", "Mallattoo GPS hin argamne; bakka banaatti yaali"), Toast.LENGTH_SHORT).show();
        }
    }

    private String buildJsonPayload(
            String reportType,
            String officer,
            String woreda,
            String dateVal,
            String extraVal,
            String notesVal,
            String locationLink,
            String photoBase64
    ) {
        return "{"
                + "\"type\":\"" + escapeJson(reportType) + "\","
                + "\"officer\":\"" + escapeJson(officer) + "\","
                + "\"woreda\":\"" + escapeJson(woreda) + "\","
                + "\"date\":\"" + escapeJson(dateVal) + "\","
                + "\"details\":\"" + escapeJson(extraVal) + "\","
                + "\"notes\":\"" + escapeJson(notesVal) + "\","
                + "\"location\":\"" + escapeJson(locationLink) + "\","
                + "\"photoBase64\":\"" + escapeJson(photoBase64) + "\""
                + "}";
    }

    private String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r");
    }

    private boolean postJson(String targetUrl, String jsonPayload) {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(targetUrl);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(15000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");

            byte[] out = jsonPayload.getBytes(StandardCharsets.UTF_8);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(out);
                os.flush();
            }

            int code = conn.getResponseCode();
            return code >= 200 && code < 400;
        } catch (Exception e) {
            return false;
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }
        private LinearLayout makeCard(String title, String subtitle, View content) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(BG_CARD);
        bg.setCornerRadius(dp(12));
        bg.setStroke(dp(1), BORDER_COLOR);
        card.setBackground(bg);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        lp.setMargins(0, 0, 0, dp(12));
        card.setLayoutParams(lp);

        TextView tvTitle = new TextView(this);
        tvTitle.setText(title);
        tvTitle.setTextColor(TEXT_PRIMARY);
        tvTitle.setTextSize(15f);
        tvTitle.setTypeface(null, Typeface.BOLD);
        card.addView(tvTitle);

        if (subtitle != null && !subtitle.isEmpty()) {
            TextView tvSub = new TextView(this);
            tvSub.setText(subtitle);
            tvSub.setTextColor(TEXT_MUTED);
            tvSub.setTextSize(12.5f);
            tvSub.setPadding(0, dp(3), 0, 0);
            card.addView(tvSub);
        }

        if (content != null) {
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            clp.setMargins(0, dp(8), 0, 0);
            content.setLayoutParams(clp);
            card.addView(content);
        }

        return card;
    }

    private EditText makeInput(String hint, int inputType) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setHintTextColor(TEXT_MUTED);
        et.setTextColor(TEXT_PRIMARY);
        et.setTextSize(14f);
        et.setInputType(inputType);
        et.setPadding(dp(12), dp(10), dp(12), dp(10));

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(BG_INPUT);
        bg.setCornerRadius(dp(8));
        bg.setStroke(dp(1), BORDER_COLOR);
        et.setBackground(bg);
        return et;
    }

    private Spinner makeSpinner(String[] items) {
        Spinner sp = new Spinner(this);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, items);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        sp.setAdapter(adapter);
        sp.setPadding(dp(8), dp(8), dp(8), dp(8));

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(BG_INPUT);
        bg.setCornerRadius(dp(8));
        bg.setStroke(dp(1), BORDER_COLOR);
        sp.setBackground(bg);
        return sp;
    }

    private Button makePrimaryButton(String text, int color) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setTextColor(Color.WHITE);
        btn.setTextSize(14f);
        btn.setTypeface(null, Typeface.BOLD);
        btn.setAllCaps(false);
        btn.setPadding(dp(14), dp(12), dp(14), dp(12));

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(dp(10));
        btn.setBackground(bg);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        lp.setMargins(0, dp(4), 0, dp(10));
        btn.setLayoutParams(lp);
        return btn;
    }

    private Button makeSecondaryButton(String text) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setTextColor(TEXT_PRIMARY);
        btn.setTextSize(13.5f);
        btn.setAllCaps(false);
        btn.setPadding(dp(14), dp(11), dp(14), dp(11));

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(BG_CARD);
        bg.setCornerRadius(dp(10));
        bg.setStroke(dp(1), BORDER_COLOR);
        btn.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        lp.setMargins(0, dp(2), 0, dp(10));
        btn.setLayoutParams(lp);
        return btn;
    }
}
