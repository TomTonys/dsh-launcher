package com.dsh.launcher;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.MenuItem;
import android.widget.Button;
import android.widget.EditText;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

public class SettingsActivity extends AppCompatActivity {

    private Prefs prefs;
    private EditText etLan, etWan, etAdmin;
    private RadioGroup rgMode;
    private RadioButton rbLan, rbWan;
    private TextView tvSwitchHint;
    private Button btnSave;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            init();
        } catch (Throwable t) {
            Toast.makeText(this, "设置页初始化失败：" + t.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void init() {
        setContentView(R.layout.activity_settings);
        prefs = new Prefs(this);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle(R.string.settings_title);
        }

        etLan = findViewById(R.id.et_lan);
        etWan = findViewById(R.id.et_wan);
        etAdmin = findViewById(R.id.et_admin);
        rgMode = findViewById(R.id.rg_mode);
        rbLan = findViewById(R.id.rb_lan);
        rbWan = findViewById(R.id.rb_wan);
        tvSwitchHint = findViewById(R.id.tv_switch_hint);
        btnSave = findViewById(R.id.btn_save);

        etLan.setText(prefs.getLanUrl());
        etWan.setText(prefs.getWanUrl());
        etAdmin.setText(prefs.getAdminUrl());

        // 如果有上次崩溃记录，显示在设置页，方便排查
        java.io.File crash = new java.io.File(getFilesDir(), "last_crash.txt");
        if (crash.exists()) {
            try {
                byte[] data = new byte[(int) crash.length()];
                java.io.FileInputStream in = new java.io.FileInputStream(crash);
                in.read(data);
                in.close();
                crash.delete();
                String msg = new String(data, "UTF-8");
                if (msg.length() > 600) msg = msg.substring(0, 600) + "...";
                new AlertDialog.Builder(this)
                        .setTitle("上次崩溃记录")
                        .setMessage(msg)
                        .setPositiveButton("知道了", null)
                        .show();
            } catch (Throwable ignored) {
            }
        }

        boolean lan = prefs.isLan();
        rbLan.setChecked(lan);
        rbWan.setChecked(!lan);

        // 输入变化时实时更新「能否切换」的提示与可用性
        TextWatcher watcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { refreshSwitchState(); }
            @Override public void afterTextChanged(Editable s) {}
        };
        etLan.addTextChangedListener(watcher);
        etWan.addTextChangedListener(watcher);

        rgMode.setOnCheckedChangeListener((group, checkedId) -> refreshSwitchState());

        btnSave.setOnClickListener(v -> save());

        refreshSwitchState();
    }

    /** 两个地址都填了才允许切换；否则禁用并提示。 */
    private void refreshSwitchState() {
        if (etLan == null || etWan == null || rbLan == null || rbWan == null || tvSwitchHint == null) return;
        boolean canSwitch = !Prefs.normalize(etLan.getText().toString()).isEmpty()
                && !Prefs.normalize(etWan.getText().toString()).isEmpty();
        rbLan.setEnabled(canSwitch);
        rbWan.setEnabled(canSwitch);
        if (canSwitch) {
            tvSwitchHint.setText("内网、外网地址都已填写，可在主页菜单里切换。");
        } else {
            tvSwitchHint.setText("内网地址、外网地址都填了才能切换（现在只能用一个地址）。");
            // 没填齐时，如果选的是没地址的那个模式，强制回到有地址的那个
            String lan = Prefs.normalize(etLan.getText().toString());
            String wan = Prefs.normalize(etWan.getText().toString());
            if (lan.isEmpty() && wan.isEmpty()) {
                // 都没填，随它
            } else if (lan.isEmpty()) {
                rbWan.setChecked(true);
            } else if (wan.isEmpty()) {
                rbLan.setChecked(true);
            }
        }
    }

    private void save() {
        String lan = Prefs.normalize(etLan.getText().toString());
        String wan = Prefs.normalize(etWan.getText().toString());
        String admin = Prefs.normalize(etAdmin.getText().toString());

        if (lan.isEmpty() && wan.isEmpty()) {
            Toast.makeText(this, "至少填一个地址", Toast.LENGTH_SHORT).show();
            return;
        }

        prefs.setLanUrl(lan);
        prefs.setWanUrl(wan);
        prefs.setAdminUrl(admin);

        // 模式：两个都填才允许切换；只填一个则用那个
        if (!lan.isEmpty() && !wan.isEmpty()) {
            prefs.setMode(rbWan.isChecked() ? Prefs.MODE_WAN : Prefs.MODE_LAN);
        } else if (!lan.isEmpty()) {
            prefs.setMode(Prefs.MODE_LAN);
        } else {
            // 只有外网：强制模式为外网（setMode 需要 canSwitch，这里直接写）
            prefs.forceMode(Prefs.MODE_WAN);
        }

        // 管理地址留空 = 未设置 → 主页不显示管理入口
        Toast.makeText(this, "已保存", Toast.LENGTH_SHORT).show();
        setResult(RESULT_OK);
        finish();
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }
}
