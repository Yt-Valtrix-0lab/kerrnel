package app.opatch.manager;

import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.materialswitch.MaterialSwitch;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

public class MainActivity extends AppCompatActivity {

    // Header
    private View headerBar;
    private TextView statusPill;

    // Screens
    private View screenHome, screenSuperuser, screenModules, screenSettings;

    // Home cards (animations)
    private View cardStatus, cardLog;

    // Status card
    private View statusDot;
    private TextView statusHeadline, statusView, statSu, statMod, statKernel;

    // Requirements card (real checks)
    private View cardPatch;
    private MaterialButton btnPatch;
    private TextView patchStage, patchResult;
    private ProgressBar patchProgress;

    // Device card
    private TextView devDevice, devAndroid, devSecurity, devKernel;

    // Log
    private TextView outputView;
    private View outputScroll;

    // Superuser
    private TextView chipGranted, suNote;
    private ListView listApps;
    private MaterialButton btnTestRoot;

    // Modules
    private LinearLayout moduleContainer;
    private MaterialButton btnInstallModule, btnRepo, btnTemplates, btnWebUI;

    // Settings
    private MaterialSwitch switchSulog;
    private MaterialButton btnResetDemo, btnAbout, btnGithub, btnUpdates;

    // State
    private SharedPreferences prefs;
    private boolean verbose = true;
    private boolean detectionDone = false;
    private boolean realRoot = false;
    private String rootOutput = "not tested yet";
    private String ksuListing = "";
    private String shortKernel = "—";
    private boolean checksRunning = false;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<AppEntry> apps = new ArrayList<>();
    private final List<ModuleEntry> modules = new ArrayList<>();
    private AppAdapter appAdapter;

    static class AppEntry {
        String label;
        String pkg;
        Drawable icon;
        AppEntry(String label, String pkg, Drawable icon) {
            this.label = label;
            this.pkg = pkg;
            this.icon = icon;
        }
    }

    static class ModuleEntry {
        String id, name, version, desc;
        boolean enabled;
        ModuleEntry(String id, String name, String version, String desc, boolean enabled) {
            this.id = id;
            this.name = name;
            this.version = version;
            this.desc = desc;
            this.enabled = enabled;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        prefs = getSharedPreferences("ksunext_prefs", MODE_PRIVATE);
        verbose = prefs.getBoolean("verbose", true);

        setContentView(R.layout.activity_main);
        bindViews();
        setupNav();
        setupButtons();

        loadDevice();
        renderStatus();
        loadApps();

        log("KernelSU-Next manager ready");
        log("running root test: su -c id …");
        detectRoot(true);

        playEntranceAnimations();
    }

    private void bindViews() {
        headerBar = findViewById(R.id.headerBar);
        statusPill = findViewById(R.id.demoPill);
        cardStatus = findViewById(R.id.cardStatus);
        cardLog = findViewById(R.id.cardLog);
        screenHome = findViewById(R.id.screenHome);
        screenSuperuser = findViewById(R.id.screenSuperuser);
        screenModules = findViewById(R.id.screenModules);
        screenSettings = findViewById(R.id.screenSettings);
        statusDot = findViewById(R.id.statusDot);
        statusHeadline = findViewById(R.id.statusHeadline);
        statusView = findViewById(R.id.statusView);
        statSu = findViewById(R.id.statSu);
        statMod = findViewById(R.id.statMod);
        statKernel = findViewById(R.id.statKernel);
        cardPatch = findViewById(R.id.cardPatch);
        btnPatch = findViewById(R.id.btnPatch);
        patchStage = findViewById(R.id.patchStage);
        patchResult = findViewById(R.id.patchResult);
        patchProgress = findViewById(R.id.patchProgress);
        devDevice = findViewById(R.id.devDevice);
        devAndroid = findViewById(R.id.devAndroid);
        devSecurity = findViewById(R.id.devSecurity);
        devKernel = findViewById(R.id.devKernel);
        outputView = findViewById(R.id.outputView);
        outputScroll = findViewById(R.id.outputScroll);
        chipGranted = findViewById(R.id.chipGranted);
        suNote = findViewById(R.id.suNote);
        listApps = findViewById(R.id.listApps);
        btnTestRoot = findViewById(R.id.btnTestRoot);
        moduleContainer = findViewById(R.id.moduleContainer);
        btnInstallModule = findViewById(R.id.btnInstallModule);
        btnRepo = findViewById(R.id.btnRepo);
        btnTemplates = findViewById(R.id.btnTemplates);
        btnWebUI = findViewById(R.id.btnWebUI);
        switchSulog = findViewById(R.id.switchSulog);
        btnResetDemo = findViewById(R.id.btnResetDemo);
        btnAbout = findViewById(R.id.btnAbout);
        btnGithub = findViewById(R.id.btnGithub);
        btnUpdates = findViewById(R.id.btnUpdates);
    }

    private void setupNav() {
        BottomNavigationView bottomNav = findViewById(R.id.bottomNav);
        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            screenHome.setVisibility(id == R.id.nav_home ? View.VISIBLE : View.GONE);
            screenSuperuser.setVisibility(id == R.id.nav_superuser ? View.VISIBLE : View.GONE);
            screenModules.setVisibility(id == R.id.nav_modules ? View.VISIBLE : View.GONE);
            screenSettings.setVisibility(id == R.id.nav_settings ? View.VISIBLE : View.GONE);
            if (id == R.id.nav_superuser) renderStatus();
            return true;
        });
    }

    private void setupButtons() {
        btnPatch.setOnClickListener(v -> runChecks());
        btnTestRoot.setOnClickListener(v -> {
            log("root test: running su -c id …");
            detectRoot(true);
        });

        TextView btnClearLog = findViewById(R.id.btnClearLog);
        btnClearLog.setOnClickListener(v -> outputView.setText(""));

        switchSulog.setChecked(verbose);
        switchSulog.setOnCheckedChangeListener((btn, isChecked) -> {
            verbose = isChecked;
            prefs.edit().putBoolean("verbose", isChecked).apply();
            log(isChecked ? "verbose logging: ON" : "verbose logging: OFF");
        });

        btnInstallModule.setOnClickListener(v -> pickModule());
        btnRepo.setOnClickListener(v -> fetchRepo());
        btnTemplates.setOnClickListener(v -> fetchTemplates());
        btnWebUI.setOnClickListener(v -> checkWebUI());
        btnResetDemo.setOnClickListener(v -> confirmClear());
        btnAbout.setOnClickListener(v -> showAboutDialog());
        btnGithub.setOnClickListener(v -> openUrl("https://github.com/KernelSU-Next/KernelSU-Next"));
        btnUpdates.setOnClickListener(v -> openUrl("https://github.com/KernelSU-Next/KernelSU-Next/releases/latest"));
    }

    private void loadDevice() {
        String model = (Build.MANUFACTURER + " " + Build.MODEL).trim();
        devDevice.setText(model);
        devAndroid.setText(Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")");
        String patch = Build.VERSION.SECURITY_PATCH;
        devSecurity.setText(patch != null ? patch : "unknown");

        String kernelLine = "";
        try {
            BufferedReader br = new BufferedReader(new FileReader("/proc/version"));
            kernelLine = br.readLine();
            br.close();
        } catch (Exception ignored) { }
        String full = kernelLine;
        if (full == null || full.isEmpty()) full = System.getProperty("os.version", "unknown");
        String[] tokens = full.split("\\s+");
        String buildId = tokens.length > 2 ? tokens[2] : full;
        devKernel.setText(buildId);
        shortKernel = buildId.split("-")[0];
        statKernel.setText(shortKernel);
    }

    // ---------- Real root detection ----------

    private void detectRoot(final boolean announce) {
        new Thread(() -> {
            StringBuilder suHit = new StringBuilder();
            String[] suPaths = {"/system/bin/su", "/system/xbin/su", "/sbin/su", "/system/sbin/su"};
            for (String p : suPaths) {
                if (new File(p).exists()) suHit.append(p).append(" ");
            }

            String id = exec(new String[]{"su", "-c", "id"});
            boolean ok = id.contains("uid=0");
            String out;
            if (ok) {
                out = id.trim();
            } else if (id.startsWith("ERROR")) {
                out = "su binary not available on this device";
            } else {
                out = id.trim().isEmpty() ? "su returned no output" : id.trim();
            }

            String listing = "";
            if (ok) {
                String ls = exec(new String[]{"su", "-c", "ls /data/adb/ksu"});
                if (!ls.startsWith("ERROR")) listing = ls;
            }

            final boolean root = ok;
            final String output = out;
            final String list = listing;
            final String hits = suHit.toString();
            runOnUiThread(() -> {
                realRoot = root;
                detectionDone = true;
                rootOutput = output;
                ksuListing = list;
                renderStatus();
                if (announce) {
                    log(root ? "root test: PASS — " + output : "root test: FAIL — " + output);
                    if (verbose && !hits.isEmpty()) log("su paths: " + hits);
                    if (root && verbose) log("/data/adb/ksu: " + list.replace("\n", " "));
                    Toast.makeText(MainActivity.this,
                            root ? "Root is active" : "Root not active",
                            Toast.LENGTH_SHORT).show();
                }
                if (root) loadModules();
                else buildModuleRows();
            });
        }).start();
    }

    private String exec(String[] cmd) {
        try {
            Process p = Runtime.getRuntime().exec(cmd);
            if (!p.waitFor(6, TimeUnit.SECONDS)) {
                p.destroy();
                return "ERROR: timeout";
            }
            String out = readStream(p.getInputStream());
            String err = readStream(p.getErrorStream());
            if (p.exitValue() != 0 && out.trim().isEmpty()) {
                return "ERROR: exit " + p.exitValue()
                        + (err.trim().isEmpty() ? "" : " " + err.trim());
            }
            return (out + err).trim();
        } catch (Exception e) {
            return "ERROR: " + e.getMessage();
        }
    }

    private String readStream(InputStream in) {
        try {
            BufferedReader br = new BufferedReader(new InputStreamReader(in));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) {
                if (sb.length() > 0) sb.append("\n");
                sb.append(line);
            }
            br.close();
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }

    private String getprop(String key) {
        String v = exec(new String[]{"getprop", key});
        if (v.startsWith("ERROR")) return "";
        return v.trim();
    }

    private void renderStatus() {
        int dot;
        String head, sub;
        if (!detectionDone) {
            dot = 0xFFF59E0B;
            head = "Testing root…";
            sub = "Running a real root test on this device (su -c id)…";
        } else if (realRoot) {
            dot = 0xFF34D399;
            head = "KernelSU active";
            sub = rootOutput;
        } else {
            dot = 0xFF5B6068;
            head = "Not installed";
            sub = "KernelSU is not active — " + rootOutput;
        }
        statusDot.setBackgroundTintList(ColorStateList.valueOf(dot));
        statusHeadline.setText(head);
        statusView.setText(sub);

        statusPill.setVisibility(detectionDone && realRoot ? View.VISIBLE : View.GONE);

        statSu.setText("—");
        statMod.setText(realRoot && !modules.isEmpty() ? String.valueOf(modules.size()) : "—");
        statKernel.setText(shortKernel);

        if (!detectionDone) {
            chipGranted.setText("TESTING…");
            suNote.setText("Root test is running in the background.");
        } else if (realRoot) {
            chipGranted.setText("ROOT ACTIVE");
            suNote.setText("Root is active — modules are read live from /data/adb/ksu/modules.");
        } else {
            chipGranted.setText("NO ROOT");
            suNote.setText("Installed apps below — tap to open. Root grants require an active KernelSU.");
        }
    }

    // ---------- Real requirement checks ----------

    private void runChecks() {
        if (checksRunning) return;
        checksRunning = true;
        btnPatch.setEnabled(false);
        btnPatch.setAlpha(0.5f);
        patchResult.setVisibility(View.GONE);
        patchProgress.setVisibility(View.VISIBLE);
        patchStage.setVisibility(View.VISIBLE);
        patchProgress.setProgress(0);
        patchStage.setText("Collecting device state…");
        log("checks: reading device properties …");

        new Thread(() -> {
            final String boot = emptyTo(getprop("ro.boot.verifiedbootstate"), "unknown");
            final String dev = emptyTo(getprop("ro.boot.vbmeta.device_state"), "unknown");
            final String dbg = emptyTo(getprop("ro.debuggable"), "unknown");
            boolean suFound = false;
            String[] suPaths = {"/system/bin/su", "/system/xbin/su", "/sbin/su"};
            for (String p : suPaths) {
                if (new File(p).exists()) suFound = true;
            }
            final String su = suFound ? "present" : "missing";
            String ks;
            if (realRoot) ks = ksuListing.contains("ksud") ? "present" : "not found";
            else ks = "requires root";
            final String ksud = ks;
            runOnUiThread(() -> stageChecks(boot, dev, dbg, su, ksud));
        }).start();
    }

    private String emptyTo(String v, String d) {
        return v == null || v.isEmpty() ? d : v;
    }

    private void stageChecks(String boot, String dev, String dbg, String su, String ksud) {
        int passes = 0;
        if (boot.equals("orange") || boot.equals("yellow")) passes++;
        if (dev.equals("unlocked")) passes++;
        if (dbg.equals("1")) passes++;
        if (su.equals("present")) passes++;
        if (ksud.equals("present")) passes++;
        final int passCount = passes;

        final String[][] steps = {
                {"Boot state: " + boot, "20"},
                {"Bootloader: " + dev, "40"},
                {"Debuggable build: " + dbg, "60"},
                {"su binary: " + su, "80"},
                {"ksud: " + ksud, "100"}
        };
        advanceChecks(steps, 0, passCount);
    }

    private void advanceChecks(final String[][] steps, final int i, final int passes) {
        if (i >= steps.length) {
            patchStage.setText("Done");
            patchResult.setText("Root readiness: " + passes + "/" + steps.length + " checks passed");
            patchResult.setVisibility(View.VISIBLE);
            log("checks: result " + passes + "/" + steps.length);
            checksRunning = false;
            btnPatch.setEnabled(true);
            btnPatch.setAlpha(1f);
            return;
        }
        handler.postDelayed(() -> {
            patchStage.setText(steps[i][0]);
            patchProgress.setProgress(Integer.parseInt(steps[i][1]));
            log("check: " + steps[i][0]);
            advanceChecks(steps, i + 1, passes);
        }, 700);
    }

    // ---------- Superuser: real installed apps ----------

    private void loadApps() {
        final PackageManager pm = getPackageManager();
        new Thread(() -> {
            List<ApplicationInfo> infos = pm.getInstalledApplications(0);
            List<AppEntry> result = new ArrayList<>();
            for (ApplicationInfo info : infos) {
                if (info.packageName.equals(getPackageName())) continue;
                CharSequence label = pm.getApplicationLabel(info);
                Drawable icon;
                try { icon = pm.getApplicationIcon(info); } catch (Exception e) { icon = null; }
                String text = label == null ? info.packageName : label.toString();
                result.add(new AppEntry(text, info.packageName, icon));
            }
            result.sort((a, b) -> a.label.compareToIgnoreCase(b.label));
            List<AppEntry> capped = new ArrayList<>(
                    result.size() > 80 ? result.subList(0, 80) : result);
            runOnUiThread(() -> {
                apps.clear();
                apps.addAll(capped);
                appAdapter = new AppAdapter();
                listApps.setAdapter(appAdapter);
            });
        }).start();
    }

    private class AppAdapter extends BaseAdapter {
        @Override public int getCount() { return apps.size(); }
        @Override public Object getItem(int position) { return apps.get(position); }
        @Override public long getItemId(int position) { return position; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View view = convertView;
            if (view == null) {
                view = LayoutInflater.from(MainActivity.this).inflate(R.layout.item_app, parent, false);
            }
            final AppEntry entry = apps.get(position);
            ImageView icon = view.findViewById(R.id.appIcon);
            TextView name = view.findViewById(R.id.appName);
            TextView pkg = view.findViewById(R.id.appPackage);

            icon.setImageDrawable(entry.icon);
            name.setText(entry.label);
            pkg.setText(entry.pkg);
            view.setOnClickListener(v -> openApp(entry.pkg));
            return view;
        }
    }

    private void openApp(String pkg) {
        try {
            Intent launch = getPackageManager().getLaunchIntentForPackage(pkg);
            if (launch != null) {
                startActivity(launch);
            } else {
                Toast.makeText(this, "Cannot open " + pkg, Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            Toast.makeText(this, "Cannot open " + pkg, Toast.LENGTH_SHORT).show();
        }
    }

    // ---------- Real modules (read live when root is active) ----------

    private void loadModules() {
        new Thread(() -> {
            if (!realRoot) {
                runOnUiThread(this::buildModuleRows);
                return;
            }
            String ls = exec(new String[]{"su", "-c", "ls /data/adb/ksu/modules"});
            List<ModuleEntry> found = new ArrayList<>();
            if (!ls.startsWith("ERROR")) {
                for (String rawId : ls.split("\n")) {
                    String id = rawId.trim();
                    if (id.isEmpty() || id.equals("lost+found")) continue;
                    String prop = exec(new String[]{"su", "-c",
                            "cat /data/adb/ksu/modules/" + id + "/module.prop"});
                    String name = id, version = "", desc = "";
                    if (!prop.startsWith("ERROR")) {
                        for (String line : prop.split("\n")) {
                            int eq = line.indexOf('=');
                            if (eq < 0) continue;
                            String key = line.substring(0, eq).trim();
                            String val = line.substring(eq + 1).trim();
                            if (key.equals("name")) name = val;
                            else if (key.equals("version")) version = val;
                            else if (key.equals("description")) desc = val;
                        }
                    }
                    String dis = exec(new String[]{"su", "-c",
                            "test -f /data/adb/ksu/modules/" + id + "/disable && echo yes"});
                    boolean enabled = !dis.contains("yes");
                    found.add(new ModuleEntry(id, name, version, desc, enabled));
                }
            }
            final List<ModuleEntry> list = found;
            runOnUiThread(() -> {
                modules.clear();
                modules.addAll(list);
                buildModuleRows();
                renderStatus();
                log("modules: found " + list.size() + " in /data/adb/ksu/modules");
            });
        }).start();
    }

    private void buildModuleRows() {
        moduleContainer.removeAllViews();
        if (modules.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(realRoot
                    ? "No KernelSU modules installed."
                    : "No modules — root is not active on this device.");
            empty.setTextColor(getResources().getColor(R.color.op_text2, getTheme()));
            empty.setTextSize(13);
            empty.setPadding(0, dp(10), 0, dp(10));
            moduleContainer.addView(empty);
            statMod.setText("—");
            return;
        }
        for (ModuleEntry m : modules) addModuleRow(m);
        statMod.setText(String.valueOf(modules.size()));
    }

    private void addModuleRow(final ModuleEntry m) {
        View row = LayoutInflater.from(this).inflate(R.layout.item_module, moduleContainer, false);
        TextView letter = row.findViewById(R.id.moduleLetter);
        TextView name = row.findViewById(R.id.moduleName);
        TextView desc = row.findViewById(R.id.moduleDesc);
        MaterialSwitch sw = row.findViewById(R.id.switchModule);

        letter.setText(m.name.isEmpty() ? "?" : m.name.substring(0, 1).toUpperCase());
        name.setText(m.name + (m.version.isEmpty() ? "" : "  " + m.version));
        desc.setText(m.desc.isEmpty() ? m.id : m.desc);
        sw.setChecked(m.enabled);
        sw.setOnCheckedChangeListener((btn, isChecked) -> {
            if (!realRoot) {
                sw.setChecked(!isChecked);
                Toast.makeText(this, "Root is not active", Toast.LENGTH_SHORT).show();
                return;
            }
            final String cmd = isChecked
                    ? "rm -f /data/adb/ksu/modules/" + m.id + "/disable"
                    : "touch /data/adb/ksu/modules/" + m.id + "/disable";
            new Thread(() -> {
                String res = exec(new String[]{"su", "-c", cmd});
                final boolean ok = !res.startsWith("ERROR");
                runOnUiThread(() -> {
                    if (ok) {
                        m.enabled = isChecked;
                        log("module " + m.id + ": " + (isChecked ? "enabled" : "disabled"));
                    } else {
                        sw.setChecked(!isChecked);
                        log("module toggle failed: " + res);
                    }
                });
            }).start();
        });
        moduleContainer.addView(row);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    // ---------- Real module install (file picker + ksud) ----------

    private void pickModule() {
        if (!realRoot) {
            Toast.makeText(this, "Root is not active — module install needs KernelSU",
                    Toast.LENGTH_LONG).show();
            log("module install: skipped (root not active)");
            return;
        }
        try {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*");
            startActivityForResult(i, 1001);
        } catch (Exception e) {
            Toast.makeText(this, "No file picker available", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == 1001 && resultCode == RESULT_OK
                && data != null && data.getData() != null) {
            final Uri uri = data.getData();
            log("module install: selected " + uri.getLastPathSegment());
            new Thread(() -> {
                File out = new File(getCacheDir(), "module_install.zip");
                try {
                    InputStream in = getContentResolver().openInputStream(uri);
                    FileOutputStream fos = new FileOutputStream(out);
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = in.read(buf)) > 0) fos.write(buf, 0, n);
                    fos.close();
                    in.close();
                } catch (Exception e) {
                    final String ce = e.getMessage();
                    runOnUiThread(() -> log("module install: copy failed — " + ce));
                    return;
                }
                String ksudPath = ksuListing.contains("ksud") ? "/data/adb/ksu/ksud" : "ksud";
                String res = exec(new String[]{"su", "-c",
                        ksudPath + " module install '" + out.getAbsolutePath() + "'"});
                final String result = res;
                final boolean ok = !result.startsWith("ERROR");
                runOnUiThread(() -> {
                    log(ok ? "module install: OK — " + result
                            : "module install: failed — " + result);
                    Toast.makeText(MainActivity.this,
                            ok ? "Module install: success" : "Module install failed (see log)",
                            Toast.LENGTH_LONG).show();
                    if (ok) loadModules();
                });
            }).start();
        }
    }

    // ---------- Real network: module repo + templates ----------

    private String httpGet(String urlStr) {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(urlStr);
            conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(8000);
            conn.setRequestMethod("GET");
            conn.setRequestProperty("User-Agent", "KernelSU-Next-Manager");
            int code = conn.getResponseCode();
            if (code != 200) return "ERROR: HTTP " + code;
            BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream()));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
            br.close();
            return sb.toString();
        } catch (Exception e) {
            return "ERROR: " + e.getMessage();
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private void fetchRepo() {
        log("repo: fetching topic:kernelsu-module from GitHub …");
        new Thread(() -> {
            String res = httpGet("https://api.github.com/search/repositories"
                    + "?q=topic:kernelsu-module&sort=stars&order=desc&per_page=15");
            if (res.startsWith("ERROR")) {
                final String err = res;
                runOnUiThread(() -> {
                    log("repo: " + err);
                    new AlertDialog.Builder(MainActivity.this)
                            .setTitle("Module repo")
                            .setMessage("Could not reach GitHub.\n" + err)
                            .setPositiveButton("OK", null)
                            .show();
                });
                return;
            }
            try {
                JSONObject obj = new JSONObject(res);
                JSONArray items = obj.optJSONArray("items");
                final List<String> labels = new ArrayList<>();
                final List<String> urls = new ArrayList<>();
                if (items != null) {
                    for (int i = 0; i < items.length(); i++) {
                        JSONObject it = items.getJSONObject(i);
                        labels.add(it.optString("name") + "  ★ " + it.optLong("stargazers_count"));
                        urls.add("https://github.com/" + it.optString("full_name"));
                    }
                }
                runOnUiThread(() -> {
                    log("repo: " + labels.size() + " modules fetched");
                    if (labels.isEmpty()) {
                        Toast.makeText(MainActivity.this, "No results",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }
                    new AlertDialog.Builder(MainActivity.this)
                            .setTitle("Module repo (GitHub)")
                            .setItems(labels.toArray(new String[0]),
                                    (d, which) -> openUrl(urls.get(which)))
                            .setNegativeButton("Close", null)
                            .show();
                });
            } catch (Exception e) {
                final String m = e.getMessage();
                runOnUiThread(() -> log("repo: parse error — " + m));
            }
        }).start();
    }

    private void fetchTemplates() {
        log("templates: fetching kernelsu.org …");
        new Thread(() -> {
            String res = httpGet("https://kernelsu.org/templates/index.json");
            if (res.startsWith("ERROR")) {
                final String err = res;
                runOnUiThread(() -> {
                    log("templates: " + err);
                    new AlertDialog.Builder(MainActivity.this)
                            .setTitle("Root templates")
                            .setMessage("Could not reach kernelsu.org.\n" + err)
                            .setPositiveButton("OK", null)
                            .show();
                });
                return;
            }
            try {
                JSONArray arr = new JSONArray(res);
                final List<String> ids = new ArrayList<>();
                for (int i = 0; i < arr.length(); i++) ids.add(arr.getString(i));
                runOnUiThread(() -> {
                    log("templates: " + ids.size() + " fetched");
                    new AlertDialog.Builder(MainActivity.this)
                            .setTitle("Root templates")
                            .setItems(ids.toArray(new String[0]), (d, which) -> {
                                log("template selected: " + ids.get(which));
                                openUrl("https://kernelsu.org/templates/");
                            })
                            .setNegativeButton("Close", null)
                            .show();
                });
            } catch (Exception e) {
                final String m = e.getMessage();
                runOnUiThread(() -> log("templates: parse error — " + m));
            }
        }).start();
    }

    private void checkWebUI() {
        if (!realRoot) {
            Toast.makeText(this, "Root is not active — WebUI needs installed modules",
                    Toast.LENGTH_LONG).show();
            log("webui: skipped (root not active)");
            return;
        }
        log("webui: scanning modules for webroot …");
        new Thread(() -> {
            String res = exec(new String[]{"su", "-c",
                    "ls -d /data/adb/ksu/modules/*/webroot"});
            final List<String> hits = new ArrayList<>();
            if (!res.startsWith("ERROR")) {
                for (String line : res.split("\n")) {
                    line = line.trim();
                    if (line.isEmpty()) continue;
                    String[] parts = line.split("/");
                    hits.add(parts.length > 2 ? parts[parts.length - 2] : line);
                }
            }
            runOnUiThread(() -> {
                if (hits.isEmpty()) {
                    log("webui: no modules with webroot found");
                    Toast.makeText(MainActivity.this, "No WebUI modules found",
                            Toast.LENGTH_SHORT).show();
                } else {
                    log("webui: " + hits.size() + " module(s) with WebUI");
                    new AlertDialog.Builder(MainActivity.this)
                            .setTitle("WebUI modules")
                            .setItems(hits.toArray(new String[0]), null)
                            .setNegativeButton("Close", null)
                            .show();
                }
            });
        }).start();
    }

    // ---------- Settings ----------

    private void confirmClear() {
        new AlertDialog.Builder(this)
                .setTitle("Clear saved data")
                .setMessage("Reset verbose logging and stored preferences?")
                .setPositiveButton("Clear", (d, w) -> {
                    prefs.edit().clear().apply();
                    verbose = true;
                    switchSulog.setChecked(true);
                    outputView.setText("");
                    log("preferences cleared");
                    Toast.makeText(this, "Saved data cleared", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showAboutDialog() {
        new AlertDialog.Builder(this)
                .setTitle("About")
                .setMessage("KernelSU-Next manager (rebuild)\n\n"
                        + "Package: com.rifsxd.ksunext\n"
                        + "Bundles the real ksud from KernelSU-Next (GPL-2.0).\n\n"
                        + "Detection, checks, module reads and network features run for real "
                        + "on this device. Root-dependent features stay disabled until "
                        + "KernelSU is actually active.\n\n"
                        + "Credits: KernelSU-Next by rifsxd and contributors (GPL-2.0).")
                .setPositiveButton("OK", null)
                .show();
    }

    private void openUrl(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            Toast.makeText(this, "Cannot open link", Toast.LENGTH_SHORT).show();
        }
    }

    // ---------- Log + animations ----------

    private void log(String msg) {
        String time = new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date());
        outputView.append("[" + time + "] " + msg + "\n");
        outputScroll.post(() -> outputScroll.fullScroll(View.FOCUS_DOWN));
    }

    private void playEntranceAnimations() {
        headerBar.setAlpha(0f);
        headerBar.setTranslationY(-14f);
        headerBar.animate().alpha(1f).translationY(0f).setDuration(280).start();

        View[] cards = {cardStatus, cardPatch, cardDevice, cardLog};
        long delay = 120;
        for (View card : cards) {
            card.setAlpha(0f);
            card.setTranslationY(24f);
            card.animate().alpha(1f).translationY(0f)
                    .setStartDelay(delay).setDuration(320).start();
            delay += 90;
        }
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
