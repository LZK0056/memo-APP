package com.rjgc.memo;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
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

	public static final int MODE_CREATE = 0;
	public static final int MODE_EDIT = 1;

	public static final String RESULT_TEXT = "result_text";
	public static final String RESULT_TITLE = "result_title";
	public static final String RESULT_POSITION = "result_position";
    public static final String RESULT_ACTION = "result_action";
    public static final String ACTION_DELETE = "delete";
    public static final String ACTION_TOGGLE_PIN = "toggle_pin";

    private EditText etContent;
    private EditText etTitle;
    private TextView tvCount;
    private TextView actionLeft;
    private TextView actionRight;
    private TextView btnShare;
    private TextView btnFavorite;
    private TextView btnDelete;
    private TextView btnLock;
	private int mode = MODE_CREATE;
	private int position = -1;
	private String memoKey = "new";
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
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.rootEdit), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            Insets imeInsets = insets.getInsets(WindowInsetsCompat.Type.ime());
            int bottomInset = Math.max(systemBars.bottom, imeInsets.bottom);
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, bottomInset);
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

		Intent intent = getIntent();
		mode = intent.getIntExtra(EXTRA_MODE, MODE_CREATE);
		position = intent.getIntExtra(EXTRA_POSITION, -1);
		String text = intent.getStringExtra(EXTRA_TEXT);
		String title = intent.getStringExtra(EXTRA_TITLE);
		memoKey = intent.getStringExtra(EXTRA_MEMO_KEY);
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
		if (tvCount != null) {
			try {
				tvCount.setText(getString(R.string.char_count, len));
			} catch (Exception ignored) {
				tvCount.setText(String.valueOf(len));
			}
		}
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

        if (btnShare != null) {
            btnShare.setOnClickListener(v -> shareContent());
        }
        if (btnFavorite != null) {
            btnFavorite.setOnClickListener(v -> onToggleFavorite());
        }
        if (btnDelete != null) {
            btnDelete.setOnClickListener(v -> confirmDelete());
        }
        if (btnLock != null) {
            btnLock.setOnClickListener(v -> toggleLock());
        }

        applyLockState();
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
        if (mode != MODE_EDIT) {
            Toast.makeText(this, R.string.toast_cannot_favorite_in_create, Toast.LENGTH_SHORT).show();
            return;
        }
        Intent data = new Intent();
        data.putExtra(RESULT_ACTION, ACTION_TOGGLE_PIN);
        data.putExtra(RESULT_POSITION, position);
        setResult(RESULT_OK, data);
        finish();
    }

    private void confirmDelete() {
        new AlertDialog.Builder(this)
            .setTitle(R.string.delete_confirm_title)
            .setMessage(R.string.delete_confirm_msg)
            .setPositiveButton(R.string.ok, (d, w) -> {
                Intent data = new Intent();
                data.putExtra(RESULT_ACTION, ACTION_DELETE);
                data.putExtra(RESULT_POSITION, position);
                setResult(RESULT_OK, data);
                clearDraft();
                finish();
            })
            .setNegativeButton(R.string.cancel, null)
            .show();
    }

    private void toggleLock() {
        boolean locked = isLocked();
        setLocked(!locked);
        applyLockState();
    }

    private void applyLockState() {
        boolean locked = isLocked();
        if (btnLock != null) {
            btnLock.setText(locked ? R.string.action_unlock : R.string.action_lock);
        }
        etContent.setEnabled(!locked);
        etTitle.setEnabled(!locked);
    }

    private boolean isLocked() {
        SharedPreferences sp = getSharedPreferences("memo_lock", MODE_PRIVATE);
        return sp.getBoolean(lockKey(), false);
    }

    private void setLocked(boolean value) {
        SharedPreferences sp = getSharedPreferences("memo_lock", MODE_PRIVATE);
        sp.edit().putBoolean(lockKey(), value).apply();
    }

    private String lockKey() {
        return "lock_" + (memoKey != null ? memoKey : "new");
    }
}


