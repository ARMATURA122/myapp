package com.armatura.gitbuild;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentValues;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import android.provider.Settings;
import android.text.InputType;
import android.util.Base64;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import org.json.JSONArray;
import org.json.JSONObject;

public class MainActivity extends Activity {
    static final MediaType JSON = MediaType.get("application/json; charset=utf-8");
    final OkHttpClient http = new OkHttpClient.Builder()
            .followRedirects(false).followSslRedirects(false)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .writeTimeout(120, TimeUnit.SECONDS).build();

    EditText fToken, fOwner, fRepo, fBranch;
    TextView logv; ScrollView sv; Button bInstall;
    SharedPreferences sp;
    Uri apkUri;
    String lastLog = "";
    volatile boolean busy = false;
    String token, owner, repo, branch;

    int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    EditText field(String hint, String key, String def) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setSingleLine(true);
        e.setText(sp.getString(key, def));
        return e;
    }

    Button btn(String t, View.OnClickListener c) {
        Button b = new Button(this);
        b.setText(t); b.setAllCaps(false); b.setOnClickListener(c);
        b.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        return b;
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        sp = getSharedPreferences("gb", MODE_PRIVATE);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setFitsSystemWindows(true);
        root.setPadding(dp(12), dp(8), dp(12), dp(8));

        fToken = field("GitHub токен (repo + workflow)", "token", "");
        fToken.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        fOwner = field("Аккаунт GitHub", "owner", "ARMATURA122");
        fRepo = field("Репозиторий", "repo", "myapp");
        fBranch = field("Ветка", "branch", "main");
        root.addView(fToken); root.addView(fOwner); root.addView(fRepo); root.addView(fBranch);

        Button go = btn("📦 Выбрать ZIP и собрать", v -> pick());
        root.addView(go, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout r = new LinearLayout(this);
        r.addView(btn("Копировать лог", v -> copyLog()));
        bInstall = btn("Установить APK", v -> install());
        bInstall.setEnabled(false);
        r.addView(bInstall);
        root.addView(r);

        logv = new TextView(this);
        logv.setTextSize(12);
        logv.setTypeface(android.graphics.Typeface.MONOSPACE);
        logv.setTextIsSelectable(true);
        sv = new ScrollView(this);
        sv.addView(logv);
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        say("Вставь токен один раз, он сохранится. Потом просто выбирай ZIP.");
    }

    void say(String s) {
        runOnUiThread(() -> {
            logv.append(s + "\n");
            sv.post(() -> sv.fullScroll(View.FOCUS_DOWN));
        });
    }

    void pick() {
        if (busy) { say("Сборка уже идёт."); return; }
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/zip", "application/x-zip-compressed", "application/octet-stream"});
        startActivityForResult(i, 1);
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != 1 || res != RESULT_OK || data == null || data.getData() == null) return;
        final Uri u = data.getData();
        token = fToken.getText().toString().trim();
        owner = fOwner.getText().toString().trim();
        repo = fRepo.getText().toString().trim();
        branch = fBranch.getText().toString().trim();
        if (branch.isEmpty()) branch = "main";
        if (token.isEmpty() || owner.isEmpty() || repo.isEmpty()) { say("Заполни токен, аккаунт и репозиторий."); return; }
        sp.edit().putString("token", token).putString("owner", owner).putString("repo", repo).putString("branch", branch).apply();
        busy = true;
        lastLog = "";
        bInstall.setEnabled(false);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        new Thread(() -> {
            try { build(u); }
            catch (Exception e) { say("ОШИБКА: " + e.getMessage()); }
            finally {
                busy = false;
                runOnUiThread(() -> getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON));
            }
        }).start();
    }

    // ---------- GitHub API ----------
    Request.Builder req(String path) {
        return new Request.Builder().url("https://api.github.com" + path)
                .header("Authorization", "Bearer " + token)
                .header("Accept", "application/vnd.github+json")
                .header("X-GitHub-Api-Version", "2022-11-28");
    }

    String api(String method, String path, JSONObject body) throws Exception {
        Request.Builder rb = req(path);
        if (body != null) rb.method(method, RequestBody.create(body.toString(), JSON));
        else if (method.equals("GET")) rb.get();
        else rb.method(method, RequestBody.create("", JSON));
        try (Response r = http.newCall(rb.build()).execute()) {
            String s = r.body() != null ? r.body().string() : "";
            if (r.code() >= 300) throw new Exception(r.code() + " " + path + "\n" + s);
            return s;
        }
    }

    byte[] download(String path) throws Exception {
        try (Response r = http.newCall(req(path).get().build()).execute()) {
            if (r.code() == 301 || r.code() == 302 || r.code() == 307) {
                String loc = r.header("Location");
                try (Response r2 = http.newCall(new Request.Builder().url(loc).build()).execute()) {
                    if (!r2.isSuccessful()) throw new Exception("Скачивание: " + r2.code());
                    return r2.body().bytes();
                }
            }
            if (!r.isSuccessful()) throw new Exception("Скачивание: " + r.code());
            return r.body().bytes();
        }
    }

    // ---------- основной процесс ----------
    void build(Uri u) throws Exception {
        String name = displayName(u);
        String base = name.replaceAll("(?i)\\.zip$", "");
        say("Читаю " + name + "…");
        Map<String, byte[]> files = readZip(u);
        if (files.isEmpty()) throw new Exception("В zip нет файлов");
        say("Файлов: " + files.size());

        String rp = "/repos/" + owner + "/" + repo;
        String head = new JSONObject(api("GET", rp + "/git/ref/heads/" + branch, null))
                .getJSONObject("object").getString("sha");
        String baseTree = new JSONObject(api("GET", rp + "/git/commits/" + head, null))
                .getJSONObject("tree").getString("sha");

        JSONArray tree = new JSONArray();
        int i = 0;
        for (Map.Entry<String, byte[]> e : files.entrySet()) {
            JSONObject blob = new JSONObject()
                    .put("content", Base64.encodeToString(e.getValue(), Base64.NO_WRAP))
                    .put("encoding", "base64");
            String sha = new JSONObject(api("POST", rp + "/git/blobs", blob)).getString("sha");
            tree.put(new JSONObject().put("path", e.getKey())
                    .put("mode", e.getKey().endsWith("gradlew") ? "100755" : "100644")
                    .put("type", "blob").put("sha", sha));
            i++;
            if (i % 10 == 0 || i == files.size()) say("Загружено " + i + "/" + files.size());
        }
        String newTree = new JSONObject(api("POST", rp + "/git/trees",
                new JSONObject().put("base_tree", baseTree).put("tree", tree))).getString("sha");
        String commit = new JSONObject(api("POST", rp + "/git/commits",
                new JSONObject().put("message", "Upload " + name).put("tree", newTree)
                        .put("parents", new JSONArray().put(head)))).getString("sha");
        api("PATCH", rp + "/git/refs/heads/" + branch, new JSONObject().put("sha", commit));
        say("Отправлено в GitHub. Жду сборку (обычно 3–8 минут)…");

        long t0 = System.currentTimeMillis();
        String last = "";
        JSONArray runs;
        while (true) {
            Thread.sleep(8000);
            JSONArray arr = new JSONObject(api("GET", rp + "/actions/runs?head_sha=" + commit, null))
                    .getJSONArray("workflow_runs");
            long el = (System.currentTimeMillis() - t0) / 1000;
            if (arr.length() == 0) {
                if (el > 90) { say("Сборка не запустилась: ни один workflow не сработал на эти файлы."); return; }
                continue;
            }
            boolean all = true;
            StringBuilder st = new StringBuilder();
            for (int j = 0; j < arr.length(); j++) {
                JSONObject x = arr.getJSONObject(j);
                st.append(x.optString("name")).append(": ").append(x.optString("status")).append("  ");
                if (!"completed".equals(x.optString("status"))) all = false;
            }
            if (!st.toString().equals(last)) { last = st.toString(); say(last); }
            if (all) { runs = arr; break; }
            if (el > 1800) { say("Слишком долго. Проверь вкладку Actions вручную."); return; }
        }

        for (int j = 0; j < runs.length(); j++) {
            JSONObject x = runs.getJSONObject(j);
            long id = x.getLong("id");
            if ("success".equals(x.optString("conclusion"))) getApks(rp, id, base, x.optInt("run_number"));
            else failed(rp, id, x.optString("html_url"), x.optString("conclusion"));
        }
    }

    void getApks(String rp, long runId, String base, int num) throws Exception {
        JSONArray arts = new JSONObject(api("GET", rp + "/actions/runs/" + runId + "/artifacts", null))
                .getJSONArray("artifacts");
        if (arts.length() == 0) { say("Сборка прошла, но артефактов нет."); return; }
        int k = 0;
        for (int a = 0; a < arts.length(); a++) {
            long aid = arts.getJSONObject(a).getLong("id");
            byte[] z = download(rp + "/actions/artifacts/" + aid + "/zip");
            try (ZipInputStream zi = new ZipInputStream(new ByteArrayInputStream(z))) {
                ZipEntry ze;
                while ((ze = zi.getNextEntry()) != null) {
                    if (!ze.getName().endsWith(".apk")) continue;
                    String fn = base + "-" + num + (k > 0 ? "_" + k : "") + ".apk";
                    k++;
                    apkUri = saveDownload(fn, readAll(zi));
                    say("✅ Готово: Загрузки/" + fn);
                    runOnUiThread(() -> bInstall.setEnabled(true));
                }
            }
        }
    }

    void failed(String rp, long runId, String url, String concl) throws Exception {
        say("❌ Сборка упала (" + concl + ")\n" + url);
        JSONArray jobs = new JSONObject(api("GET", rp + "/actions/runs/" + runId + "/jobs", null))
                .getJSONArray("jobs");
        for (int i = 0; i < jobs.length(); i++) {
            JSONObject job = jobs.getJSONObject(i);
            if (!"failure".equals(job.optString("conclusion"))) continue;
            String logs = new String(download(rp + "/actions/jobs/" + job.getLong("id") + "/logs"), StandardCharsets.UTF_8)
                    .replaceAll("\u001B\\[[0-9;]*m", "");
            lastLog = logs.length() > 3500 ? logs.substring(logs.length() - 3500) : logs;
            say("Хвост лога:\n" + lastLog + "\n(Нажми «Копировать лог» и пришли Claude)");
            break;
        }
    }

    // ---------- вспомогательное ----------
    Map<String, byte[]> readZip(Uri u) throws Exception {
        Map<String, byte[]> m = new LinkedHashMap<>();
        try (ZipInputStream zi = new ZipInputStream(getContentResolver().openInputStream(u))) {
            ZipEntry e;
            while ((e = zi.getNextEntry()) != null) {
                String n = e.getName().replace('\\', '/');
                if (e.isDirectory() || n.startsWith("/") || n.contains("..")
                        || n.startsWith("__MACOSX") || n.endsWith(".DS_Store")) continue;
                m.put(n, readAll(zi));
            }
        }
        return m;
    }

    static byte[] readAll(InputStream in) throws Exception {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int r;
        while ((r = in.read(buf)) > 0) o.write(buf, 0, r);
        return o.toByteArray();
    }

    String displayName(Uri u) {
        String n = "upload.zip";
        try (Cursor c = getContentResolver().query(u, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int ix = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (ix >= 0) n = c.getString(ix);
            }
        } catch (Exception e) { }
        return n;
    }

    Uri saveDownload(String name, byte[] data) throws Exception {
        ContentValues v = new ContentValues();
        v.put(MediaStore.Downloads.DISPLAY_NAME, name);
        v.put(MediaStore.Downloads.MIME_TYPE, "application/vnd.android.package-archive");
        v.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
        Uri u = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
        try (OutputStream o = getContentResolver().openOutputStream(u)) { o.write(data); }
        return u;
    }

    void copyLog() {
        String t = lastLog.isEmpty() ? logv.getText().toString() : lastLog;
        ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("log", t));
        Toast.makeText(this, "Скопировано", Toast.LENGTH_SHORT).show();
    }

    void install() {
        if (apkUri == null) return;
        if (!getPackageManager().canRequestPackageInstalls()) {
            startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName())));
            say("Разреши установку из GitBuild и нажми «Установить APK» снова.");
            return;
        }
        Intent i = new Intent(Intent.ACTION_VIEW);
        i.setDataAndType(apkUri, "application/vnd.android.package-archive");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(i);
    }
}
