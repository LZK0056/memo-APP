package com.rjgc.memo;

import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;
import android.content.SharedPreferences;
import android.text.InputType;
import android.widget.EditText;
import android.content.pm.PackageManager;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AlertDialog;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class SettingsActivity extends AppCompatActivity {

    private static final String PREF_LOCK = "memo_lock";
    private static final String PREF_MEMOS = "memos_pref";
    private static final String KEY_MEMOS_JSON = "memos_json";
    private static final String KEY_GLOBAL_PWD = "global_lock_pwd";
    private static final String KEY_SORT_MODE = "sort_mode";
    public static final String SORT_BY_UPDATED = "updated";
    public static final String SORT_BY_CREATED = "created";

    private TextView btnSortByUpdated;
    private TextView btnSortByCreated;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_settings);
        setTitle(R.string.settings_title);

        // 排序设置
        btnSortByUpdated = findViewById(R.id.btnSortByUpdated);
        btnSortByCreated = findViewById(R.id.btnSortByCreated);
        btnSortByUpdated.setOnClickListener(v -> setSortMode(SORT_BY_UPDATED));
        btnSortByCreated.setOnClickListener(v -> setSortMode(SORT_BY_CREATED));
        updateSortUI();

        // 安全设置
        TextView setPwd = findViewById(R.id.btnSetPwd);
        TextView changePwd = findViewById(R.id.btnChangePwd);
        setPwd.setOnClickListener(v -> onSetPassword());
        changePwd.setOnClickListener(v -> onChangePassword());
        
        // 版本信息
        TextView tvVersion = findViewById(R.id.tvVersion);
        try {
            String versionName = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
            tvVersion.setText("版本 " + versionName);
        } catch (PackageManager.NameNotFoundException e) {
            tvVersion.setText(R.string.settings_version);
        }

        TextView back = findViewById(R.id.btnBackSettings);
        if (back != null) back.setOnClickListener(v -> finish());

        android.view.View topBar = findViewById(R.id.topBarSettings);
        if (topBar != null) {
            androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(topBar, (v, insets) -> {
                androidx.core.graphics.Insets sb = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars());
                v.setPadding(v.getPaddingLeft(), sb.top, v.getPaddingRight(), v.getPaddingBottom());
                return insets;
            });
        }
    }

    private void setSortMode(String mode) {
        SharedPreferences sp = getSharedPreferences(PREF_MEMOS, MODE_PRIVATE);
        sp.edit().putString(KEY_SORT_MODE, mode).apply();
        updateSortUI();
        Toast.makeText(this, "排序方式已更新", Toast.LENGTH_SHORT).show();
    }

    private void updateSortUI() {
        SharedPreferences sp = getSharedPreferences(PREF_MEMOS, MODE_PRIVATE);
        String currentMode = getSortMode(sp);
        if (SORT_BY_UPDATED.equals(currentMode)) {
            btnSortByUpdated.setCompoundDrawablesWithIntrinsicBounds(0, 0, android.R.drawable.radiobutton_on_background, 0);
            btnSortByCreated.setCompoundDrawablesWithIntrinsicBounds(0, 0, android.R.drawable.radiobutton_off_background, 0);
        } else {
            btnSortByUpdated.setCompoundDrawablesWithIntrinsicBounds(0, 0, android.R.drawable.radiobutton_off_background, 0);
            btnSortByCreated.setCompoundDrawablesWithIntrinsicBounds(0, 0, android.R.drawable.radiobutton_on_background, 0);
        }
    }

    public static String getSortMode(SharedPreferences sp) {
        return sp.getString(KEY_SORT_MODE, SORT_BY_UPDATED);
    }

    private void onSetPassword() {
        final EditText input1 = new EditText(this);
        input1.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        new AlertDialog.Builder(this)
                .setTitle(R.string.settings_set_pwd)
                .setMessage(R.string.settings_pwd_new)
                .setView(input1)
                .setPositiveButton(R.string.ok, (d, w) -> {
                    String p1 = safeText(input1);
                    final EditText input2 = new EditText(this);
                    input2.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
                    new AlertDialog.Builder(this)
                            .setTitle(R.string.settings_set_pwd)
                            .setMessage(R.string.settings_pwd_new_confirm)
                            .setView(input2)
                            .setPositiveButton(R.string.ok, (d2, w2) -> {
                                String p2 = safeText(input2);
                                if (!p1.isEmpty() && p1.equals(p2)) {
                                    setGlobalPassword(p1);
                                    Toast.makeText(this, R.string.settings_pwd_set_success, Toast.LENGTH_SHORT).show();
                                }
                            })
                            .setNegativeButton(R.string.cancel, null)
                            .show();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void onChangePassword() {
        String current = getGlobalPassword();
        if (current.isEmpty()) { onSetPassword(); return; }
        final EditText inputOld = new EditText(this);
        inputOld.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        new AlertDialog.Builder(this)
                .setTitle(R.string.settings_change_pwd)
                .setMessage(R.string.settings_pwd_current)
                .setView(inputOld)
                .setPositiveButton(R.string.ok, (d, w) -> {
                    String old = safeText(inputOld);
                    if (!old.equals(current)) {
                        Toast.makeText(this, R.string.settings_pwd_incorrect, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    final EditText input1 = new EditText(this);
                    input1.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
                    new AlertDialog.Builder(this)
                            .setTitle(R.string.settings_change_pwd)
                            .setMessage(R.string.settings_pwd_new)
                            .setView(input1)
                            .setPositiveButton(R.string.ok, (d2, w2) -> {
                                String p1 = safeText(input1);
                                final EditText input2 = new EditText(this);
                                input2.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
                                new AlertDialog.Builder(this)
                                        .setTitle(R.string.settings_change_pwd)
                                        .setMessage(R.string.settings_pwd_new_confirm)
                                        .setView(input2)
                                        .setPositiveButton(R.string.ok, (d3, w3) -> {
                                            String p2 = safeText(input2);
                                            if (!p1.isEmpty() && p1.equals(p2)) {
                                                setGlobalPassword(p1);
                                                Toast.makeText(this, R.string.settings_pwd_change_success, Toast.LENGTH_SHORT).show();
                                            }
                                        })
                                        .setNegativeButton(R.string.cancel, null)
                                        .show();
                            })
                            .setNegativeButton(R.string.cancel, null)
                            .show();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    // removed unify option; default logic will use global password fallback when per-memo is empty

    private void setGlobalPassword(String pwd) {
        SharedPreferences sp = getSharedPreferences(PREF_LOCK, MODE_PRIVATE);
        sp.edit().putString(KEY_GLOBAL_PWD, pwd).apply();
    }

    private String getGlobalPassword() {
        SharedPreferences sp = getSharedPreferences(PREF_LOCK, MODE_PRIVATE);
        return sp.getString(KEY_GLOBAL_PWD, "");
    }

    private static String safeText(EditText et) {
        return et.getText() != null ? et.getText().toString() : "";
    }
}


