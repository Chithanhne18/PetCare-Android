package com.example.petcare.activity;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.ImageButton;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;

import com.example.petcare.R;
import com.example.petcare.util.InsetsHelper;

import java.util.Locale;

/**
 * Màn hình đọc bài viết hướng dẫn chăm sóc chi tiết bằng WebView.
 * Tự động mở tệp PDF (như tiêu chuẩn giống FCI) và liên kết ngoài bằng trình duyệt/ứng dụng phù hợp.
 */
public class GuideWebViewActivity extends AppCompatActivity {

    public static final String EXTRA_TITLE = "extra_title";
    public static final String EXTRA_URL = "extra_url";

    private WebView webView;
    private ProgressBar progressBar;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_guide_webview);
        InsetsHelper.applyRootInsets(this, R.id.main, true);

        ImageButton btnBack = findViewById(R.id.btnBackWeb);
        TextView tvTitle = findViewById(R.id.tvWebTitle);
        progressBar = findViewById(R.id.progressWeb);
        webView = findViewById(R.id.webViewGuide);

        String title = getIntent().getStringExtra(EXTRA_TITLE);
        String url = getIntent().getStringExtra(EXTRA_URL);
        if (title != null && !title.isEmpty()) tvTitle.setText(title);
        if (url == null || url.trim().isEmpty()) url = "https://vi.wikipedia.org/wiki/Ch%C3%B3";

        btnBack.setOnClickListener(v -> finish());

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setBuiltInZoomControls(true);
        settings.setDisplayZoomControls(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                String link = uri.toString();
                String lower = link.toLowerCase(Locale.ROOT);
                String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);

                // WebView không hiển thị trực tiếp file PDF (ví dụ tài liệu tiêu chuẩn FCI) -> mở trình duyệt/ứng dụng đọc PDF
                if (lower.endsWith(".pdf") || lower.contains(".pdf?") || lower.contains("fci.be/")) {
                    openExternally(uri);
                    return true;
                }
                if (!"http".equals(scheme) && !"https".equals(scheme)) {
                    openExternally(uri);
                    return true;
                }
                return false;
            }
        });

        webView.setDownloadListener((dlUrl, userAgent, contentDisposition, mimetype, contentLength) -> {
            if (dlUrl != null && !dlUrl.isEmpty()) {
                openExternally(Uri.parse(dlUrl));
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                if (newProgress < 100) {
                    progressBar.setVisibility(View.VISIBLE);
                    progressBar.setProgress(newProgress);
                } else {
                    progressBar.setVisibility(View.GONE);
                }
            }
        });
        webView.loadUrl(url);

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (webView.canGoBack()) webView.goBack();
                else finish();
            }
        });
    }

    private void openExternally(Uri uri) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, uri);
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, "Không tìm thấy trình duyệt/ứng dụng để mở liên kết này", Toast.LENGTH_SHORT).show();
        }
    }
}
