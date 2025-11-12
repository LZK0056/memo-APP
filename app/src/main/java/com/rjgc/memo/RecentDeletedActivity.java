package com.rjgc.memo;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.color.MaterialColors;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class RecentDeletedActivity extends AppCompatActivity {

    private ListView listView;
    private TextView tvEmpty;
    private ArrayAdapter<TrashMemo> adapter;
    private final List<TrashMemo> trashMemos = new ArrayList<>();
    private final SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_recent_deleted);

        listView = findViewById(R.id.listViewRecent);
        tvEmpty = findViewById(R.id.tvEmptyRecent);
        View btnBack = findViewById(R.id.btnBackRecent);
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> finish());
            btnBack.setContentDescription(getString(R.string.back_button_description));
        }

        View topBar = findViewById(R.id.topBarRecent);
        if (topBar != null) {
            ViewCompat.setOnApplyWindowInsetsListener(topBar, (view, insets) -> {
                Insets sb = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                view.setPadding(view.getPaddingLeft(), sb.top, view.getPaddingRight(), view.getPaddingBottom());
                return insets;
            });
        }

        adapter = new ArrayAdapter<TrashMemo>(this, 0, trashMemos) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                View view = convertView;
                if (view == null) {
                    view = LayoutInflater.from(getContext()).inflate(R.layout.item_memo, parent, false);
                }
                TextView tvTitle = view.findViewById(R.id.tvTitle);
                TextView tvSummary = view.findViewById(R.id.tvSummary);
                TextView tvTime = view.findViewById(R.id.tvTime);
                TrashMemo item = getItem(position);
                if (item != null) {
                    StringBuilder status = new StringBuilder();
                    if (item.favorite) status.append("★ ");
                    if (item.locked) status.append("🔐 ");
                    if (item.pinned) status.append("\uD83D\uDCCC ");
                    if (tvTitle != null) {
                        tvTitle.setText(status.toString() + item.title);
                    }
                    if (tvSummary != null) {
                        if (item.locked) {
                            tvSummary.setText("");
                            tvSummary.setVisibility(View.GONE);
                        } else {
                            tvSummary.setText(item.summary);
                            tvSummary.setVisibility(View.VISIBLE);
                        }
                    }
                    if (tvTime != null) {
                        tvTime.setText(getString(R.string.recent_deleted_title) + " · " + sdf.format(new Date(item.deletedAt)));
                    }
                    MaterialCardView card = view.findViewById(R.id.card);
                    if (card != null) {
                        int primary = MaterialColors.getColor(card, com.google.android.material.R.attr.colorPrimary);
                        int outline = MaterialColors.getColor(card, com.google.android.material.R.attr.colorOutline);
                        float density = card.getResources().getDisplayMetrics().density;
                        if (item.pinned) {
                            card.setStrokeWidth((int) (2 * density));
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

        listView.setOnItemClickListener((parent, view, position, id) -> showActions(position));
        listView.setOnItemLongClickListener((parent, view, position, id) -> {
            showActions(position);
            return true;
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadTrash();
    }

    private void loadTrash() {
        TrashManager.purgeOld(this);
        JSONArray array = TrashManager.getTrashArray(this);
        trashMemos.clear();
        for (int i = 0; i < array.length(); i++) {
            Object elt = array.opt(i);
            if (elt instanceof JSONObject) {
                TrashMemo memo = TrashMemo.fromJson(this, (JSONObject) elt);
                if (memo != null) {
                    trashMemos.add(memo);
                }
            }
        }
        trashMemos.sort((a, b) -> Long.compare(b.deletedAt, a.deletedAt));
        updateEmptyState();
        adapter.notifyDataSetChanged();
    }

    private void updateEmptyState() {
        boolean empty = trashMemos.isEmpty();
        tvEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        listView.setVisibility(empty ? View.GONE : View.VISIBLE);
    }

    private void showActions(int position) {
        TrashMemo memo = trashMemos.get(position);
        String[] actions = new String[]{
                getString(R.string.recent_deleted_restore),
                getString(R.string.recent_deleted_delete_forever)
        };
        new AlertDialog.Builder(this)
                .setTitle(memo.title.isEmpty() ? getString(R.string.recent_deleted_title) : memo.title)
                .setItems(actions, (dialog, which) -> {
                    String action = actions[which];
                    if (action.equals(getString(R.string.recent_deleted_restore))) {
                        boolean restored = TrashManager.restoreMemo(this, memo.createdAt);
                        if (restored) {
                            Toast.makeText(this, R.string.recent_deleted_restored_toast, Toast.LENGTH_SHORT).show();
                            loadTrash();
                        } else {
                            Toast.makeText(this, R.string.recent_deleted_restore_failed, Toast.LENGTH_SHORT).show();
                        }
                    } else if (action.equals(getString(R.string.recent_deleted_delete_forever))) {
                        boolean removed = TrashManager.deleteForever(this, memo.createdAt);
                        if (removed) {
                            Toast.makeText(this, R.string.recent_deleted_deleted_toast, Toast.LENGTH_SHORT).show();
                            loadTrash();
                        } else {
                            Toast.makeText(this, R.string.recent_deleted_delete_failed, Toast.LENGTH_SHORT).show();
                        }
                    }
                })
                .show();
    }

    private static class TrashMemo {
        final String title;
        final String summary;
        final boolean favorite;
        final boolean pinned;
        final boolean locked;
        final long createdAt;
        final long updatedAt;
        final long deletedAt;

        private TrashMemo(String title, String summary, boolean favorite, boolean pinned, boolean locked,
                          long createdAt, long updatedAt, long deletedAt) {
            this.title = title;
            this.summary = summary;
            this.favorite = favorite;
            this.pinned = pinned;
            this.locked = locked;
            this.createdAt = createdAt;
            this.updatedAt = updatedAt;
            this.deletedAt = deletedAt;
        }

        static TrashMemo fromJson(RecentDeletedActivity context, JSONObject obj) {
            String text = obj.optString("text", "");
            String title = obj.optString("title", "").trim();
            if (title.isEmpty()) {
                int nl = text.indexOf('\n');
                title = (nl >= 0 ? text.substring(0, nl) : text).trim();
            }
            String summary = "";
            if (!text.isEmpty()) {
                int nl = text.indexOf('\n');
                summary = nl >= 0 ? text.substring(nl + 1).trim() : "";
            }
            boolean favorite = obj.optBoolean("favorite", false);
            boolean pinned = obj.optBoolean("pinned", false);
            long createdAt = obj.optLong("createdAt", -1);
            long updatedAt = obj.optLong("updatedAt", createdAt);
            long deletedAt = obj.optLong("deletedAt", 0);
            boolean locked = context.isLocked(createdAt);
            return new TrashMemo(title != null ? title : "",
                    summary != null ? summary : "",
                    favorite,
                    pinned,
                    locked,
                    createdAt,
                    updatedAt,
                    deletedAt);
        }
    }

    private boolean isLocked(long createdAt) {
        if (createdAt <= 0) return false;
        android.content.SharedPreferences sp = getSharedPreferences("memo_lock", MODE_PRIVATE);
        return sp.getBoolean("lock_" + createdAt + "_locked", false);
    }
}

