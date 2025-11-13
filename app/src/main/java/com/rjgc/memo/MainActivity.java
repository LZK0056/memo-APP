package com.rjgc.memo;

import android.os.Bundle;
import android.content.SharedPreferences;
import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Menu;
import android.view.MenuItem;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Display;
import android.util.DisplayMetrics;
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
import androidx.core.view.GravityCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.appcompat.widget.Toolbar;
import androidx.appcompat.widget.AppCompatImageButton;

import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.navigation.NavigationView;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

	private static final String PREF_NAME = "memos_pref";
	private static final String KEY_MEMOS_JSON = "memos_json";
    private static final String KEY_SORT_MODE = "sort_mode";

    private ListView listView;
    private ListView listViewFavorites;
    private TextView tvEmpty;
    private EditText etSearch;
    private FloatingActionButton fabAdd;
    private int fabBaseBottomMargin;
    private ArrayAdapter<Memo> adapter;
    private ArrayAdapter<Memo> favAdapter;
    private final List<Memo> allMemos = new ArrayList<>();
    private final List<Memo> visibleMemos = new ArrayList<>();
    private final List<Memo> visibleFavorites = new ArrayList<>();
    private ActivityResultLauncher<Intent> editLauncher;
    
    // 侧边导航栏相关组件
    private DrawerLayout drawerLayout;
    private NavigationView navigationView;
    private AppCompatImageButton btnDrawerToggle;
    private Toolbar toolbar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        listView = findViewById(R.id.listViewMemos);
        listViewFavorites = findViewById(R.id.listViewFavorites);
        etSearch = findViewById(R.id.etSearch);
        fabAdd = findViewById(R.id.fabAdd);
        tvEmpty = findViewById(R.id.tvEmpty);
        ViewGroup.MarginLayoutParams fabLayoutParams = (ViewGroup.MarginLayoutParams) fabAdd.getLayoutParams();
        fabBaseBottomMargin = fabLayoutParams.bottomMargin;
        
        // 初始化侧边导航栏组件
        drawerLayout = findViewById(R.id.drawerLayout);
        navigationView = findViewById(R.id.navView);
        btnDrawerToggle = findViewById(R.id.btnDrawerToggle);
        toolbar = findViewById(R.id.toolbar);

        // 设置功能已移至侧边栏菜单底部
        
        if (toolbar != null) {
            toolbar.inflateMenu(R.menu.main_toolbar_menu);
            syncSortMenu(toolbar.getMenu());
            toolbar.setOnMenuItemClickListener(item -> {
                int itemId = item.getItemId();
                if (itemId == R.id.action_sort_updated) {
                    updateSortMode(SettingsActivity.SORT_BY_UPDATED);
                    return true;
                } else if (itemId == R.id.action_sort_created) {
                    updateSortMode(SettingsActivity.SORT_BY_CREATED);
                    return true;
                }
                return false;
            });
        }

        // 初始化响应式布局
        initResponsiveLayout();

        View root = findViewById(R.id.main);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            Insets imeInsets = insets.getInsets(WindowInsetsCompat.Type.ime());
            int bottomInset = Math.max(systemBars.bottom, imeInsets.bottom);

            v.setPadding(systemBars.left, systemBars.top, systemBars.right, 0);

            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) fabAdd.getLayoutParams();
            lp.bottomMargin = fabBaseBottomMargin + bottomInset;
            fabAdd.setLayoutParams(lp);
            return insets;
        });

        setupActivityResult();
        setupList();
        loadMemos();

        fabAdd.setOnClickListener(v -> launchCreate());
        


        // 侧边栏切换按钮点击事件
        if (btnDrawerToggle != null) {
            btnDrawerToggle.setOnClickListener(v -> {
                if (drawerLayout != null && navigationView != null) {
                    if (drawerLayout.isDrawerOpen(GravityCompat.START)) {
                        drawerLayout.closeDrawer(GravityCompat.START, true);
                    } else {
                        drawerLayout.openDrawer(GravityCompat.START, true);
                    }
                }
            });
        }

        // 侧边导航栏菜单项点击事件
        if (navigationView != null) {
            navigationView.setNavigationItemSelectedListener(item -> {
                // 先关闭侧边栏，然后执行页面跳转
                if (drawerLayout != null && drawerLayout.isDrawerOpen(GravityCompat.START)) {
                    drawerLayout.closeDrawer(GravityCompat.START, true);
                }
                
                int id = item.getItemId();
                if (id == R.id.nav_home) {
                    // 已在首页，无需操作
                    refreshVisible();
                    return true;
                } else if (id == R.id.nav_favorites) {
                    // 延迟一小段时间，确保侧边栏关闭动画完成后再跳转
                    drawerLayout.postDelayed(() -> {
                        Intent intent = new Intent(this, FavoritesActivity.class);
                        startActivity(intent);
                        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
                    }, 150);
                    return true;
                } else if (id == R.id.nav_locked) {
                    drawerLayout.postDelayed(() -> {
                        Intent intent = new Intent(this, LockedMemosActivity.class);
                        startActivity(intent);
                        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
                    }, 150);
                    return true;
                } else if (id == R.id.nav_recent_deleted) {
                    drawerLayout.postDelayed(() -> {
                        Intent intent = new Intent(this, RecentDeletedActivity.class);
                        startActivity(intent);
                        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
                    }, 150);
                    return true;
                } else if (id == R.id.nav_settings) {
                    drawerLayout.postDelayed(() -> {
                        Intent intent = new Intent(this, SettingsActivity.class);
                        startActivity(intent);
                        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
                    }, 150);
                    return true;
                }
                return false;
            });

            // 设置侧边栏关闭监听，确保菜单项状态正确
            if (drawerLayout != null) {
                drawerLayout.addDrawerListener(new DrawerLayout.SimpleDrawerListener() {
                    @Override
                    public void onDrawerClosed(View drawerView) {
                        super.onDrawerClosed(drawerView);
                        // 确保首页菜单项被选中
                        MenuItem homeItem = navigationView.getMenu().findItem(R.id.nav_home);
                        if (homeItem != null) {
                            homeItem.setChecked(true);
                        }
                    }
                });
            }
        }
        
        // 隐藏原来的按钮，因为我们使用侧边栏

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

    @Override
    protected void onResume() {
        super.onResume();
        TrashManager.purgeOld(this);
        // Ensure any changes done in editor (e.g., favorite toggle without finishing immediately)
        // are reflected when coming back to home.
        loadMemos();
        
        // 确保侧边栏首页菜单项被选中
        if (navigationView != null) {
            MenuItem homeItem = navigationView.getMenu().findItem(R.id.nav_home);
            if (homeItem != null) {
                homeItem.setChecked(true);
            }
        }
        syncSortMenu(toolbar != null ? toolbar.getMenu() : null);
    }
    
    // 初始化响应式布局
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
            NavigationView navigationView = findViewById(R.id.navView);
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
            public void onDrawerStateChanged(int newState) {}
        });
    }
    
    @Override
    public void onBackPressed() {
        // 处理返回按钮事件，优先关闭侧边栏
        if (drawerLayout != null && drawerLayout.isDrawerOpen(GravityCompat.START)) {
            drawerLayout.closeDrawer(GravityCompat.START, true);
        } else {
            super.onBackPressed();
        }
    }

    private void setupList() {
        adapter = new ArrayAdapter<Memo>(this, 0, visibleMemos) {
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

        listView.setOnItemClickListener((parent, view, position, id) -> {
            Memo target = visibleMemos.get(position);
            if (isLocked(target)) {
                promptEnterPassword(String.valueOf(target.createdAt), () -> launchEditWithSession(target, position, true));
            } else {
                launchEditWithSession(target, position, false);
            }
        });
        listView.setOnItemLongClickListener((parent, view, position, id) -> {
            showItemMenu(position);
            return true;
        });

        favAdapter = new ArrayAdapter<Memo>(this, 0, visibleFavorites) {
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
                    if (item.pinned) status.append("\uD83D\uDCCC ");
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
        listViewFavorites.setAdapter(favAdapter);
        listViewFavorites.setOnItemClickListener((parent, view, position, id) -> {
            Memo target = visibleFavorites.get(position);
            if (isLocked(target)) {
                promptEnterPassword(String.valueOf(target.createdAt), () -> launchEditWithSession(target, findVisibleIndex(target), true));
            } else {
                launchEditWithSession(target, findVisibleIndex(target), false);
            }
        });
        listViewFavorites.setOnItemLongClickListener((parent, view, position, id) -> {
            showItemMenuFavorite(position);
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
        intent.putExtra(EditMemoActivity.EXTRA_POSITION, position);
        intent.putExtra(EditMemoActivity.EXTRA_TEXT, target.text);
        intent.putExtra(EditMemoActivity.EXTRA_TITLE, target.title);
        intent.putExtra(EditMemoActivity.EXTRA_MEMO_KEY, String.valueOf(target.createdAt));
        intent.putExtra(EditMemoActivity.EXTRA_SESSION_UNLOCKED, sessionUnlocked);
        editLauncher.launch(intent);
    }

    private void launchEditFavorite(int position) {
        Memo target = visibleFavorites.get(position);
        // 检查是否加密，需要先验证密码
        if (isLocked(target)) {
            promptEnterPassword(String.valueOf(target.createdAt), () -> launchEditWithSession(target, findVisibleIndex(target), true));
        } else {
            launchEditWithSession(target, findVisibleIndex(target), false);
        }
    }

    private int findVisibleIndex(Memo target) {
        for (int i = 0; i < visibleMemos.size(); i++) {
            if (visibleMemos.get(i) == target) return i;
        }
        return -1;
    }

    private void setupActivityResult() {
        editLauncher = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), (ActivityResult result) -> {
            if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                Intent data = result.getData();
                String action = data.getStringExtra(EditMemoActivity.RESULT_ACTION);
                int position = data.getIntExtra(EditMemoActivity.RESULT_POSITION, -1);
                String memoKey = data.getStringExtra(EditMemoActivity.RESULT_MEMO_KEY);
                Memo targetByKey = findByKey(memoKey);

                if (action != null) {
                    Memo target = targetByKey != null
                            ? targetByKey
                            : (position >= 0 && position < visibleMemos.size() ? visibleMemos.get(position) : null);
                    if (target != null) {
                        if (EditMemoActivity.ACTION_DELETE.equals(action)) {
                            TrashManager.addToTrash(this, target.toJson());
                            allMemos.remove(target);
                            saveMemos();
                            refreshVisible();
                            return;
                        } else if ("toggle_favorite".equals(action)) {
                            target.favorite = !target.favorite;
                            saveMemos();
                            // also sync from storage to be robust
                            if (memoKey != null) syncMemoFromStorage(memoKey);
                            refreshVisible();
                            return;
                        } else if (EditMemoActivity.ACTION_LOCK_STATE_CHANGED.equals(action)) {
                            // Lock state stored separately; just refresh the list to update hidden summary
                            refreshVisible();
                            return;
                        }
                    }
                }

                String text = data.getStringExtra(EditMemoActivity.RESULT_TEXT);
                String title = data.getStringExtra(EditMemoActivity.RESULT_TITLE);
                boolean hasFavoriteExtra = data.hasExtra(EditMemoActivity.RESULT_FAVORITE);
                boolean favExtra = data.getBooleanExtra(EditMemoActivity.RESULT_FAVORITE, false);
                boolean hasLockedExtra = data.hasExtra(EditMemoActivity.RESULT_LOCKED);
                boolean lockedExtra = data.getBooleanExtra(EditMemoActivity.RESULT_LOCKED, false);
                if (text != null) {
                    Memo target = targetByKey != null
                            ? targetByKey
                            : (position >= 0 && position < visibleMemos.size() ? visibleMemos.get(position) : null);
                    if (target != null) {
                        target.text = text;
                        target.title = title != null ? title : deriveTitle(text);
                        if (hasFavoriteExtra) target.favorite = favExtra;
                        if (hasLockedExtra) {
                            SharedPreferences sp = getSharedPreferences("memo_lock", MODE_PRIVATE);
                            sp.edit().putBoolean(lockKey(String.valueOf(target.createdAt), "locked"), lockedExtra).apply();
                        }
                        target.updatedAt = System.currentTimeMillis();
                    } else {
                        Memo created = Memo.create(title, text);
                        if (hasFavoriteExtra) created.favorite = favExtra;
                        allMemos.add(created);
                        if (hasLockedExtra && lockedExtra) {
                            SharedPreferences sp = getSharedPreferences("memo_lock", MODE_PRIVATE);
                            sp.edit().putBoolean(lockKey(String.valueOf(created.createdAt), "locked"), true).apply();
                        }
                    }
                    saveMemos();
                    if (memoKey != null) syncMemoFromStorage(memoKey);
                    refreshVisible();
                }
            }
        });
    }

    private void syncMemoFromStorage(String key) {
        SharedPreferences sp = getSharedPreferences(PREF_NAME, MODE_PRIVATE);
        String json = sp.getString(KEY_MEMOS_JSON, "[]");
        try {
            JSONArray array = new JSONArray(json);
            for (int i = 0; i < array.length(); i++) {
                Object elt = array.get(i);
                if (elt instanceof JSONObject) {
                    JSONObject obj = (JSONObject) elt;
                    long createdAt = obj.optLong("createdAt", -1);
                    if (String.valueOf(createdAt).equals(key)) {
                        Memo target = findByKey(key);
                        if (target != null) {
                            target.text = obj.optString("text", target.text);
                            String t = obj.optString("title", null);
                            target.title = (t != null && t.trim().length() > 0) ? t.trim() : deriveTitle(target.text);
                            target.favorite = obj.optBoolean("favorite", target.favorite);
                            target.pinned = obj.optBoolean("pinned", target.pinned);
                        }
                        return;
                    }
                }
            }
        } catch (JSONException ignored) { }
    }

    private Memo findByKey(String key) {
        if (key == null) return null;
        for (Memo m : allMemos) {
            if (String.valueOf(m.createdAt).equals(key)) return m;
        }
        return null;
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
        final EditText input = new EditText(this);
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        new AlertDialog.Builder(this)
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
                        Toast.makeText(this, R.string.lock_wrong_pwd, Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private String formatTime(long millis) {
        try {
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault());
            return sdf.format(new Date(millis));
        } catch (Exception e) {
            return String.valueOf(millis);
        }
    }

    private void confirmDelete(int position) {
		new AlertDialog.Builder(this)
				.setTitle(R.string.delete_confirm_title)
				.setMessage(R.string.delete_confirm_msg)
				.setPositiveButton(R.string.ok, (dialog, which) -> {
                    Memo toRemove = visibleMemos.get(position);
                    TrashManager.addToTrash(this, toRemove.toJson());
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
                ? new String[]{ getString(R.string.menu_edit), getString(R.string.unpin), item.favorite ? getString(R.string.menu_unfavorite) : getString(R.string.menu_favorite), getString(R.string.menu_delete) }
                : new String[]{ getString(R.string.menu_edit), getString(R.string.pin), item.favorite ? getString(R.string.menu_unfavorite) : getString(R.string.menu_favorite), getString(R.string.menu_delete) };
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
                    } else if (action.equals(getString(R.string.menu_favorite))) {
                        setFavorite(item, true);
                        saveMemos();
                        refreshVisible();
                    } else if (action.equals(getString(R.string.menu_unfavorite))) {
                        setFavorite(item, false);
                        saveMemos();
                        refreshVisible();
                    } else if (action.equals(getString(R.string.menu_delete))) {
                        confirmDelete(position);
                    }
                })
                .show();
    }

    private void showItemMenuFavorite(int position) {
        Memo item = visibleFavorites.get(position);
        String[] actions = new String[]{ getString(R.string.menu_edit), item.favorite ? getString(R.string.menu_unfavorite) : getString(R.string.menu_favorite), getString(R.string.menu_delete) };
        new AlertDialog.Builder(this)
                .setItems(actions, (dialog, which) -> {
                    String action = actions[which];
                    if (action.equals(getString(R.string.menu_edit))) {
                        launchEditFavorite(position);
                    } else if (action.equals(getString(R.string.menu_favorite))) {
                        setFavorite(item, true);
                        saveMemos();
                        refreshVisible();
                    } else if (action.equals(getString(R.string.menu_unfavorite))) {
                        setFavorite(item, false);
                        saveMemos();
                        refreshVisible();
                    } else if (action.equals(getString(R.string.menu_delete))) {
                        confirmDeleteFromFavorites(item);
                    }
                })
                .show();
    }

    private void confirmDeleteFromFavorites(Memo item) {
        new AlertDialog.Builder(this)
                .setTitle(R.string.delete_confirm_title)
                .setMessage(R.string.delete_confirm_msg)
                .setPositiveButton(R.string.ok, (d, w) -> {
                    TrashManager.addToTrash(this, item.toJson());
                    allMemos.remove(item);
                    saveMemos();
                    refreshVisible();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void setFavorite(Memo target, boolean value) {
        target.favorite = value;
        // persist to storage for robustness
        SharedPreferences sp = getSharedPreferences(PREF_NAME, MODE_PRIVATE);
        String json = sp.getString(KEY_MEMOS_JSON, "[]");
        try {
            JSONArray array = new JSONArray(json);
            for (int i = 0; i < array.length(); i++) {
                Object elt = array.get(i);
                if (elt instanceof JSONObject) {
                    JSONObject obj = (JSONObject) elt;
                    long createdAt = obj.optLong("createdAt", -1);
                    if (createdAt == target.createdAt) {
                        obj.put("favorite", value);
                        sp.edit().putString(KEY_MEMOS_JSON, array.toString()).apply();
                        return;
                    }
                }
            }
        } catch (JSONException ignored) { }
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
        visibleFavorites.clear();
        for (Memo m : allMemos) {
            boolean match = q.isEmpty();
            if (!match) {
                String title = m.title != null ? m.title.toLowerCase() : "";
                String body = m.text != null ? m.text.toLowerCase() : "";
                match = title.contains(q) || body.contains(q);
            }
            if (match) {
                // 所有备忘录都显示在主列表
                visibleMemos.add(m);
                // 收藏的备忘录同时也在收藏列表
                if (m.favorite) {
                    visibleFavorites.add(m);
                }
            }
        }
        // 获取排序方式
        SharedPreferences sp = getSharedPreferences(PREF_NAME, MODE_PRIVATE);
        String sortMode = SettingsActivity.getSortMode(sp);
        boolean sortByCreated = SettingsActivity.SORT_BY_CREATED.equals(sortMode);
        
        // 主列表：置顶优先，然后按时间排序（收藏不影响排序）
        visibleMemos.sort((a, b) -> {
            if (a.pinned != b.pinned) return a.pinned ? -1 : 1;
            long ta = sortByCreated ? a.createdAt : (a.updatedAt > 0 ? a.updatedAt : a.createdAt);
            long tb = sortByCreated ? b.createdAt : (b.updatedAt > 0 ? b.updatedAt : b.createdAt);
            return Long.compare(tb, ta);
        });
        // 收藏列表：置顶优先，然后按时间排序
        visibleFavorites.sort((a, b) -> {
            if (a.pinned != b.pinned) return a.pinned ? -1 : 1;
            long ta = sortByCreated ? a.createdAt : (a.updatedAt > 0 ? a.updatedAt : a.createdAt);
            long tb = sortByCreated ? b.createdAt : (b.updatedAt > 0 ? b.updatedAt : b.createdAt);
            return Long.compare(tb, ta);
        });
        // 收藏夹按钮始终显示
        // 收藏夹列表在主页不显示
        if (listViewFavorites != null) {
            listViewFavorites.setVisibility(View.GONE);
        }
        if (tvEmpty != null) {
            boolean showEmpty = allMemos.isEmpty();
            tvEmpty.setVisibility(showEmpty ? View.VISIBLE : View.GONE);
        }
        adapter.notifyDataSetChanged();
        favAdapter.notifyDataSetChanged();
    }

    private void updateSortMode(String mode) {
        SharedPreferences sp = getSharedPreferences(PREF_NAME, MODE_PRIVATE);
        String current = SettingsActivity.getSortMode(sp);
        if (!mode.equals(current)) {
            sp.edit().putString(KEY_SORT_MODE, mode).apply();
            refreshVisible();
        } else {
            sp.edit().putString(KEY_SORT_MODE, mode).apply();
        }
        int messageRes = SettingsActivity.SORT_BY_CREATED.equals(mode)
                ? R.string.sort_toast_created
                : R.string.sort_toast_updated;
        Toast.makeText(this, messageRes, Toast.LENGTH_SHORT).show();
        syncSortMenu(toolbar != null ? toolbar.getMenu() : null);
    }

    private void syncSortMenu(Menu menu) {
        if (menu == null) return;
        SharedPreferences sp = getSharedPreferences(PREF_NAME, MODE_PRIVATE);
        String current = SettingsActivity.getSortMode(sp);
        MenuItem updated = menu.findItem(R.id.action_sort_updated);
        MenuItem created = menu.findItem(R.id.action_sort_created);
        if (updated != null) {
            updated.setChecked(SettingsActivity.SORT_BY_UPDATED.equals(current));
        }
        if (created != null) {
            created.setChecked(SettingsActivity.SORT_BY_CREATED.equals(current));
        }
    }

    private static class Memo {
        String title;
        String text;
        boolean pinned;
        boolean favorite;
        long createdAt;
        long updatedAt;

        static Memo create(String text) {
            return create(null, text);
        }

        static Memo create(String title, String text) {
            Memo m = new Memo();
            m.text = text != null ? text : "";
            m.title = (title != null && title.trim().length() > 0) ? title.trim() : deriveTitle(m.text);
            m.pinned = false;
            m.favorite = false;
            m.createdAt = System.currentTimeMillis();
            m.updatedAt = m.createdAt;
            return m;
        }

        static Memo fromJson(JSONObject obj) {
            Memo m = new Memo();
            m.text = obj.optString("text", "");
            m.title = obj.optString("title", null);
            if (m.title == null || m.title.trim().isEmpty()) {
                m.title = deriveTitle(m.text);
            }
            m.pinned = obj.optBoolean("pinned", false);
            m.favorite = obj.optBoolean("favorite", false);
            m.createdAt = obj.optLong("createdAt", System.currentTimeMillis());
            m.updatedAt = obj.optLong("updatedAt", m.createdAt);
            return m;
        }

        JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("text", text);
                o.put("title", title != null ? title : deriveTitle(text));
                o.put("pinned", pinned);
                o.put("favorite", favorite);
                o.put("createdAt", createdAt);
                o.put("updatedAt", updatedAt > 0 ? updatedAt : createdAt);
            } catch (JSONException ignored) { }
            return o;
        }
    }

    private static String deriveTitle(String body) {
        String src = body != null ? body.trim() : "";
        if (src.isEmpty()) return "";
        int nl = src.indexOf('\n');
        String firstLine = nl >= 0 ? src.substring(0, nl).trim() : src;
        if (firstLine.length() <= 20) return firstLine;
        return firstLine.substring(0, 20);
    }
}