package com.rjgc.memo;

import android.os.Bundle;
import android.content.SharedPreferences;
import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResult;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AlertDialog;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.color.MaterialColors;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity {

	private static final String PREF_NAME = "memos_pref";
	private static final String KEY_MEMOS_JSON = "memos_json";

    private ListView listView;
    private EditText etSearch;
    private FloatingActionButton fabAdd;
    private ArrayAdapter<Memo> adapter;
    private final List<Memo> allMemos = new ArrayList<>();
    private final List<Memo> visibleMemos = new ArrayList<>();
    private ActivityResultLauncher<Intent> editLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        listView = findViewById(R.id.listViewMemos);
        etSearch = findViewById(R.id.etSearch);
        fabAdd = findViewById(R.id.fabAdd);

        setupActivityResult();
        setupList();
        loadMemos();

        fabAdd.setOnClickListener(v -> launchCreate());

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                refreshVisible();
            }

            @Override
            public void afterTextChanged(Editable s) { }
        });
    }

    private void setupList() {
        adapter = new ArrayAdapter<Memo>(this, 0, visibleMemos) {
			@Override
			public View getView(int position, View convertView, ViewGroup parent) {
				View view = convertView;
				if (view == null) {
					view = LayoutInflater.from(getContext()).inflate(R.layout.item_memo, parent, false);
				}
                TextView tv = view.findViewById(R.id.tvMemoText);
                Memo item = getItem(position);
                if (item != null) {
                    String prefix = item.pinned ? "\uD83D\uDCCC " : ""; // 📌
                    tv.setText(prefix + item.text);
                    MaterialCardView card = view.findViewById(R.id.card);
                    if (card != null) {
                        int primary = MaterialColors.getColor(card, com.google.android.material.R.attr.colorPrimary);
                        int outline = MaterialColors.getColor(card, com.google.android.material.R.attr.colorOutline);
                        float density = card.getResources().getDisplayMetrics().density;
                        if (item.pinned) {
                            card.setStrokeWidth((int)(2 * density));
                            card.setStrokeColor(primary);
                            card.setCardElevation(4 * density);
                        } else {
                            card.setStrokeWidth(0);
                            card.setStrokeColor(outline);
                            card.setCardElevation(2 * density);
                        }
                    }
                }
				return view;
			}
		};
		listView.setAdapter(adapter);

        listView.setOnItemClickListener((parent, view, position, id) -> launchEdit(position));
        listView.setOnItemLongClickListener((parent, view, position, id) -> {
            showItemMenu(position);
            return true;
        });
	}

    private void launchCreate() {
        Intent intent = new Intent(this, EditMemoActivity.class);
        intent.putExtra(EditMemoActivity.EXTRA_MODE, EditMemoActivity.MODE_CREATE);
        intent.putExtra(EditMemoActivity.EXTRA_MEMO_KEY, "new");
        editLauncher.launch(intent);
    }

    private void launchEdit(int position) {
        Memo target = visibleMemos.get(position);
        Intent intent = new Intent(this, EditMemoActivity.class);
        intent.putExtra(EditMemoActivity.EXTRA_MODE, EditMemoActivity.MODE_EDIT);
        intent.putExtra(EditMemoActivity.EXTRA_POSITION, position);
        intent.putExtra(EditMemoActivity.EXTRA_TEXT, target.text);
        intent.putExtra(EditMemoActivity.EXTRA_MEMO_KEY, String.valueOf(target.createdAt));
        editLauncher.launch(intent);
    }

    private void setupActivityResult() {
        editLauncher = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), (ActivityResult result) -> {
            if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                Intent data = result.getData();
                String text = data.getStringExtra(EditMemoActivity.RESULT_TEXT);
                int position = data.getIntExtra(EditMemoActivity.RESULT_POSITION, -1);
                if (text != null) {
                    if (position >= 0 && position < visibleMemos.size()) {
                        // 编辑：更新实际对象
                        Memo target = visibleMemos.get(position);
                        target.text = text;
                    } else {
                        // 新建
                        allMemos.add(Memo.create(text));
                    }
                    saveMemos();
                    refreshVisible();
                }
            }
        });
    }

    private void confirmDelete(int position) {
		new AlertDialog.Builder(this)
				.setTitle(R.string.delete_confirm_title)
				.setMessage(R.string.delete_confirm_msg)
				.setPositiveButton(R.string.ok, (dialog, which) -> {
                    Memo toRemove = visibleMemos.get(position);
                    allMemos.remove(toRemove);
                    saveMemos();
                    refreshVisible();
				})
				.setNegativeButton(R.string.cancel, null)
				.show();
	}

    private void showItemMenu(int position) {
        Memo item = visibleMemos.get(position);
        String[] actions = item.pinned
                ? new String[]{ getString(R.string.menu_edit), getString(R.string.unpin), getString(R.string.menu_delete) }
                : new String[]{ getString(R.string.menu_edit), getString(R.string.pin), getString(R.string.menu_delete) };
        new AlertDialog.Builder(this)
                .setItems(actions, (dialog, which) -> {
                    String action = actions[which];
                    if (action.equals(getString(R.string.menu_edit))) {
                        launchEdit(position);
                    } else if (action.equals(getString(R.string.pin))) {
                        item.pinned = true;
                        saveMemos();
                        refreshVisible();
                    } else if (action.equals(getString(R.string.unpin))) {
                        item.pinned = false;
                        saveMemos();
                        refreshVisible();
                    } else if (action.equals(getString(R.string.menu_delete))) {
                        confirmDelete(position);
                    }
                })
                .show();
    }

    private void loadMemos() {
        SharedPreferences sp = getSharedPreferences(PREF_NAME, MODE_PRIVATE);
        String json = sp.getString(KEY_MEMOS_JSON, "[]");
        try {
            JSONArray array = new JSONArray(json);
            allMemos.clear();
            for (int i = 0; i < array.length(); i++) {
                Object elt = array.get(i);
                if (elt instanceof JSONObject) {
                    allMemos.add(Memo.fromJson((JSONObject) elt));
                } else {
                    // 兼容旧版本纯字符串
                    String text = array.optString(i, "");
                    allMemos.add(Memo.create(text));
                }
            }
        } catch (JSONException e) {
            allMemos.clear();
        }
        refreshVisible();
    }

    private void saveMemos() {
        JSONArray array = new JSONArray();
        for (Memo memo : allMemos) {
            array.put(memo.toJson());
        }
        SharedPreferences sp = getSharedPreferences(PREF_NAME, MODE_PRIVATE);
        sp.edit().putString(KEY_MEMOS_JSON, array.toString()).apply();
    }

    private void refreshVisible() {
        String q = etSearch.getText() != null ? etSearch.getText().toString().trim().toLowerCase() : "";
        visibleMemos.clear();
        for (Memo m : allMemos) {
            if (q.isEmpty() || (m.text != null && m.text.toLowerCase().contains(q))) {
                visibleMemos.add(m);
            }
        }
        // 置顶优先显示
        visibleMemos.sort((a, b) -> {
            if (a.pinned == b.pinned) return 0;
            return a.pinned ? -1 : 1;
        });
        adapter.notifyDataSetChanged();
    }

    private static class Memo {
        String text;
        boolean pinned;
        long createdAt;

        static Memo create(String text) {
            Memo m = new Memo();
            m.text = text;
            m.pinned = false;
            m.createdAt = System.currentTimeMillis();
            return m;
        }

        static Memo fromJson(JSONObject obj) {
            Memo m = new Memo();
            m.text = obj.optString("text", "");
            m.pinned = obj.optBoolean("pinned", false);
            m.createdAt = obj.optLong("createdAt", System.currentTimeMillis());
            return m;
        }

        JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("text", text);
                o.put("pinned", pinned);
                o.put("createdAt", createdAt);
            } catch (JSONException ignored) { }
            return o;
        }
    }
}