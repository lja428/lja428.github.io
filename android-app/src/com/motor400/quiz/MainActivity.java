package com.motor400.quiz;

import android.Manifest;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import android.util.Base64;
import android.view.View;
import android.view.Window;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends Activity {
    private static final String APP_HOST = "appassets.androidplatform.net";
    private static final String START_URL = "https://appassets.androidplatform.net/index.html";
    private static final int REQ_FILE_CHOOSER = 1001;
    private static final int REQ_STORAGE_PERMISSION = 1002;

    private WebView webView;
    private ValueCallback<Uri[]> filePathCallback;
    private final Object importLock = new Object();
    private String pendingImportJson;

    private final DownloadBridge downloadBridge = new DownloadBridge();
    private String pendingContent;
    private String pendingName;
    private String pendingMime;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setupWindow();

        webView = new WebView(this);
        webView.setBackgroundColor(Color.parseColor("#EEF4FB"));
        webView.setVerticalScrollBarEnabled(false);
        webView.setHorizontalScrollBarEnabled(false);
        webView.setOverScrollMode(View.OVER_SCROLL_NEVER);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(true);
        settings.setSupportZoom(false);
        settings.setBuiltInZoomControls(false);
        settings.setDisplayZoomControls(false);
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);
        settings.setTextZoom(100);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        if (Build.VERSION.SDK_INT >= 29 && Build.VERSION.SDK_INT < 33) {
            settings.setForceDark(WebSettings.FORCE_DARK_OFF);
        }
        if (Build.VERSION.SDK_INT >= 33) {
            settings.setAlgorithmicDarkeningAllowed(false);
        }

        webView.addJavascriptInterface(downloadBridge, "AndroidDownloader");
        webView.addJavascriptInterface(new HttpBridge(), "AndroidHttp");
        webView.addJavascriptInterface(new ImportBridge(), "AndroidImport");
        consumeImportIntent(getIntent());

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (filePathCallback != null) {
                    filePathCallback.onReceiveValue(null);
                }
                filePathCallback = callback;
                try {
                    Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                    intent.addCategory(Intent.CATEGORY_OPENABLE);
                    intent.setType("*/*");
                    if (params != null && params.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE) {
                        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                    }
                    startActivityForResult(intent, REQ_FILE_CHOOSER);
                    return true;
                } catch (Exception e) {
                    filePathCallback = null;
                    if (callback != null) {
                        callback.onReceiveValue(null);
                    }
                    Toast.makeText(MainActivity.this, "无法打开文件选择器", Toast.LENGTH_SHORT).show();
                    return false;
                }
            }
        });

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if (uri != null && "https".equals(uri.getScheme()) && APP_HOST.equals(uri.getHost())) {
                    return serveAsset(uri.getPath());
                }
                return null;
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if (uri == null) {
                    return false;
                }
                String scheme = uri.getScheme();
                if ("https".equals(scheme) && APP_HOST.equals(uri.getHost())) {
                    return false;
                }
                if ("http".equals(scheme) || "https".equals(scheme)) {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, uri));
                    } catch (ActivityNotFoundException ignored) {
                    }
                }
                return true;
            }
        });

        webView.loadUrl(START_URL);
        setContentView(webView);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == REQ_FILE_CHOOSER) {
            if (filePathCallback == null) {
                super.onActivityResult(requestCode, resultCode, data);
                return;
            }
            Uri[] results = null;
            if (resultCode == RESULT_OK && data != null) {
                ClipData clipData = data.getClipData();
                if (clipData != null && clipData.getItemCount() > 0) {
                    ArrayList<Uri> uris = new ArrayList<>();
                    for (int i = 0; i < clipData.getItemCount(); i++) {
                        Uri uri = clipData.getItemAt(i).getUri();
                        if (uri != null) {
                            uris.add(uri);
                        }
                    }
                    if (!uris.isEmpty()) {
                        results = uris.toArray(new Uri[0]);
                    }
                } else if (data.getData() != null) {
                    results = new Uri[]{data.getData()};
                }
            }
            filePathCallback.onReceiveValue(results);
            filePathCallback = null;
            return;
        }
        super.onActivityResult(requestCode, resultCode, data);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        consumeImportIntent(intent);
    }

    private static Uri extractImportUri(Intent intent) {
        if (intent == null) return null;
        Uri data = intent.getData();
        if (data != null) return data;
        try {
            Uri stream = intent.getParcelableExtra(Intent.EXTRA_STREAM);
            if (stream != null) return stream;
        } catch (Exception ignored) {
        }
        ClipData clip = intent.getClipData();
        if (clip != null && clip.getItemCount() > 0) {
            return clip.getItemAt(0).getUri();
        }
        return null;
    }

    private void consumeImportIntent(final Intent intent) {
        if (intent == null) return;
        final String action = intent.getAction();
        if (!Intent.ACTION_SEND.equals(action) && !Intent.ACTION_VIEW.equals(action)) return;
        final Uri uri = extractImportUri(intent);
        final String sharedText = Intent.ACTION_SEND.equals(action) ? intent.getStringExtra(Intent.EXTRA_TEXT) : null;
        if (uri == null && (sharedText == null || sharedText.trim().isEmpty())) return;
        final String intentType = intent.getType();
        new Thread(() -> {
            String payload = buildImportPayload(uri, intentType, sharedText);
            synchronized (importLock) {
                pendingImportJson = payload;
            }
        }).start();
    }

    private String buildImportPayload(Uri uri, String intentType, String sharedText) {
        try {
            JSONObject out = new JSONObject();
            if (uri == null) {
                byte[] bytes = (sharedText == null ? "" : sharedText).getBytes(StandardCharsets.UTF_8);
                out.put("name", "分享文本.txt");
                out.put("mime", "text/plain");
                out.put("base64", Base64.encodeToString(bytes, Base64.NO_WRAP));
                return out.toString();
            }
            String name = queryDisplayName(uri);
            if (name == null || name.trim().isEmpty()) {
                name = uri.getLastPathSegment();
            }
            if (name == null || name.trim().isEmpty()) {
                name = "分享题库";
            }
            String mime = getContentResolver().getType(uri);
            if (mime == null || mime.trim().isEmpty()) {
                mime = (intentType == null || intentType.trim().isEmpty()) ? "application/octet-stream" : intentType;
            }
            if (name.indexOf('.') < 0) {
                String ext = extensionForMime(mime);
                if (!ext.isEmpty()) {
                    name = name + ext;
                }
            }
            byte[] bytes = readLimited(uri, 12 * 1024 * 1024);
            out.put("name", sanitizeFileName(name));
            out.put("mime", mime);
            out.put("base64", Base64.encodeToString(bytes, Base64.NO_WRAP));
            return out.toString();
        } catch (Exception e) {
            try {
                JSONObject err = new JSONObject();
                String msg = e.getMessage();
                err.put("error", msg == null ? e.getClass().getSimpleName() : msg);
                return err.toString();
            } catch (Exception ignored) {
                return "{\"error\":\"无法读取分享文件\"}";
            }
        }
    }

    private String queryDisplayName(Uri uri) {
        Cursor cursor = null;
        try {
            cursor = getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null);
            if (cursor != null && cursor.moveToFirst()) {
                int idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) {
                    return cursor.getString(idx);
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (cursor != null) {
                try {
                    cursor.close();
                } catch (Exception ignored) {
                }
            }
        }
        return null;
    }

    private static String extensionForMime(String mime) {
        String lower = mime == null ? "" : mime.toLowerCase(Locale.US);
        if (lower.contains("pdf")) return ".pdf";
        if (lower.contains("wordprocessingml")) return ".docx";
        if (lower.contains("spreadsheetml")) return ".xlsx";
        if (lower.contains("json")) return ".json";
        if (lower.contains("csv")) return ".csv";
        if (lower.startsWith("text/")) return ".txt";
        if (lower.contains("png")) return ".png";
        if (lower.contains("jpeg") || lower.contains("jpg")) return ".jpg";
        if (lower.contains("webp")) return ".webp";
        return "";
    }

    private byte[] readLimited(Uri uri, int maxBytes) throws IOException {
        InputStream input = getContentResolver().openInputStream(uri);
        if (input == null) {
            throw new IOException("无法打开分享文件");
        }
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int total = 0;
        try {
            int n;
            while ((n = input.read(buffer)) != -1) {
                total += n;
                if (total > maxBytes) {
                    throw new IOException("文件超过 12MB，请打开 App 后用“导入题库”选择文件");
                }
                output.write(buffer, 0, n);
            }
        } finally {
            try {
                input.close();
            } catch (Exception ignored) {
            }
        }
        return output.toByteArray();
    }

    private class ImportBridge {
        @JavascriptInterface
        public String getPendingFile() {
            synchronized (importLock) {
                if (pendingImportJson == null) return "";
                String out = pendingImportJson;
                pendingImportJson = null;
                return out;
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_STORAGE_PERMISSION) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED && pendingContent != null) {
                final String content = pendingContent;
                final String name = pendingName;
                final String mime = pendingMime;
                pendingContent = null;
                pendingName = null;
                pendingMime = null;
                new Thread(() -> {
                    final String result = writeToDownloads(name, mime, content);
                    runOnUiThread(() -> Toast.makeText(MainActivity.this, result, Toast.LENGTH_LONG).show());
                }).start();
            } else {
                pendingContent = null;
                pendingName = null;
                pendingMime = null;
                Toast.makeText(this, "未授权存储权限，保存失败", Toast.LENGTH_LONG).show();
            }
        }
    }

    private void setupWindow() {
        Window window = getWindow();
        window.setStatusBarColor(Color.parseColor("#2563EB"));
        window.setNavigationBarColor(Color.WHITE);
        int flags = window.getDecorView().getSystemUiVisibility();
        if (Build.VERSION.SDK_INT >= 27) {
            flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        window.getDecorView().setSystemUiVisibility(flags);
    }

    private static String sanitizeFileName(String name) {
        String n = name == null ? "" : name.trim();
        n = n.replaceAll("[\\\\/:*?\"<>|\\r\\n]", "_");
        if (n.isEmpty()) {
            n = "AI刷题机导出.txt";
        }
        if (n.length() > 120) {
            n = n.substring(0, 120);
        }
        return n;
    }

    private static String readAll(InputStream input) throws IOException {
        if (input == null) {
            return "";
        }
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = input.read(buf)) != -1) {
            bos.write(buf, 0, n);
        }
        input.close();
        return new String(bos.toByteArray(), StandardCharsets.UTF_8);
    }

    private String writeToDownloads(String name, String mime, String content) {
        String safeName = sanitizeFileName(name);
        String cleanMime = mime == null || mime.trim().isEmpty() ? "application/octet-stream" : mime;
        int semi = cleanMime.indexOf(';');
        if (semi >= 0) {
            cleanMime = cleanMime.substring(0, semi).trim();
        }
        byte[] bytes = content == null ? new byte[0] : content.getBytes(StandardCharsets.UTF_8);
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues values = new ContentValues();
                values.put(MediaStore.MediaColumns.DISPLAY_NAME, safeName);
                values.put(MediaStore.MediaColumns.MIME_TYPE, cleanMime);
                values.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                values.put(MediaStore.MediaColumns.IS_PENDING, 1);
                Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
                if (uri == null) {
                    return "保存失败：无法创建下载文件";
                }
                try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                    if (os == null) {
                        return "保存失败：无法写入下载文件";
                    }
                    os.write(bytes);
                    os.flush();
                }
                values.clear();
                values.put(MediaStore.MediaColumns.IS_PENDING, 0);
                getContentResolver().update(uri, values, null, null);
                return "已保存到下载目录：" + safeName;
            } else {
                if (checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                    return "NEED_PERMISSION";
                }
                File dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                if (dir != null && !dir.exists()) {
                    dir.mkdirs();
                }
                File outFile = new File(dir, safeName);
                try (FileOutputStream fos = new FileOutputStream(outFile)) {
                    fos.write(bytes);
                    fos.flush();
                }
                return "已保存到下载目录：" + safeName;
            }
        } catch (Exception e) {
            return "保存失败：" + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
        }
    }

    private class DownloadBridge {
        private String fileName;
        private String mimeType;
        private final StringBuilder buffer = new StringBuilder();

        @JavascriptInterface
        public synchronized void beginSave(String name, String mime) {
            fileName = sanitizeFileName(name);
            mimeType = mime;
            buffer.setLength(0);
        }

        @JavascriptInterface
        public synchronized void writeChunk(String chunk) {
            if (chunk != null) {
                buffer.append(chunk);
            }
        }

        @JavascriptInterface
        public synchronized String finishSave() {
            String content = buffer.toString();
            buffer.setLength(0);
            String name = fileName == null ? "AI刷题机导出.txt" : fileName;
            String mime = mimeType;
            fileName = null;
            mimeType = null;
            if (Build.VERSION.SDK_INT < 29 && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                pendingContent = content;
                pendingName = name;
                pendingMime = mime;
                runOnUiThread(() -> requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, REQ_STORAGE_PERMISSION));
                return "请在弹窗中允许存储权限，授权后会自动保存：" + name;
            }
            return writeToDownloads(name, mime, content);
        }
    }

    private class HttpBridge {
        @JavascriptInterface
        public String request(String method, String urlString, String headersJson, String body) {
            HttpURLConnection conn = null;
            try {
                URL url = new URL(urlString);
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod((method == null ? "GET" : method).toUpperCase(Locale.US));
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(45000);
                if (headersJson != null && !headersJson.trim().isEmpty()) {
                    try {
                        JSONObject headers = new JSONObject(headersJson);
                        java.util.Iterator<String> keys = headers.keys();
                        while (keys.hasNext()) {
                            String key = keys.next();
                            conn.setRequestProperty(key, headers.optString(key));
                        }
                    } catch (Exception ignored) {
                    }
                }
                if (body != null) {
                    conn.setDoOutput(true);
                    byte[] payload = body.getBytes(StandardCharsets.UTF_8);
                    try (OutputStream os = conn.getOutputStream()) {
                        os.write(payload);
                        os.flush();
                    }
                }
                int status = conn.getResponseCode();
                InputStream input = status >= 400 ? conn.getErrorStream() : conn.getInputStream();
                String text = readAll(input);
                JSONObject out = new JSONObject();
                out.put("status", status);
                out.put("body", text);
                return out.toString();
            } catch (Exception e) {
                try {
                    JSONObject out = new JSONObject();
                    out.put("status", 0);
                    String msg = e.getMessage();
                    out.put("error", msg == null ? e.getClass().getSimpleName() : msg);
                    return out.toString();
                } catch (Exception ignored) {
                    return "{\"status\":0,\"error\":\"network error\"}";
                }
            } finally {
                if (conn != null) {
                    conn.disconnect();
                }
            }
        }

        @JavascriptInterface
        public String postJson(String urlString, String body, String apiKey) {
            HttpURLConnection conn = null;
            try {
                URL url = new URL(urlString);
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(95000);
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                conn.setRequestProperty("Authorization", "Bearer " + apiKey);
                byte[] payload = body == null ? new byte[0] : body.getBytes(StandardCharsets.UTF_8);
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(payload);
                    os.flush();
                }
                int status = conn.getResponseCode();
                InputStream input = status >= 400 ? conn.getErrorStream() : conn.getInputStream();
                String text = readAll(input);
                JSONObject out = new JSONObject();
                out.put("status", status);
                out.put("body", text);
                return out.toString();
            } catch (Exception e) {
                try {
                    JSONObject out = new JSONObject();
                    out.put("status", 0);
                    String msg = e.getMessage();
                    out.put("error", msg == null ? e.getClass().getSimpleName() : msg);
                    return out.toString();
                } catch (Exception ignored) {
                    return "{\"status\":0,\"error\":\"network error\"}";
                }
            } finally {
                if (conn != null) {
                    conn.disconnect();
                }
            }
        }
    }

    private WebResourceResponse serveAsset(String path) {
        String name = path == null ? "" : path;
        while (name.startsWith("/")) {
            name = name.substring(1);
        }
        if (name.isEmpty()) {
            name = "index.html";
        }
        try {
            name = Uri.decode(name);
        } catch (Exception ignored) {
        }
        if (name.contains("..")) {
            return notFound();
        }
        try {
            InputStream stream = getAssets().open(name);
            String mime = guessMime(name);
            String encoding = isText(mime) ? "utf-8" : null;
            WebResourceResponse response = new WebResourceResponse(mime, encoding, stream);
            Map<String, String> headers = new HashMap<>();
            headers.put("Cache-Control", "no-cache");
            response.setResponseHeaders(headers);
            return response;
        } catch (IOException e) {
            return notFound();
        }
    }

    private static boolean isText(String mime) {
        return mime.startsWith("text/")
                || "application/javascript".equals(mime)
                || "application/json".equals(mime)
                || "application/manifest+json".equals(mime)
                || "image/svg+xml".equals(mime);
    }

    private static String guessMime(String name) {
        String lower = name.toLowerCase(Locale.US);
        if (lower.endsWith(".html") || lower.endsWith(".htm")) return "text/html";
        if (lower.endsWith(".js")) return "application/javascript";
        if (lower.endsWith(".css")) return "text/css";
        if (lower.endsWith(".json")) return "application/json";
        if (lower.endsWith(".webmanifest")) return "application/manifest+json";
        if (lower.endsWith(".png")) return "image/png";
        if (lower.endsWith(".svg")) return "image/svg+xml";
        if (lower.endsWith(".ico")) return "image/x-icon";
        return "application/octet-stream";
    }

    private static WebResourceResponse notFound() {
        return new WebResourceResponse(
                "text/plain",
                "utf-8",
                404,
                "Not Found",
                null,
                new ByteArrayInputStream(new byte[0]));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (webView != null) {
            webView.onResume();
            webView.resumeTimers();
        }
    }

    @Override
    protected void onPause() {
        if (webView != null) {
            webView.onPause();
            webView.pauseTimers();
        }
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (filePathCallback != null) {
            filePathCallback.onReceiveValue(null);
            filePathCallback = null;
        }
        if (webView != null) {
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }
}