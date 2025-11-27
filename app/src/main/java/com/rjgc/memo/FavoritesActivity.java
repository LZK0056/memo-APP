package com.rjgc.memo;

import android.content.Intent;
import android.content.SharedPreferences;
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

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResult;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import com.google.android.material.navigation.NavigationView;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.color.MaterialColors;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class FavoritesActivity extends AppCompatActivity {

    private static final String PREF_NAME = "memos_pref";
    private static final String KEY_MEMOS_JSON = "memos_json";

    private ListView listView;
    private TextView tvEmptyFav;
    private EditText etSearch;
    private ArrayAdapter<Memo> adapter;
    private final List<Memo> allFavorites = new ArrayList<>();
    private final List<Memo> visibleFavorites = new ArrayList<>();
    private ActivityResultLauncher<Intent> editLauncher;
    private DrawerLayout drawerLayout;
    private NavigationView navigationView;
    private Toolbar toolbar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_favorites);

        // 初始化侧边导航栏组件
        drawerLayout = findViewById(R.id.drawer_layout_fav);
        navigationView = findViewById(R.id.nav_view_fav);
        listView = findViewById(R.id.listViewFavs);
        tvEmptyFav = findViewById(R.id.tvEmptyFav);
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
        View btnMenuFav = findViewById(R.id.btnMenuFav);
        if (btnMenuFav != null) {
            btnMenuFav.setOnClickListener(v -> {
                if (drawerLayout != null) {
                    drawerLayout.openDrawer(GravityCompat.START);
                }
            });
            btnMenuFav.setContentDescription(getString(R.string.menu_button_description));
        }
        
        // 设置侧边栏菜单项点击事件
        setupNavigationView();
        
        // 初始化响应式布局
        initResponsiveLayout();

        View root = findViewById(R.id.main);
        if (root != null) {
            androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
                androidx.core.graphics.Insets sb = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars());
                v.setPadding(sb.left, sb.top, sb.right, 0);
                return insets;
            });
        }
        
        adapter = new ArrayAdapter<Memo>(this, 0, visibleFavorites) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                View view = convertView;
                if (view == null) {
                    view = LayoutInflater.from(getContext()).inflate(R.layout.item_memo, parent, false);
                }
                TextView tvTitle = view.findViewById(R.id.tvTitle);
                TextView tvSummary = view.findViewById(R.id.tvSummary);
                TextView tvTime = view.findViewById(R.id.tvTime);
                Memo item = getItem(position);
                if (item != null) {
                    String content = item.text != null ? item.text : "";
                    String computedTitle;
                    String summary;
                    if (item.title != null && item.title.trim().length() > 0) {
                        computedTitle = item.title.trim();
                        summary = content.trim();
                    } else {
                        int nl = content.indexOf('\n');
                        String first = nl >= 0 ? content.substring(0, nl) : content;
                        String rest = nl >= 0 ? content.substring(nl + 1) : "";
                        computedTitle = first.trim();
                        summary = rest.trim();
                    }
                    boolean locked = isLocked(item);
                    StringBuilder status = new StringBuilder();
                    if (item.favorite) status.append("★ ");
                    if (locked) status.append("🔐 ");
                    if (item.pinned) status.append("\uD83D\uDCCC "); // 📌
                    if (tvTitle != null) tvTitle.setText(status.toString() + computedTitle);
                    if (tvSummary != null) {
                        if (locked) {
                            tvSummary.setText("");
                            tvSummary.setVisibility(View.GONE);
                        } else {
                            tvSummary.setText(summary);
                            tvSummary.setVisibility(View.VISIBLE);
                        }
                    }
                    if (tvTime != null) {
                        tvTime.setText(formatTime(item.updatedAt > 0 ? item.updatedAt : item.createdAt));
                    }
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

        listView.setOnItemClickListener((p, v, pos, id) -> {
            Memo target = visibleFavorites.get(pos);
            if (isLocked(target)) {
                promptEnterPassword(String.valueOf(target.createdAt), () -> launchEditWithSession(target, pos, true));
            } else {
                launchEditWithSession(target, pos, false);
            }
        });
        listView.setOnItemLongClickListener((parent, v, pos, id) -> {
            showItemMenuFavorite(pos);
            return true;
        });

        setupActivityResult();
        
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
        loadFavorites();
        
        // 确保侧边栏菜单选择正确的项
        if (navigationView != null) {
            MenuItem item = navigationView.getMenu().findItem(R.id.nav_favorites);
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
                    // 先关闭侧边栏，然后跳转
                    if (drawerLayout != null && drawerLayout.isDrawerOpen(GravityCompat.START)) {
                        drawerLayout.closeDrawer(GravityCompat.START, true);
                    }
                    drawerLayout.postDelayed(() -> {
                        Intent intent = new Intent(this, MainActivity.class);
                        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
                        startActivity(intent);
                        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
                    }, 150);
                    return true;
                } else if (id == R.id.nav_favorites) {
                    // 已在当前页面，无需操作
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
                    // 先关闭侧边栏，然后跳转
                    if (drawerLayout != null && drawerLayout.isDrawerOpen(GravityCompat.START)) {
                        drawerLayout.closeDrawer(GravityCompat.START, true);
                    }
                    drawerLayout.postDelayed(() -> {
                        Intent intent = new Intent(this, RecentDeletedActivity.class);
                        startActivity(intent);
                        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
                    }, 150);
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
            NavigationView navigationView = findViewById(R.id.nav_view_fav);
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
    
    private void setupActivityResult() {
        editLauncher = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), (ActivityResult result) -> {
            if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                // Edits and favorite toggles are persisted by the editor caller; just refresh our list
                loadFavorites();
            }
        });
    }

    private void launchEdit(int position) {
        Memo target = visibleFavorites.get(position);
        // 检查是否加密，需要先验证密码
        if (isLocked(target)) {
            promptEnterPassword(String.valueOf(target.createdAt), () -> launchEditWithSession(target, position, true));
        } else {
            launchEditWithSession(target, position, false);
        }
    }

    private void launchEditWithSession(Memo target, int position, boolean sessionUnlocked) {
        Intent intent = new Intent(this, EditMemoActivity.class);
        intent.putExtra(EditMemoActivity.EXTRA_MODE, EditMemoActivity.MODE_EDIT);
        intent.putExtra(EditMemoActivity.EXTRA_POSITION, -1);
        intent.putExtra(EditMemoActivity.EXTRA_TEXT, target.text);
        intent.putExtra(EditMemoActivity.EXTRA_TITLE, target.title);
        intent.putExtra(EditMemoActivity.EXTRA_MEMO_KEY, String.valueOf(target.createdAt));
        intent.putExtra(EditMemoActivity.EXTRA_SESSION_UNLOCKED, sessionUnlocked);
        editLauncher.launch(intent);
    }

    private void loadFavorites() {
        SharedPreferences sp = getSharedPreferences(PREF_NAME, MODE_PRIVATE);
        String json = sp.getString(KEY_MEMOS_JSON, "[]");
        try {
            JSONArray array = new JSONArray(json);
            allFavorites.clear();
            for (int i = 0; i < array.length(); i++) {
                Object elt = array.get(i);
                if (elt instanceof JSONObject) {
                    Memo m = Memo.fromJson((JSONObject) elt);
                    if (m.favorite) allFavorites.add(m);
                }
            }
            // 排序：置顶优先，然后按时间排序
            String sortMode = getSortMode(sp);
            boolean sortByCreated = "created".equals(sortMode);
            allFavorites.sort((a, b) -> {
                if (a.pinned != b.pinned) return a.pinned ? -1 : 1;
                long ta = sortByCreated ? a.createdAt : (a.updatedAt > 0 ? a.updatedAt : a.createdAt);
                long tb = sortByCreated ? b.createdAt : (b.updatedAt > 0 ? b.updatedAt : b.createdAt);
                return Long.compare(tb, ta);
            });
            refreshVisible();
        } catch (JSONException e) {
            allFavorites.clear();
            refreshVisible();
        }
    }
    
    private void refreshVisible() {
        String q = etSearch.getText() != null ? etSearch.getText().toString().trim().toLowerCase() : "";
        visibleFavorites.clear();
        for (Memo m : allFavorites) {
            boolean match = q.isEmpty();
            if (!match) {
                String title = m.title != null ? m.title.toLowerCase() : "";
                String body = m.text != null ? m.text.toLowerCase() : "";
                match = title.contains(q) || body.contains(q);
            }
            if (match) {
                visibleFavorites.add(m);
            }
        }
        updateEmptyState();
        adapter.notifyDataSetChanged();
    }

    private String getSortMode(SharedPreferences sp) {
        return sp.getString("sort_mode", "updated");
    }

    private void updateEmptyState() {
        if (tvEmptyFav != null) {
            boolean isEmpty = visibleFavorites.isEmpty();
            tvEmptyFav.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
            listView.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
        }
    }

    private static class Memo {
        String title;
        String text;
        boolean pinned;
        boolean favorite;
        long createdAt;
        long updatedAt;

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
            m.updatedAt = obj.optLong("updatedAt", m.createdAt);
            return m;
        }
    }

    private void showItemMenuFavorite(int position) {
        Memo item = visibleFavorites.get(position);
        String[] actions = item.pinned
                ? new String[]{ getString(R.string.menu_edit), getString(R.string.unpin), item.favorite ? getString(R.string.menu_unfavorite) : getString(R.string.menu_favorite), getString(R.string.menu_delete) }
                : new String[]{ getString(R.string.menu_edit), getString(R.string.pin), item.favorite ? getString(R.string.menu_unfavorite) : getString(R.string.menu_favorite), getString(R.string.menu_delete) };
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setItems(actions, (dialog, which) -> {
                    String action = actions[which];
                    if (action.equals(getString(R.string.menu_edit))) {
                        launchEdit(position);
                    } else if (action.equals(getString(R.string.pin))) {
                        setFieldInStorage(item.createdAt, "pinned", true);
                        loadFavorites();
                    } else if (action.equals(getString(R.string.unpin))) {
                        setFieldInStorage(item.createdAt, "pinned", false);
                        loadFavorites();
                    } else if (action.equals(getString(R.string.menu_favorite))) {
                        setFieldInStorage(item.createdAt, "favorite", true);
                        loadFavorites();
                    } else if (action.equals(getString(R.string.menu_unfavorite))) {
                        setFieldInStorage(item.createdAt, "favorite", false);
                        loadFavorites();
                    } else if (action.equals(getString(R.string.menu_delete))) {
                        new androidx.appcompat.app.AlertDialog.Builder(this)
                                .setTitle(R.string.delete_confirm_title)
                                .setMessage(R.string.delete_confirm_msg)
                                .setPositiveButton(R.string.ok, (d, w) -> { deleteFromStorage(item.createdAt); loadFavorites(); })
                                .setNegativeButton(R.string.cancel, null)
                                .show();
                    }
                })
                .show();
    }

    private void setFieldInStorage(long createdAt, String field, boolean value) {
        SharedPreferences spMemos = getSharedPreferences(PREF_NAME, MODE_PRIVATE);
        String json = spMemos.getString(KEY_MEMOS_JSON, "[]");
        try {
            JSONArray array = new JSONArray(json);
            for (int i = 0; i < array.length(); i++) {
                Object elt = array.get(i);
                if (elt instanceof JSONObject) {
                    JSONObject obj = (JSONObject) elt;
                    long ca = obj.optLong("createdAt", -1);
                    if (ca == createdAt) {
                        obj.put(field, value);
                        obj.put("updatedAt", System.currentTimeMillis());
                        spMemos.edit().putString(KEY_MEMOS_JSON, array.toString()).apply();
                        return;
                    }
                }
            }
        } catch (JSONException ignored) { }
    }

    private void deleteFromStorage(long createdAt) {
        SharedPreferences spMemos = getSharedPreferences(PREF_NAME, MODE_PRIVATE);
        String json = spMemos.getString(KEY_MEMOS_JSON, "[]");
        try {
            JSONArray array = new JSONArray(json);
            JSONArray out = new JSONArray();
            JSONObject removed = null;
            for (int i = 0; i < array.length(); i++) {
                Object elt = array.get(i);
                if (elt instanceof JSONObject) {
                    JSONObject obj = (JSONObject) elt;
                    long ca = obj.optLong("createdAt", -1);
                    if (ca == createdAt && removed == null) {
                        removed = obj;
                    } else {
                        out.put(obj);
                    }
                }
            }
            spMemos.edit().putString(KEY_MEMOS_JSON, out.toString()).apply();
            if (removed != null) {
                TrashManager.addToTrash(this, removed);
            }
        } catch (JSONException ignored) { }
    }

    private String formatTime(long millis) {
        try {
            java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault());
            return sdf.format(new java.util.Date(millis));
        } catch (Exception e) {
            return String.valueOf(millis);
        }
    }

    private boolean isLocked(Memo memo) {
        SharedPreferences sp = getSharedPreferences("memo_lock", MODE_PRIVATE);
        return sp.getBoolean(lockKey(String.valueOf(memo.createdAt), "locked"), false);
    }

    private String lockKey(String key, String suffix) {
        return "lock_" + key + "_" + suffix;
    }

    private interface PwdOk { void run(); }

    private void promptEnterPassword(String memoKey, PwdOk onOk) {
        final android.widget.EditText input = new android.widget.EditText(this);
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle(R.string.action_unlock)
                .setMessage(R.string.lock_enter_pwd)
                .setView(input)
                .setPositiveButton(R.string.ok, (d, w) -> {
                    String p = input.getText() != null ? input.getText().toString() : "";
                    SharedPreferences sp = getSharedPreferences("memo_lock", MODE_PRIVATE);
                    String global = sp.getString("global_lock_pwd", "");
                    if (!global.isEmpty() && p.equals(global)) {
                        onOk.run();
                    } else {
                        android.widget.Toast.makeText(this, R.string.lock_wrong_pwd, android.widget.Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }
}


