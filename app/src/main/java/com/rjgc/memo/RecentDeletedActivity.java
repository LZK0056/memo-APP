package com.rjgc.memo;

import android.content.Intent;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.view.Display;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.widget.Toolbar;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.GravityCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import com.google.android.material.navigation.NavigationView;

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
    private EditText etSearch;
    private ArrayAdapter<TrashMemo> adapter;
    private final List<TrashMemo> allTrashMemos = new ArrayList<>();
    private final List<TrashMemo> visibleTrashMemos = new ArrayList<>();
    private final SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault());
    private DrawerLayout drawerLayout;
    private NavigationView navigationView;
    private Toolbar toolbar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_recent_deleted);

        // 初始化侧边导航栏组件
        drawerLayout = findViewById(R.id.drawer_layout_recent);
        navigationView = findViewById(R.id.nav_view_recent);
        listView = findViewById(R.id.listViewRecent);
        tvEmpty = findViewById(R.id.tvEmptyRecent);
        etSearch = findViewById(R.id.etSearch);
        toolbar = findViewById(R.id.toolbar);
        
        // 设置返回按钮处理
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                // 处理返回按钮事件，优先关闭侧边栏
                if (drawerLayout != null && drawerLayout.isDrawerOpen(GravityCompat.START)) {
                    drawerLayout.closeDrawer(GravityCompat.START, true);
                } else {
                    finish();
                }
            }
        });
        
        // 初始化菜单按钮
        View btnMenuRecent = findViewById(R.id.btnMenuRecent);
        if (btnMenuRecent != null) {
            btnMenuRecent.setOnClickListener(v -> {
                if (drawerLayout != null) {
                    drawerLayout.openDrawer(GravityCompat.START);
                }
            });
            btnMenuRecent.setContentDescription(getString(R.string.menu_button_description));
        }
        
        // 设置侧边栏菜单项点击事件
        setupNavigationView();
        
        // 初始化响应式布局
        initResponsiveLayout();

        View root = findViewById(R.id.main);
        if (root != null) {
            ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
                Insets sb = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                view.setPadding(sb.left, sb.top, sb.right, 0);
                return insets;
            });
        }
        
        adapter = new ArrayAdapter<TrashMemo>(this, 0, visibleTrashMemos) {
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
        
        // 添加搜索监听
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
        
        // 确保搜索框不会自动获得焦点
        etSearch.clearFocus();
        
        // 隐藏软键盘
        hideKeyboard();
    }
    
    private void hideKeyboard() {
        android.view.inputmethod.InputMethodManager imm = (android.view.inputmethod.InputMethodManager) getSystemService(android.content.Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.hideSoftInputFromWindow(getWindow().getDecorView().getWindowToken(), 0);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadTrash();
        
        // 确保侧边栏菜单选择正确的项
        if (navigationView != null) {
            MenuItem item = navigationView.getMenu().findItem(R.id.nav_recent_deleted);
            if (item != null) {
                item.setChecked(true);
            }
        }
        
        // 确保搜索框不会自动获得焦点，键盘不会默认打开
        etSearch.clearFocus();
        // 将焦点设置到ListView上，避免焦点落在搜索框上
        listView.requestFocus();
        // 隐藏软键盘
        hideKeyboard();
    }
    
    private void setupNavigationView() {
        if (navigationView != null) {
            navigationView.setNavigationItemSelectedListener(item -> {
                // 移除自动关闭侧边栏的逻辑
                
                int id = item.getItemId();
                if (id == R.id.nav_home) {
                    Intent intent = new Intent(this, MainActivity.class);
                    intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
                    intent.putExtra("keep_drawer_open", true);
                    startActivity(intent);
                    overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
                    return true;
                } else if (id == R.id.nav_favorites) {
                    // 先关闭侧边栏，然后跳转
                    if (drawerLayout != null && drawerLayout.isDrawerOpen(GravityCompat.START)) {
                        drawerLayout.closeDrawer(GravityCompat.START, true);
                    }
                    drawerLayout.postDelayed(() -> {
                        Intent intent = new Intent(this, FavoritesActivity.class);
                        startActivity(intent);
                        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
                    }, 150);
                    return true;
                } else if (id == R.id.nav_locked) {
                    // 先关闭侧边栏，然后跳转
                    if (drawerLayout != null && drawerLayout.isDrawerOpen(GravityCompat.START)) {
                        drawerLayout.closeDrawer(GravityCompat.START, true);
                    }
                    drawerLayout.postDelayed(() -> {
                        Intent intent = new Intent(this, LockedMemosActivity.class);
                        startActivity(intent);
                        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
                    }, 150);
                    return true;
                } else if (id == R.id.nav_recent_deleted) {
                    // 已在当前页面，无需操作
                    return true;
                } else if (id == R.id.nav_settings) {
                    // 先关闭侧边栏，然后跳转
                    if (drawerLayout != null && drawerLayout.isDrawerOpen(GravityCompat.START)) {
                        drawerLayout.closeDrawer(GravityCompat.START, true);
                    }
                    drawerLayout.postDelayed(() -> {
                        Intent intent = new Intent(this, SettingsActivity.class);
                        startActivity(intent);
                        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
                    }, 150);
                    return true;
                }
                return false;
            });
        }
    }
    
    private void initResponsiveLayout() {
        if (drawerLayout == null) return;
        
        // 获取屏幕信息
        Display display = getWindowManager().getDefaultDisplay();
        DisplayMetrics outMetrics = new DisplayMetrics();
        display.getMetrics(outMetrics);
        float density = getResources().getDisplayMetrics().density;
        int dpWidth = Math.round(outMetrics.widthPixels / density);
        
        // 根据屏幕宽度设置侧边栏宽度
        int drawerWidth = dpWidth > 600 ? 320 : 240; // 平板设备320dp，手机240dp
        // 使用LayoutParams设置侧边栏宽度
        if (drawerLayout != null) {
            NavigationView navigationView = findViewById(R.id.nav_view_recent);
            if (navigationView != null) {
                DrawerLayout.LayoutParams params = (DrawerLayout.LayoutParams) navigationView.getLayoutParams();
                params.width = (int)(drawerWidth * density);
                navigationView.setLayoutParams(params);
            }
        }
        
        // 为平板设备设置抽屉锁定模式
        if (dpWidth > 600) {
            drawerLayout.setDrawerLockMode(DrawerLayout.LOCK_MODE_UNLOCKED);
        }
        
        // 添加抽屉监听器
        drawerLayout.addDrawerListener(new DrawerLayout.DrawerListener() {
            @Override
            public void onDrawerSlide(View drawerView, float slideOffset) {
                // 添加滑动动画效果
                View mainContent = findViewById(R.id.toolbar);
                if (mainContent != null) {
                    float slideX = drawerView.getWidth() * slideOffset;
                    mainContent.setTranslationX(slideX);
                }
            }
            
            @Override
            public void onDrawerOpened(View drawerView) {
                // 侧边栏打开时的回调
            }
            
            @Override
            public void onDrawerClosed(View drawerView) {
                // 侧边栏关闭时的回调，重置主内容区域位置
                View mainContent = findViewById(R.id.toolbar);
                if (mainContent != null) {
                    mainContent.setTranslationX(0);
                }
            }
            
            @Override
            public void onDrawerStateChanged(int newState) {}});
    }
    
    private void loadTrash() {
        TrashManager.purgeOld(this);
        JSONArray array = TrashManager.getTrashArray(this);
        allTrashMemos.clear();
        for (int i = 0; i < array.length(); i++) {
            Object elt = array.opt(i);
            if (elt instanceof JSONObject) {
                TrashMemo memo = TrashMemo.fromJson(this, (JSONObject) elt);
                if (memo != null) {
                    allTrashMemos.add(memo);
                }
            }
        }
        allTrashMemos.sort((a, b) -> Long.compare(b.deletedAt, a.deletedAt));
        refreshVisible();
    }
    
    private void refreshVisible() {
        String q = etSearch.getText() != null ? etSearch.getText().toString().trim().toLowerCase() : "";
        visibleTrashMemos.clear();
        for (TrashMemo m : allTrashMemos) {
            boolean match = q.isEmpty();
            if (!match) {
                String title = m.title != null ? m.title.toLowerCase() : "";
                String summary = m.summary != null ? m.summary.toLowerCase() : "";
                match = title.contains(q) || summary.contains(q);
            }
            if (match) {
                visibleTrashMemos.add(m);
            }
        }
        updateEmptyState();
        adapter.notifyDataSetChanged();
    }

    private void updateEmptyState() {
        boolean empty = visibleTrashMemos.isEmpty();
        tvEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        listView.setVisibility(empty ? View.GONE : View.VISIBLE);
    }

    private void showActions(int position) {
        TrashMemo memo = visibleTrashMemos.get(position);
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

