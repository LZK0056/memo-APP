package com.rjgc.memo;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public final class TrashManager {

    private static final String PREF_NAME = "recent_deleted_pref";
    private static final String KEY_TRASH = "recent_deleted";
    private static final long RETENTION_MS = 15L * 24L * 60L * 60L * 1000L;

    private TrashManager() { }

    private static SharedPreferences trashPrefs(Context context) {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    private static JSONArray readArray(SharedPreferences prefs) {
        String raw = prefs.getString(KEY_TRASH, "[]");
        try {
            return new JSONArray(raw);
        } catch (JSONException e) {
            return new JSONArray();
        }
    }

    private static void writeArray(SharedPreferences prefs, JSONArray array) {
        prefs.edit().putString(KEY_TRASH, array.toString()).apply();
    }

    private static void clearLockFor(Context context, long createdAt) {
        if (createdAt <= 0) return;
        SharedPreferences spLock = context.getSharedPreferences("memo_lock", Context.MODE_PRIVATE);
        spLock.edit().remove("lock_" + createdAt + "_locked").apply();
    }

    private static JSONArray purgeExpired(Context context, JSONArray array) {
        long cutoff = System.currentTimeMillis() - RETENTION_MS;
        JSONArray out = new JSONArray();
        for (int i = 0; i < array.length(); i++) {
            Object elt = array.opt(i);
            if (elt instanceof JSONObject) {
                JSONObject obj = (JSONObject) elt;
                long deletedAt = obj.optLong("deletedAt", 0);
                long createdAt = obj.optLong("createdAt", -1);
                if (deletedAt >= cutoff) {
                    out.put(obj);
                } else {
                    clearLockFor(context, createdAt);
                }
            }
        }
        return out;
    }

    private static JSONArray loadAndPurge(Context context, SharedPreferences prefs) {
        JSONArray raw = readArray(prefs);
        JSONArray purged = purgeExpired(context, raw);
        if (purged.length() != raw.length()) {
            writeArray(prefs, purged);
        }
        return purged;
    }

    public static synchronized JSONArray getTrashArray(Context context) {
        SharedPreferences prefs = trashPrefs(context);
        return loadAndPurge(context, prefs);
    }

    public static synchronized void addToTrash(Context context, JSONObject memo) {
        if (memo == null) return;
        SharedPreferences prefs = trashPrefs(context);
        JSONArray existing = loadAndPurge(context, prefs);
        JSONArray updated = new JSONArray();
        long createdAt = memo.optLong("createdAt", -1);
        try {
            JSONObject copy = new JSONObject(memo.toString());
            copy.put("deletedAt", System.currentTimeMillis());
            updated.put(copy);
        } catch (JSONException ignored) { }

        for (int i = 0; i < existing.length(); i++) {
            Object elt = existing.opt(i);
            if (elt instanceof JSONObject) {
                JSONObject obj = (JSONObject) elt;
                long ca = obj.optLong("createdAt", -1);
                if (ca == createdAt) {
                    // drop old duplicate entry
                    continue;
                }
                updated.put(obj);
            }
        }
        writeArray(prefs, updated);
    }

    public static synchronized boolean restoreMemo(Context context, long createdAt) {
        if (createdAt <= 0) return false;
        SharedPreferences prefs = trashPrefs(context);
        JSONArray existing = loadAndPurge(context, prefs);
        JSONArray updated = new JSONArray();
        JSONObject target = null;
        for (int i = 0; i < existing.length(); i++) {
            Object elt = existing.opt(i);
            if (elt instanceof JSONObject) {
                JSONObject obj = (JSONObject) elt;
                long ca = obj.optLong("createdAt", -1);
                if (ca == createdAt && target == null) {
                    target = obj;
                } else {
                    updated.put(obj);
                }
            }
        }
        if (target != null) {
            target.remove("deletedAt");
            try {
                target.put("updatedAt", System.currentTimeMillis());
            } catch (JSONException ignored) { }
            writeArray(prefs, updated);
            addMemoToStorage(context, target);
            return true;
        } else {
            writeArray(prefs, existing);
        }
        return false;
    }

    public static synchronized boolean deleteForever(Context context, long createdAt) {
        if (createdAt <= 0) return false;
        SharedPreferences prefs = trashPrefs(context);
        JSONArray existing = loadAndPurge(context, prefs);
        JSONArray updated = new JSONArray();
        boolean removed = false;
        for (int i = 0; i < existing.length(); i++) {
            Object elt = existing.opt(i);
            if (elt instanceof JSONObject) {
                JSONObject obj = (JSONObject) elt;
                long ca = obj.optLong("createdAt", -1);
                if (ca == createdAt) {
                    removed = true;
                } else {
                    updated.put(obj);
                }
            }
        }
        if (removed) {
            writeArray(prefs, updated);
            clearLockFor(context, createdAt);
        } else {
            writeArray(prefs, existing);
        }
        return removed;
    }

    public static synchronized void purgeOld(Context context) {
        SharedPreferences prefs = trashPrefs(context);
        JSONArray existing = readArray(prefs);
        JSONArray purged = purgeExpired(context, existing);
        if (purged.length() != existing.length()) {
            writeArray(prefs, purged);
        }
    }

    private static void addMemoToStorage(Context context, JSONObject memo) {
        SharedPreferences sp = context.getSharedPreferences("memos_pref", Context.MODE_PRIVATE);
        String raw = sp.getString("memos_json", "[]");
        JSONArray existing;
        try {
            existing = new JSONArray(raw);
        } catch (JSONException e) {
            existing = new JSONArray();
        }
        JSONArray updated = new JSONArray();
        long createdAt = memo.optLong("createdAt", -1);
        updated.put(memo);
        for (int i = 0; i < existing.length(); i++) {
            Object elt = existing.opt(i);
            if (elt instanceof JSONObject) {
                JSONObject obj = (JSONObject) elt;
                long ca = obj.optLong("createdAt", -1);
                if (ca == createdAt) {
                    continue;
                }
                updated.put(obj);
            } else {
                updated.put(elt);
            }
        }
        sp.edit().putString("memos_json", updated.toString()).apply();
    }
}

