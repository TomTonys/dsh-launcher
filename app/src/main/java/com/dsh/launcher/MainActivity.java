package com.dsh.launcher;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity {

    private static final int REQUEST_FILE_CHOOSER = 1001;

    private Prefs prefs;
    private WebView webView;
    private ProgressBar progress;
    private TextView emptyHint;
    private LinearLayout emptyView;

    /** WebView 弹文件选择器时挂起的回调：系统选完文件后要用它把结果交回网页。 */
    private ValueCallback<Uri[]> fileChooserCallback;

    /** 内网/外网切换：外网当前是否处于选中态（仅用于菜单显示）。 */
    private boolean wanMode = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            setContentView(R.layout.activity_main);

            // 先做控件查找：保证无论后续哪一步异常，成员变量都不会是 null
            webView = findViewById(R.id.webview);
            progress = findViewById(R.id.progress);
            emptyView = findViewById(R.id.empty_view);
            emptyHint = findViewById(R.id.empty_hint);

            prefs = new Prefs(this);
            prefs.ensureAdminDefault();
            setupWebView();

            if (prefs.getActiveUrl().isEmpty()) {
                showEmpty();
                // 首次启动没地址 → 进设置页（延迟到主线程空闲，避免和 resume 竞争）
                if (webView != null) {
                    webView.post(() -> {
                        if (!isFinishing() && !isDestroyed()) {
                            try {
                                startActivity(new Intent(this, SettingsActivity.class));
                            } catch (Throwable ignored) {
                            }
                        }
                    });
                }
            } else {
                loadActive();
            }
        } catch (Throwable t) {
            // 任何初始化异常都不能让 App 直接闪退，退化成可用的提示页
            DshApp.writeCrash(this, "MainActivity.onCreate", t);
            try {
                showEmpty();
                if (emptyHint != null) {
                    emptyHint.setText("初始化失败：" + t.getMessage());
                }
            } catch (Throwable ignored) {
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void setupWebView() {
        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setSupportZoom(true);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        s.setUserAgentString(s.getUserAgentString() + " DshLauncher/1.0");

        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        cm.setAcceptThirdPartyCookies(webView, true);

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                progress.setVisibility(newProgress >= 100 ? View.GONE : View.VISIBLE);
                progress.setProgress(newProgress);
                }

            @Override
            public void onReceivedTitle(WebView view, String title) {
                setTitle(title == null || title.isEmpty() ? getString(R.string.app_name) : title);
            }

            // 网页里的 <input type="file">（DSH 的"文件"上传按钮走的就是这个）
            // 在 WebView 里必须由这里接住并弹系统选择器；不实现会被静默吞掉，点了没反应。
            @Override
            public boolean onShowFileChooser(WebView view,
                                             ValueCallback<Uri[]> filePathCallback,
                                             FileChooserParams fileChooserParams) {
                // 上一次的回调还没交结果就又被点了：先给它一个“取消”，否则选择器不会再弹
                if (fileChooserCallback != null) {
                    fileChooserCallback.onReceiveValue(null);
                }
                fileChooserCallback = filePathCallback;

                // 不用 createIntent()：它带着 acceptance types 转出来的数组 intent，
                // 套一层 createChooser 之后个别 ROM 的「文件选择器」解析不稳定；
                // 直接给 ACTION_GET_CONTENT + 同样的 MIME 过滤，系统文件选择器必弹。
                Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                String[] types = fileChooserParams.getAcceptTypes();
                StringBuilder accept = new StringBuilder();
                if (types != null) {
                    for (String t : types) {
                        if (t != null && !t.trim().isEmpty() && accept.indexOf(t) < 0) {
                            if (accept.length() > 0) accept.append(",");
                            accept.append(t);
                        }
                    }
                }
                if (accept.length() == 0) {
                    intent.setType("*/*");
                } else {
                    // 允许一次选多种类型（例如图片+文档）
                    intent.setType("*/*");
                    intent.putExtra(Intent.EXTRA_MIME_TYPES, accept.toString().split(","));
                }

                // 多选交给系统，别让选择器只允许单选
                if (fileChooserParams.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE) {
                    intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                }

                try {
                    startActivityForResult(Intent.createChooser(intent, "选择文件"), REQUEST_FILE_CHOOSER);
                } catch (Exception e) {
                    fileChooserCallback = null;
                    filePathCallback.onReceiveValue(null);
                    Toast.makeText(MainActivity.this, "无法打开文件选择器：" + e.getMessage(),
                            Toast.LENGTH_LONG).show();
                    return false;
                }
                return true;
            }
        });

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                String scheme = uri.getScheme();
                if (scheme == null) return false;
                // 页面内部链接留在 WebView 里；外部协议交给系统
                if (scheme.startsWith("http") || scheme.startsWith("https")) return false;
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, uri));
                } catch (Exception ignored) {
                }
                return true;
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                progress.setVisibility(View.GONE);
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request,
                                        android.webkit.WebResourceError error) {
                if (request.isForMainFrame()) {
                    progress.setVisibility(View.GONE);
                    // 失败时给个可点的重试提示
                    Toast.makeText(MainActivity.this,
                            "加载失败：" + error.getDescription(), Toast.LENGTH_LONG).show();
                }
            }
        });

    }

    @Override
    protected void onDestroy() {
        // 页面销毁时把还挂着的文件选择回调交掉，避免 WebView 侧回调泄漏/卡住
        if (fileChooserCallback != null) {
            fileChooserCallback.onReceiveValue(null);
            fileChooserCallback = null;
        }
        if (webView != null) {
            webView.destroy();
        }
        super.onDestroy();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == REQUEST_FILE_CHOOSER) {
            ValueCallback<Uri[]> callback = fileChooserCallback;
            fileChooserCallback = null;
            if (callback != null) {
                callback.onReceiveValue(fileChooserResult(resultCode, data));
            }
            return;
        }
        super.onActivityResult(requestCode, resultCode, data);
    }

    /**
     * 把系统选择器的返回整理成 WebView 要的 Uri[]。
     * 用户取消时返回 null（网页会当成没选文件）；单选和多选都覆盖。
     */
    private Uri[] fileChooserResult(int resultCode, Intent data) {
        if (resultCode != Activity.RESULT_OK || data == null) {
            return null;
        }
        List<Uri> uris = new ArrayList<>();

        // 多选：ClipData 里可能有一个或多个条目
        ClipData clip = data.getClipData();
        if (clip != null) {
            for (int i = 0; i < clip.getItemCount(); i++) {
                Uri uri = clip.getItemAt(i).getUri();
                if (uri != null) {
                    uris.add(uri);
                }
            }
        }

        // 单选：结果在 data 的 data 里
        Uri single = data.getData();
        if (single != null) {
            uris.add(single);
        }

        if (uris.isEmpty()) {
            return null;
        }
        return uris.toArray(new Uri[0]);
    }

    private void loadActive() {
        if (prefs == null || webView == null) return;
        String url = prefs.getActiveUrl();
        if (url == null || url.isEmpty()) {
            showEmpty();
            return;
        }
        if (emptyView != null) emptyView.setVisibility(View.GONE);
        webView.setVisibility(View.VISIBLE);
        try {
            webView.loadUrl(url);
        } catch (Throwable t) {
            showEmpty();
            if (emptyHint != null) emptyHint.setText("加载失败：" + t.getMessage());
        }
    }

    private void showEmpty() {
        if (emptyView != null) emptyView.setVisibility(View.VISIBLE);
        if (webView != null) webView.setVisibility(View.GONE);
        if (emptyHint != null) emptyHint.setText(getString(R.string.empty_hint));
    }

    // ---------- 菜单 ----------

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.main_menu, menu);
        return true;
    }

    @Override
    public boolean onPrepareOptionsMenu(Menu menu) {
        if (prefs == null) return super.onPrepareOptionsMenu(menu);
        MenuItem switchItem = menu.findItem(R.id.action_switch);
        MenuItem adminItem = menu.findItem(R.id.action_admin);

        // 切换：两个地址都填了才显示；否则隐藏（需求：未填齐不支持切换）
        boolean canSwitch = prefs.canSwitch();
        switchItem.setVisible(canSwitch);
        if (canSwitch) {
            switchItem.setTitle(prefs.isLan() ? "切到外网" : "切到内网");
        }

        // 管理页面：未设置时不显示
        boolean hasAdmin = prefs.hasAdmin();
        adminItem.setVisible(hasAdmin);

        return super.onPrepareOptionsMenu(menu);
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.action_switch) {
            if (!prefs.canSwitch()) {
                Toast.makeText(this, "内网、外网地址都填了才能切换", Toast.LENGTH_SHORT).show();
                return true;
            }
            prefs.setMode(prefs.isLan() ? Prefs.MODE_WAN : Prefs.MODE_LAN);
            loadActive();
            invalidateOptionsMenu();
            Toast.makeText(this, "已切到" + prefs.getModeLabel() + "：" + prefs.getActiveUrl(),
                    Toast.LENGTH_SHORT).show();
            return true;
        }
        if (id == R.id.action_admin) {
            String admin = prefs.getAdminEntryUrl();
            if (admin != null) {
                startActivity(new Intent(this, AdminActivity.class));
            }
            return true;
        }
        if (id == R.id.action_reload) {
            if (webView != null) webView.reload();
            return true;
        }
        if (id == R.id.action_settings) {
            startActivity(new Intent(this, SettingsActivity.class));
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    protected void onResume() {
        super.onResume();
        try {
            if (prefs == null || webView == null) return;
            invalidateOptionsMenu();
            // 设置里改了地址后回到主页，重新加载
            String active = prefs.getActiveUrl();
            String current = webView.getUrl();
            if (active.isEmpty()) {
                showEmpty();
            } else {
                if (emptyView != null) emptyView.setVisibility(View.GONE);
                webView.setVisibility(View.VISIBLE);
                if (current == null || !current.startsWith(active)) {
                    loadActive();
                }
            }
        } catch (Throwable t) {
            // 恢复阶段任何异常都不能闪退
            DshApp.writeCrash(this, "MainActivity.onResume", t);
            showEmpty();
            if (emptyHint != null) emptyHint.setText("恢复失败：" + t.getMessage());
        }
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }
}
