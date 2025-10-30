package com.rjgc.memo;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResult;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class FavoritesActivity extends AppCompatActivity {

    private static final String PREF_NAME = "memos_pref";
    private static final String KEY_MEMOS_JSON = "memos_json";

    private ListView listView;
    private ArrayAdapter<Memo> adapter;
    private final List<Memo> favorites = new ArrayList<>();
    private ActivityResultLauncher<Intent> editLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_favorites);

        listView = findViewById(R.id.listViewFavs);
        View back = findViewById(R.id.btnBackFav);
        if (back != null) back.setOnClickListener(v -> finish());

        adapter = new ArrayAdapter<Memo>(this, 0, favorites) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                View view = convertView;
                if (view == null) {
                    view = LayoutInflater.from(getContext()).inflate(R.layout.item_memo, parent, false);
                }
                TextView tvTitle = view.findViewById(R.id.tvTitle);
                TextView tvSummary = view.findViewById(R.id.tvSummary);
                Memo item = getItem(position);
                if (item != null) {
                    String content = item.text != null ? item.text : "";
                    String computedTitle;
                    String summary;
                    int nl = content.indexOf('\n');
                    String first = nl >= 0 ? content.substring(0, nl) : content;
                    String rest = nl >= 0 ? content.substring(nl + 1) : "";
                    computedTitle = (item.title != null && item.title.trim().length() > 0)
                            ? item.title.trim() : first.trim();
                    summary = rest.trim();
                    if (tvTitle != null) tvTitle.setText(computedTitle);
                    if (tvSummary != null) tvSummary.setText(summary);
                }
                return view;
            }
        };
        listView.setAdapter(adapter);

        listView.setOnItemClickListener((p, v, pos, id) -> launchEdit(pos));

        setupActivityResult();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadFavorites();
    }

    private void setupActivityResult() {
        editLauncher = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), (ActivityResult result) -> {
            if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                // Edits and favorite toggles are persisted by the editor caller; just refresh our list
                loadFavorites();
            }
        });
    }

    private void launchEdit(int position) {
        Memo target = favorites.get(position);
        Intent intent = new Intent(this, EditMemoActivity.class);
        intent.putExtra(EditMemoActivity.EXTRA_MODE, EditMemoActivity.MODE_EDIT);
        intent.putExtra(EditMemoActivity.EXTRA_POSITION, -1);
        intent.putExtra(EditMemoActivity.EXTRA_TEXT, target.text);
        intent.putExtra(EditMemoActivity.EXTRA_TITLE, target.title);
        intent.putExtra(EditMemoActivity.EXTRA_MEMO_KEY, String.valueOf(target.createdAt));
        editLauncher.launch(intent);
    }

    private void loadFavorites() {
        SharedPreferences sp = getSharedPreferences(PREF_NAME, MODE_PRIVATE);
        String json = sp.getString(KEY_MEMOS_JSON, "[]");
        try {
            JSONArray array = new JSONArray(json);
            favorites.clear();
            for (int i = 0; i < array.length(); i++) {
                Object elt = array.get(i);
                if (elt instanceof JSONObject) {
                    Memo m = Memo.fromJson((JSONObject) elt);
                    if (m.favorite) favorites.add(m);
                }
            }
            adapter.notifyDataSetChanged();
        } catch (JSONException e) {
            favorites.clear();
            adapter.notifyDataSetChanged();
        }
    }

    private static class Memo {
        String title;
        String text;
        boolean pinned;
        boolean favorite;
        long createdAt;

        static Memo fromJson(JSONObject obj) {
            Memo m = new Memo();
            m.text = obj.optString("text", "");
            m.title = obj.optString("title", null);
            if (m.title == null || m.title.trim().isEmpty()) {
                String src = m.text != null ? m.text : "";
                int nl = src.indexOf('\n');
                m.title = (nl >= 0 ? src.substring(0, nl) : src).trim();
            }
            m.pinned = obj.optBoolean("pinned", false);
            m.favorite = obj.optBoolean("favorite", false);
            m.createdAt = obj.optLong("createdAt", System.currentTimeMillis());
            return m;
        }
    }
}


