package com.rjgc.memo;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AlertDialog;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import android.os.Handler;
import android.os.Looper;
import android.content.SharedPreferences;
import android.widget.TextView;

public class EditMemoActivity extends AppCompatActivity {

	public static final String EXTRA_MODE = "mode";
	public static final String EXTRA_POSITION = "position";
	public static final String EXTRA_TEXT = "text";
    public static final String EXTRA_TITLE = "title";
    public static final String EXTRA_MEMO_KEY = "memo_key";
    public static final String EXTRA_SESSION_UNLOCKED = "session_unlocked";

	public static final int MODE_CREATE = 0;
	public static final int MODE_EDIT = 1;

	public static final String RESULT_TEXT = "result_text";
	public static final String RESULT_TITLE = "result_title";
	public static final String RESULT_POSITION = "result_position";
    public static final String RESULT_ACTION = "result_action";
    public static final String RESULT_MEMO_KEY = "result_memo_key";
    public static final String RESULT_FAVORITE = "result_favorite";
    public static final String RESULT_LOCKED = "result_locked";
    public static final String ACTION_DELETE = "delete";
    public static final String ACTION_TOGGLE_FAVORITE = "toggle_favorite";
    public static final String ACTION_LOCK_STATE_CHANGED = "lock_state_changed";

    private EditText etContent;
    private EditText etTitle;
    private TextView tvCount;
    private TextView actionLeft;
    private TextView actionRight;
    private TextView btnShare;
    private TextView btnFavorite;
    private TextView btnDelete;
    private TextView btnLock;
    private TextView tvShareLabel;
    private TextView tvFavoriteLabel;
    private TextView tvDeleteLabel;
    private TextView tvLockLabel;
    private View shareContainer;
    private View favoriteContainer;
    private View deleteContainer;
    private View lockContainer;
    private boolean currentFavorite = false;
    private boolean desiredFavorite = false;
    private boolean desiredLocked = false;
	private int mode = MODE_CREATE;
	private int position = -1;
	private String memoKey = "new";
    private boolean sessionUnlocked = false;
	private String initialText = "";
	private String initialTitle = "";
	private boolean hasChanges = false;
	private final Handler handler = new Handler(Looper.getMainLooper());
	private final Runnable autosaveRunnable = this::autosaveDraft;
	private static final long AUTOSAVE_DELAY_MS = 500;
	private static final String DRAFT_SP = "memos_draft";

	@Override
	protected void onCreate(Bundle savedInstanceState) {
		super.onCreate(savedInstanceState);
		EdgeToEdge.enable(this);
        setContentView(R.layout.activity_edit_memo);
        
        // 为顶部栏设置状态栏padding
        View topBar = findViewById(R.id.topBar);
        if (topBar != null) {
            ViewCompat.setOnApplyWindowInsetsListener(topBar, (v, insets) -> {
                Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                v.setPadding(v.getPaddingLeft(), systemBars.top, v.getPaddingRight(), v.getPaddingBottom());
                return insets;
            });
        }
        
        // 为根视图设置底部padding（处理键盘）
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.rootEdit), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            Insets imeInsets = insets.getInsets(WindowInsetsCompat.Type.ime());
            int bottomInset = Math.max(systemBars.bottom, imeInsets.bottom);
            v.setPadding(systemBars.left, 0, systemBars.right, bottomInset);
            return insets;
        });

		etContent = findViewById(R.id.etMemoContent);
		etTitle = findViewById(R.id.etMemoTitle);
        tvCount = findViewById(R.id.tvCenter);
        actionLeft = findViewById(R.id.actionLeft);
        actionRight = findViewById(R.id.actionRight);
        btnShare = findViewById(R.id.btnShare);
        btnFavorite = findViewById(R.id.btnFavorite);
        btnDelete = findViewById(R.id.btnDelete);
        btnLock = findViewById(R.id.btnLock);
        tvShareLabel = findViewById(R.id.tvShareLabel);
        tvFavoriteLabel = findViewById(R.id.tvFavoriteLabel);
        tvDeleteLabel = findViewById(R.id.tvDeleteLabel);
        tvLockLabel = findViewById(R.id.tvLockLabel);

		Intent intent = getIntent();
		mode = intent.getIntExtra(EXTRA_MODE, MODE_CREATE);
		position = intent.getIntExtra(EXTRA_POSITION, -1);
		String text = intent.getStringExtra(EXTRA_TEXT);
		String title = intent.getStringExtra(EXTRA_TITLE);
		memoKey = intent.getStringExtra(EXTRA_MEMO_KEY);
        sessionUnlocked = intent.getBooleanExtra(EXTRA_SESSION_UNLOCKED, false);
		if (TextUtils.isEmpty(memoKey)) memoKey = "new";

		String[] draft = loadDraft();
		if (!TextUtils.isEmpty(draft[0]) || !TextUtils.isEmpty(draft[1])) {
			initialTitle = draft[0];
			initialText = draft[1];
		} else if (!TextUtils.isEmpty(text) || !TextUtils.isEmpty(title)) {
			initialTitle = title != null ? title : "";
			initialText = text;
		} else {
			initialTitle = "";
			initialText = "";
		}
		etTitle.setText(initialTitle);
		etContent.setText(initialText);
		etContent.setSelection(etContent.getText().length());
		updateCount();

		etContent.addTextChangedListener(new android.text.TextWatcher() {
			@Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
			@Override public void onTextChanged(CharSequence s, int start, int before, int count) {
				updateCount();
				hasChanges = !TextUtils.equals(initialText, s) || titleChanged();
				scheduleAutosave();
                updateLeftActionSymbol();
			}
			@Override public void afterTextChanged(android.text.Editable s) {}
		});

		etTitle.addTextChangedListener(new android.text.TextWatcher() {
			@Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
			@Override public void onTextChanged(CharSequence s, int start, int before, int count) {
				hasChanges = titleChanged() || !TextUtils.equals(initialText, etContent.getText());
				scheduleAutosave();
				updateLeftActionSymbol();
			}
			@Override public void afterTextChanged(android.text.Editable s) {}
		});

        setTitle(mode == MODE_EDIT ? R.string.edit_memo : R.string.add_memo);

        if (actionRight != null) {
            actionRight.setText(getString(R.string.symbol_check));
            actionRight.setContentDescription(getString(R.string.cd_save));
            actionRight.setOnClickListener(v -> onSave());
        }
        if (actionLeft != null) {
            updateLeftActionSymbol();
            actionLeft.setOnClickListener(v -> tryFinish());
        }
        
        // 获取底部操作容器
        ViewGroup bottomBar = findViewById(R.id.bottomBar);
        if (bottomBar != null && bottomBar.getChildCount() >= 4) {
            shareContainer = bottomBar.getChildAt(0);
            favoriteContainer = bottomBar.getChildAt(1);
            deleteContainer = bottomBar.getChildAt(2);
            lockContainer = bottomBar.getChildAt(3);
        }
        
        // 设置底部工具栏点击事件
        if (shareContainer != null) {
            shareContainer.setOnClickListener(v -> shareContent());
        }
        if (favoriteContainer != null) {
            favoriteContainer.setOnClickListener(v -> onToggleFavorite());
        }
        if (deleteContainer != null) {
            deleteContainer.setOnClickListener(v -> confirmDelete());
        }
        if (lockContainer != null) {
            lockContainer.setOnClickListener(v -> toggleLock());
        }
        
        loadCurrentFavorite();
        desiredFavorite = currentFavorite;
        applyLockState();
        updateBottomIcons();
        updateBottomLabels();
	}

	private void onSave() {
		String content = etContent.getText() != null ? etContent.getText().toString().trim() : "";
		String editedTitle = etTitle.getText() != null ? etTitle.getText().toString().trim() : "";
		if (content.isEmpty()) {
			Toast.makeText(this, R.string.input_hint, Toast.LENGTH_SHORT).show();
			return;
		}
		String finalTitle = editedTitle.isEmpty() ? deriveTitle(content) : editedTitle;
        Intent data = new Intent();
		data.putExtra(RESULT_TEXT, content);
		data.putExtra(RESULT_TITLE, finalTitle);
		data.putExtra(RESULT_POSITION, position);
        data.putExtra(RESULT_MEMO_KEY, memoKey);
        data.putExtra(RESULT_FAVORITE, desiredFavorite);
        data.putExtra(RESULT_LOCKED, (mode == MODE_EDIT) ? isLocked() : desiredLocked);
		setResult(RESULT_OK, data);
		clearDraft();
		finish();
	}

	private void tryFinish() {
		String current = etContent.getText() != null ? etContent.getText().toString() : "";
		boolean changed = !TextUtils.equals(initialText, current);
		if (!changed) { finish(); return; }
		new AlertDialog.Builder(this)
				.setTitle(R.string.unsaved_title)
				.setMessage(R.string.unsaved_message)
				.setPositiveButton(R.string.discard, (d, w) -> finish())
				.setNegativeButton(R.string.keep_editing, null)
				.show();
	}

	@Override
	public void onBackPressed() {
		tryFinish();
	}

	private void updateCount() {
		int len = etContent.getText() != null ? etContent.getText().length() : 0;
        updateTopStatus(len);
	}

	private void scheduleAutosave() {
		handler.removeCallbacks(autosaveRunnable);
		handler.postDelayed(autosaveRunnable, AUTOSAVE_DELAY_MS);
	}

	private void autosaveDraft() {
		SharedPreferences sp = getSharedPreferences(DRAFT_SP, MODE_PRIVATE);
		String content = etContent.getText() != null ? etContent.getText().toString() : "";
		String title = etTitle.getText() != null ? etTitle.getText().toString() : "";
		sp.edit()
			.putString(buildDraftKey("title"), title)
			.putString(buildDraftKey("body"), content)
			.apply();
	}

	private String[] loadDraft() {
		SharedPreferences sp = getSharedPreferences(DRAFT_SP, MODE_PRIVATE);
		String t = sp.getString(buildDraftKey("title"), "");
		String b = sp.getString(buildDraftKey("body"), "");
		return new String[]{ t, b };
	}

	private void clearDraft() {
		SharedPreferences sp = getSharedPreferences(DRAFT_SP, MODE_PRIVATE);
		sp.edit().remove(buildDraftKey("title")).remove(buildDraftKey("body")).apply();
	}

	private String buildDraftKey(String part) {
		return ((mode == MODE_EDIT) ? "edit_" : "create_") + memoKey + "_" + part;
	}

	private boolean titleChanged() {
		CharSequence now = etTitle.getText();
		return !TextUtils.equals(initialTitle, now);
	}

	private static String deriveTitle(String body) {
		String src = body != null ? body.trim() : "";
		if (src.isEmpty()) return "";
		int nl = src.indexOf('\n');
		String firstLine = nl >= 0 ? src.substring(0, nl).trim() : src;
		if (firstLine.length() <= 20) return firstLine;
		return firstLine.substring(0, 20);
	}

    private void updateLeftActionSymbol() {
        if (actionLeft == null) return;
        if (hasChanges) {
            actionLeft.setText(getString(R.string.symbol_close));
            actionLeft.setContentDescription(getString(R.string.cd_close));
        } else {
            actionLeft.setText(getString(R.string.symbol_back));
            actionLeft.setContentDescription(getString(R.string.cd_back));
        }
    }

    private void shareContent() {
        String content = etContent.getText() != null ? etContent.getText().toString() : "";
        String title = etTitle.getText() != null ? etTitle.getText().toString() : "";
        if (content.isEmpty() && title.isEmpty()) {
            Toast.makeText(this, R.string.input_hint, Toast.LENGTH_SHORT).show();
            return;
        }
        Intent sendIntent = new Intent(Intent.ACTION_SEND);
        sendIntent.setType("text/plain");
        String text = title.isEmpty() ? content : (title + "\n" + content);
        sendIntent.putExtra(Intent.EXTRA_TEXT, text);
        startActivity(Intent.createChooser(sendIntent, getString(R.string.share_title)));
    }

    private void onToggleFavorite() {
        // Toggle locally; persist only for existing memo
        desiredFavorite = !desiredFavorite;
        if (mode == MODE_EDIT) {
            persistFavorite(desiredFavorite);
        }
        updateBottomIcons();

        // Also notify caller to refresh
        Intent data = new Intent();
        data.putExtra(RESULT_ACTION, ACTION_TOGGLE_FAVORITE);
        data.putExtra(RESULT_POSITION, position);
        data.putExtra(RESULT_MEMO_KEY, memoKey);
        data.putExtra(RESULT_FAVORITE, desiredFavorite);
        setResult(RESULT_OK, data);
        updateBottomLabels();
    }

    private void confirmDelete() {
        new AlertDialog.Builder(this)
            .setTitle(R.string.delete_confirm_title)
            .setMessage(R.string.delete_confirm_msg)
            .setPositiveButton(R.string.ok, (d, w) -> {
                Intent data = new Intent();
                data.putExtra(RESULT_ACTION, ACTION_DELETE);
                data.putExtra(RESULT_POSITION, position);
                data.putExtra(RESULT_MEMO_KEY, memoKey);
                setResult(RESULT_OK, data);
                clearDraft();
                finish();
            })
            .setNegativeButton(R.string.cancel, null)
            .show();
    }

    private void toggleLock() {
        // 如果没有设置全局密码，弹出设置密码对话框
        if (!hasPassword()) {
            promptSetPassword();
            return;
        }
        
        // 已经有密码，直接切换加密状态
        if (mode == MODE_CREATE) {
            // 创建模式：切换期望加密状态
            desiredLocked = !desiredLocked;
            applyLockState();
            updateBottomLabels();
            updateTopStatus(etContent.getText() != null ? etContent.getText().length() : 0);
        } else {
            // 编辑模式：切换实际加密状态
            boolean locked = isLocked();
            if (locked) {
                // 解锁
                onUnlockSuccess();
            } else {
                // 加密
                setLocked(true);
                applyLockState();
                notifyLockStateChanged();
            }
        }
    }

    private void applyLockState() {
        boolean locked = isLocked();
        boolean showLocked = (mode == MODE_EDIT) ? locked : desiredLocked;
        if (btnLock != null) {
            btnLock.setText(showLocked ? "🗝" : "🔐");
        }
        // 已锁的备忘录仍可直接编辑，不改变可编辑性
        etContent.setEnabled(true);
        etTitle.setEnabled(true);
        updateTopStatus(etContent.getText() != null ? etContent.getText().length() : 0);
    }

    private boolean isLocked() {
        SharedPreferences sp = getSharedPreferences("memo_lock", MODE_PRIVATE);
        return sp.getBoolean(lockKey("locked"), false);
    }

    private void setLocked(boolean value) {
        SharedPreferences sp = getSharedPreferences("memo_lock", MODE_PRIVATE);
        sp.edit().putBoolean(lockKey("locked"), value).apply();
    }

    private String lockKey(String suffix) {
        return "lock_" + (memoKey != null ? memoKey : "new") + "_" + suffix;
    }

    private boolean hasPassword() {
        SharedPreferences sp = getSharedPreferences("memo_lock", MODE_PRIVATE);
        String global = sp.getString("global_lock_pwd", "");
        return !TextUtils.isEmpty(global);
    }

    private void setPassword(String pwd) {
        SharedPreferences sp = getSharedPreferences("memo_lock", MODE_PRIVATE);
        sp.edit().putString("global_lock_pwd", pwd).apply();
    }

    private String getPassword() {
        SharedPreferences sp = getSharedPreferences("memo_lock", MODE_PRIVATE);
        return sp.getString("global_lock_pwd", "");
    }

    private interface PwdCallback { void onOk(); }

    private void promptSetPassword() {
        final EditText input1 = new EditText(this);
        input1.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        new AlertDialog.Builder(this)
            .setTitle(R.string.settings_set_pwd)
            .setMessage("设置全局加密密码")
            .setView(input1)
            .setPositiveButton(R.string.ok, (d, w) -> {
                String p1 = input1.getText() != null ? input1.getText().toString() : "";
                if (TextUtils.isEmpty(p1)) {
                    Toast.makeText(this, "密码不能为空", Toast.LENGTH_SHORT).show();
                    return;
                }
                final EditText input2 = new EditText(this);
                input2.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
                new AlertDialog.Builder(this)
                    .setTitle(R.string.settings_set_pwd)
                    .setMessage(R.string.settings_pwd_new_confirm)
                    .setView(input2)
                    .setPositiveButton(R.string.ok, (d2, w2) -> {
                        String p2 = input2.getText() != null ? input2.getText().toString() : "";
                        if (TextUtils.equals(p1, p2) && !TextUtils.isEmpty(p2)) {
                            // 设置全局密码
                            setPassword(p2);
                            Toast.makeText(this, R.string.settings_pwd_set_success, Toast.LENGTH_SHORT).show();
                            
                            // 自动加密当前备忘录
                            if (mode == MODE_EDIT) {
                                setLocked(true);
                                applyLockState();
                                notifyLockStateChanged();
                            } else {
                                desiredLocked = true;
                                applyLockState();
                                updateBottomLabels();
                                updateTopStatus(etContent.getText() != null ? etContent.getText().length() : 0);
                            }
                        } else {
                            Toast.makeText(this, "两次密码不一致", Toast.LENGTH_SHORT).show();
                        }
                    })
                    .setNegativeButton(R.string.cancel, null)
                    .show();
            })
            .setNegativeButton(R.string.cancel, null)
            .show();
    }

    private void promptEnterPassword(PwdCallback cb) {
        final EditText input = new EditText(this);
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        new AlertDialog.Builder(this)
            .setTitle(R.string.action_unlock)
            .setMessage(R.string.lock_enter_pwd)
            .setView(input)
            .setPositiveButton(R.string.ok, (d, w) -> {
                String p = input.getText() != null ? input.getText().toString() : "";
                if (TextUtils.equals(p, getPassword())) {
                    cb.onOk();
                } else {
                    Toast.makeText(this, R.string.lock_wrong_pwd, Toast.LENGTH_SHORT).show();
                }
            })
            .setNegativeButton(R.string.cancel, null)
            .show();
    }

    private void onUnlockSuccess() {
        setLocked(false);
        applyLockState();
        notifyLockStateChanged();
        updateBottomLabels();
    }

    private void notifyLockStateChanged() {
        Intent data = new Intent();
        data.putExtra(RESULT_ACTION, ACTION_LOCK_STATE_CHANGED);
        data.putExtra(RESULT_MEMO_KEY, memoKey);
        setResult(RESULT_OK, data);
    }

    private void updateBottomIcons() {
        if (btnFavorite != null) {
            btnFavorite.setText(desiredFavorite ? "★" : "☆");
        }
        if (btnShare != null && btnShare.getText().length() == 0) {
            btnShare.setText("📤");
        }
        if (btnDelete != null && btnDelete.getText().length() == 0) {
            btnDelete.setText("🗑");
        }
        // Lock icon handled in applyLockState
        updateTopStatus(etContent.getText() != null ? etContent.getText().length() : 0);
    }

    private void updateBottomLabels() {
        if (tvShareLabel != null) tvShareLabel.setText(getString(R.string.action_share));
        if (tvDeleteLabel != null) tvDeleteLabel.setText(getString(R.string.action_delete));
        if (tvFavoriteLabel != null) tvFavoriteLabel.setText(desiredFavorite ? getString(R.string.fav_remove) : getString(R.string.fav_add));
        boolean showLocked = (mode == MODE_EDIT) ? isLocked() : desiredLocked;
        if (tvLockLabel != null) tvLockLabel.setText(showLocked ? getString(R.string.action_unlock) : getString(R.string.action_lock));
    }

    private void loadCurrentFavorite() {
        if (TextUtils.isEmpty(memoKey)) { currentFavorite = false; return; }
        SharedPreferences sp = getSharedPreferences("memos_pref", MODE_PRIVATE);
        String json = sp.getString("memos_json", "[]");
        try {
            org.json.JSONArray arr = new org.json.JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                Object o = arr.get(i);
                if (o instanceof org.json.JSONObject) {
                    org.json.JSONObject obj = (org.json.JSONObject) o;
                    long createdAt = obj.optLong("createdAt", -1);
                    if (String.valueOf(createdAt).equals(memoKey)) {
                        currentFavorite = obj.optBoolean("favorite", false);
                        desiredFavorite = currentFavorite;
                        updateTopStatus(etContent.getText() != null ? etContent.getText().length() : 0);
                        return;
                    }
                }
            }
        } catch (org.json.JSONException ignored) {}
        currentFavorite = false;
    }

    private void persistFavorite(boolean value) {
        if (TextUtils.isEmpty(memoKey)) return;
        SharedPreferences sp = getSharedPreferences("memos_pref", MODE_PRIVATE);
        String json = sp.getString("memos_json", "[]");
        try {
            org.json.JSONArray arr = new org.json.JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                Object o = arr.get(i);
                if (o instanceof org.json.JSONObject) {
                    org.json.JSONObject obj = (org.json.JSONObject) o;
                    long createdAt = obj.optLong("createdAt", -1);
                    if (String.valueOf(createdAt).equals(memoKey)) {
                        obj.put("favorite", value);
                        sp.edit().putString("memos_json", arr.toString()).apply();
                        updateTopStatus(etContent.getText() != null ? etContent.getText().length() : 0);
                        return;
                    }
                }
            }
        } catch (org.json.JSONException ignored) {}
    }

    private void updateTopStatus(int contentLength) {
        if (tvCount == null) return;
        String fav = desiredFavorite ? "★" : "☆";
        boolean showLocked = (mode == MODE_EDIT) ? isLocked() : desiredLocked;
        String text;
        if (showLocked) {
            String lock = "🔐";
            try {
                text = fav + "  " + lock + "  " + getString(R.string.char_count, contentLength);
            } catch (Exception ignored) {
                text = fav + "  " + lock + "  " + contentLength;
            }
        } else {
            try {
                text = fav + "  " + getString(R.string.char_count, contentLength);
            } catch (Exception ignored) {
                text = fav + "  " + contentLength;
            }
        }
        tvCount.setText(text);
    }
}


