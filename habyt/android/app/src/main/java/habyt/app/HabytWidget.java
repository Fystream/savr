package habyt.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.view.View;
import android.widget.RemoteViews;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Home-screen widget: shows today's habits and lets you tick them.
 * The app writes a snapshot to Capacitor Preferences ("widget"); ticks made here are
 * queued in "widget_ticks" and applied by the app the next time it opens.
 */
public class HabytWidget extends AppWidgetProvider {
    static final String PREFS = "CapacitorStorage";
    static final String ACTION_TOGGLE = "habyt.app.TOGGLE";
    static final int ROWS = 4;
    static final int[] ROW = {R.id.row0, R.id.row1, R.id.row2, R.id.row3};
    static final int[] BG = {R.id.bg0, R.id.bg1, R.id.bg2, R.id.bg3};
    static final int[] CK = {R.id.ck0, R.id.ck1, R.id.ck2, R.id.ck3};
    static final int[] NAME = {R.id.name0, R.id.name1, R.id.name2, R.id.name3};

    static class Item { String id; String name; boolean done; }

    static String today() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    /** Monday = 0 ... Sunday = 6, matching the app. */
    static int weekday() {
        int d = Calendar.getInstance().get(Calendar.DAY_OF_WEEK); // Sunday = 1
        return (d + 5) % 7;
    }

    static JSONArray readTicks(SharedPreferences p) {
        try { return new JSONArray(p.getString("widget_ticks", "[]")); } catch (Exception e) { return new JSONArray(); }
    }

    static List<Item> todayItems(Context ctx, boolean[] pausedOut) {
        List<Item> out = new ArrayList<>();
        SharedPreferences p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String t = today();
        int wd = weekday();
        try {
            JSONObject snap = new JSONObject(p.getString("widget", "{}"));
            if (snap.optBoolean("paused", false)) { pausedOut[0] = true; return out; }
            boolean sameDay = t.equals(snap.optString("date", ""));
            JSONArray items = snap.optJSONArray("items");
            if (items == null) return out;
            for (int i = 0; i < items.length(); i++) {
                JSONObject o = items.getJSONObject(i);
                if (o.optString("created", "").compareTo(t) > 0) continue;
                JSONArray days = o.optJSONArray("days");
                boolean due = false;
                if (days != null) for (int k = 0; k < days.length(); k++) if (days.optInt(k, -1) == wd) due = true;
                if (!due) continue;
                Item it = new Item();
                it.id = o.optString("id");
                it.name = o.optString("name");
                it.done = sameDay && o.optBoolean("done", false);
                out.add(it);
            }
            JSONArray ticks = readTicks(p);
            for (int i = 0; i < ticks.length(); i++) {
                JSONObject e = ticks.getJSONObject(i);
                if (!t.equals(e.optString("d"))) continue;
                for (Item it : out) if (it.id.equals(e.optString("id"))) it.done = e.optBoolean("on");
            }
        } catch (Exception ignored) { }
        return out;
    }

    static int accent(Context ctx) {
        try {
            JSONObject snap = new JSONObject(ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("widget", "{}"));
            return Color.parseColor(snap.optString("acc", "#4C6FFF"));
        } catch (Exception e) { return Color.parseColor("#4C6FFF"); }
    }

    static void updateAll(Context ctx) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, HabytWidget.class));
        if (ids != null && ids.length > 0) draw(ctx, mgr, ids);
    }

    static void draw(Context ctx, AppWidgetManager mgr, int[] ids) {
        boolean[] paused = {false};
        List<Item> items = todayItems(ctx, paused);
        int acc = accent(ctx);
        int ring = ctx.getResources().getColor(R.color.w_ring, null);
        int done = 0;
        for (Item it : items) if (it.done) done++;

        for (int wid : ids) {
            RemoteViews v = new RemoteViews(ctx.getPackageName(), R.layout.widget_habyt);
            Intent open = ctx.getPackageManager().getLaunchIntentForPackage(ctx.getPackageName());
            if (open != null) {
                PendingIntent pi = PendingIntent.getActivity(ctx, 0, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                v.setOnClickPendingIntent(R.id.header, pi);
                v.setOnClickPendingIntent(R.id.empty, pi);
                v.setOnClickPendingIntent(R.id.more, pi);
            }
            if (paused[0]) {
                v.setTextViewText(R.id.count, "");
                v.setTextViewText(R.id.empty, "Paused. Your streaks are safe.");
            } else if (items.isEmpty()) {
                v.setTextViewText(R.id.count, "");
                v.setTextViewText(R.id.empty, "Nothing scheduled today. Rest is part of it.");
            } else {
                v.setTextViewText(R.id.count, done == items.size() ? "All done" : done + " of " + items.size());
                v.setTextViewText(R.id.empty, "");
            }
            v.setViewVisibility(R.id.empty, (paused[0] || items.isEmpty()) ? View.VISIBLE : View.GONE);

            for (int i = 0; i < ROWS; i++) {
                if (paused[0] || i >= items.size()) { v.setViewVisibility(ROW[i], View.GONE); continue; }
                Item it = items.get(i);
                v.setViewVisibility(ROW[i], View.VISIBLE);
                v.setTextViewText(NAME[i], it.name);
                v.setImageViewResource(BG[i], it.done ? R.drawable.w_dot : R.drawable.w_ring);
                v.setInt(BG[i], "setColorFilter", it.done ? acc : ring);
                v.setViewVisibility(CK[i], it.done ? View.VISIBLE : View.GONE);
                Intent tg = new Intent(ctx, HabytWidget.class);
                tg.setAction(ACTION_TOGGLE);
                tg.putExtra("id", it.id);
                tg.putExtra("on", !it.done);
                PendingIntent pt = PendingIntent.getBroadcast(ctx, 100 + i, tg, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                v.setOnClickPendingIntent(ROW[i], pt);
            }
            int extra = paused[0] ? 0 : items.size() - ROWS;
            v.setViewVisibility(R.id.more, extra > 0 ? View.VISIBLE : View.GONE);
            if (extra > 0) v.setTextViewText(R.id.more, "+" + extra + " more in Habyt");
            mgr.updateAppWidget(wid, v);
        }
    }

    @Override
    public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        draw(ctx, mgr, ids);
    }

    @Override
    public void onReceive(Context ctx, Intent intent) {
        super.onReceive(ctx, intent);
        if (!ACTION_TOGGLE.equals(intent.getAction())) return;
        String id = intent.getStringExtra("id");
        boolean on = intent.getBooleanExtra("on", true);
        if (id == null) return;
        SharedPreferences p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        try {
            JSONArray ticks = readTicks(p);
            JSONObject e = new JSONObject();
            e.put("d", today());
            e.put("id", id);
            e.put("on", on);
            ticks.put(e);
            p.edit().putString("widget_ticks", ticks.toString()).apply();
        } catch (Exception ignored) { }
        updateAll(ctx);
    }
}
