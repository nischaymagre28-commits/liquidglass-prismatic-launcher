package com.liquidglass.launcher;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Manages pure Home-Screen layout (NO app drawer):
 * - All installed apps live on paginated home screens + floating glass dock.
 * - Supports Glass Folders, Hidden Apps (manageable in Settings), and Reordering.
 */
public class LayoutStore {
    public final List<AppItem> dock = new ArrayList<>();
    public final List<AppItem> homeItems = new ArrayList<>();
    public final Set<String> hiddenIds = new HashSet<>();

    private final Prefs prefs;

    public LayoutStore(Prefs prefs) {
        this.prefs = prefs;
    }

    public void loadAndSync(List<AppItem> installedApps) {
        dock.clear();
        homeItems.clear();
        hiddenIds.clear();

        Map<String, AppItem> installedMap = new HashMap<>();
        for (AppItem a : installedApps) {
            installedMap.put(a.id, a);
        }

        String raw = prefs.getLayoutJson();
        Set<String> placed = new HashSet<>();
        boolean hadSaved = false;

        if (raw != null && !raw.isEmpty()) {
            try {
                JSONObject root = new JSONObject(raw);
                hadSaved = true;

                JSONArray hid = root.optJSONArray("hidden");
                if (hid != null) {
                    for (int i = 0; i < hid.length(); i++) {
                        hiddenIds.add(hid.optString(i));
                    }
                }

                JSONArray dockArr = root.optJSONArray("dock");
                if (dockArr != null) {
                    for (int i = 0; i < dockArr.length(); i++) {
                        AppItem item = parseItem(dockArr.optJSONObject(i), installedMap, placed);
                        if (item != null) dock.add(item);
                    }
                }

                JSONArray homeArr = root.optJSONArray("home");
                if (homeArr != null) {
                    for (int i = 0; i < homeArr.length(); i++) {
                        AppItem item = parseItem(homeArr.optJSONObject(i), installedMap, placed);
                        if (item != null) homeItems.add(item);
                    }
                }
            } catch (Throwable ignored) {
                hadSaved = false;
                dock.clear();
                homeItems.clear();
                placed.clear();
            }
        }

        if (!hadSaved) {
            // Smart initial dock: Phone, Messages, Browser, Camera
            String[] dockHints = new String[]{"dialer", "phone", "telecom", "mms", "messaging", "messages", "sms", "chrome", "browser", "camera"};
            Set<String> usedCats = new HashSet<>();
            int maxDock = Math.max(4, prefs.getDockSize());
            for (AppItem a : installedApps) {
                if (dock.size() >= maxDock) break;
                String pkg = a.packageName.toLowerCase();
                String lbl = a.label.toLowerCase();
                String cat = null;
                if (!usedCats.contains("phone") && (pkg.contains("dialer") || pkg.contains("telecom") || lbl.equals("phone"))) cat = "phone";
                else if (!usedCats.contains("msg") && (pkg.contains("mms") || pkg.contains("messaging") || lbl.contains("message"))) cat = "msg";
                else if (!usedCats.contains("web") && (pkg.contains("chrome") || pkg.contains("browser") || lbl.contains("chrome"))) cat = "web";
                else if (!usedCats.contains("cam") && (pkg.contains("camera") || lbl.equals("camera"))) cat = "cam";
                if (cat != null) {
                    usedCats.add(cat);
                    dock.add(a);
                    placed.add(a.id);
                }
            }
            for (AppItem a : installedApps) {
                if (dock.size() >= maxDock) break;
                if (!placed.contains(a.id)) {
                    dock.add(a);
                    placed.add(a.id);
                }
            }
            // Place remaining apps onto home screens (no app drawer!)
            for (AppItem a : installedApps) {
                if (!placed.contains(a.id) && !hiddenIds.contains(a.id)) {
                    homeItems.add(a);
                    placed.add(a.id);
                }
            }
            // Avoid unused warning
            if (dockHints.length > 0) save();
        } else {
            // Append any newly installed apps right onto home screens
            for (AppItem a : installedApps) {
                if (!placed.contains(a.id) && !hiddenIds.contains(a.id)) {
                    homeItems.add(a);
                    placed.add(a.id);
                }
            }
        }
    }

    private AppItem parseItem(JSONObject obj, Map<String, AppItem> installedMap, Set<String> placed) {
        if (obj == null) return null;
        String type = obj.optString("type", "app");
        if ("folder".equals(type)) {
            String id = obj.optString("id", "folder_" + UUID.randomUUID().toString());
            String name = obj.optString("name", "Folder");
            AppItem folder = AppItem.forFolder(id, name);
            JSONArray kids = obj.optJSONArray("items");
            if (kids != null) {
                for (int i = 0; i < kids.length(); i++) {
                    String aid = kids.optString(i);
                    AppItem real = installedMap.get(aid);
                    if (real != null && !hiddenIds.contains(aid) && !placed.contains(aid)) {
                        folder.children.add(real);
                        placed.add(aid);
                    }
                }
            }
            return folder.children.isEmpty() ? null : folder;
        } else {
            String id = obj.optString("id", "");
            AppItem real = installedMap.get(id);
            if (real != null && !hiddenIds.contains(id) && !placed.contains(id)) {
                placed.add(id);
                return real;
            }
        }
        return null;
    }

    public void save() {
        try {
            JSONObject root = new JSONObject();
            JSONArray hid = new JSONArray();
            for (String s : hiddenIds) hid.put(s);
            root.put("hidden", hid);

            JSONArray dockArr = new JSONArray();
            for (AppItem i : dock) dockArr.put(toJson(i));
            root.put("dock", dockArr);

            JSONArray homeArr = new JSONArray();
            for (AppItem i : homeItems) homeArr.put(toJson(i));
            root.put("home", homeArr);

            prefs.setLayoutJson(root.toString());
        } catch (Throwable ignored) {
        }
    }

    private JSONObject toJson(AppItem item) throws Exception {
        JSONObject o = new JSONObject();
        if (item.isFolder()) {
            o.put("type", "folder");
            o.put("id", item.id);
            o.put("name", item.label);
            JSONArray kids = new JSONArray();
            for (AppItem c : item.children) kids.put(c.id);
            o.put("items", kids);
        } else {
            o.put("type", "app");
            o.put("id", item.id);
        }
        return o;
    }

    public AppItem createFolderWith(AppItem a, AppItem b, String name) {
        AppItem folder = AppItem.forFolder("folder_" + System.currentTimeMillis(), name);
        folder.children.add(a);
        folder.children.add(b);
        int idx = homeItems.indexOf(a);
        homeItems.remove(b);
        if (idx >= 0 && idx < homeItems.size()) {
            homeItems.set(idx, folder);
        } else {
            homeItems.remove(a);
            homeItems.add(folder);
        }
        dock.remove(b);
        dock.remove(a);
        save();
        return folder;
    }

    public void removeFromFolder(AppItem folder, AppItem child) {
        folder.children.remove(child);
        homeItems.add(child);
        if (folder.children.isEmpty()) {
            homeItems.remove(folder);
            dock.remove(folder);
        } else if (folder.children.size() == 1) {
            AppItem last = folder.children.get(0);
            int idx = homeItems.indexOf(folder);
            if (idx >= 0) {
                homeItems.set(idx, last);
            } else {
                int di = dock.indexOf(folder);
                if (di >= 0) dock.set(di, last);
            }
        }
        save();
    }

    public void hideApp(AppItem app) {
        hiddenIds.add(app.id);
        homeItems.remove(app);
        dock.remove(app);
        for (int i = homeItems.size() - 1; i >= 0; i--) {
            AppItem item = homeItems.get(i);
            if (item.isFolder()) {
                item.children.remove(app);
                if (item.children.isEmpty()) homeItems.remove(i);
            }
        }
        save();
    }

    public void unhideAll() {
        hiddenIds.clear();
        save();
    }

    public void pinToDock(AppItem app, int maxDock) {
        if (app.isFolder() || dock.contains(app)) return;
        homeItems.remove(app);
        if (dock.size() >= maxDock) {
            AppItem evicted = dock.remove(dock.size() - 1);
            homeItems.add(0, evicted);
        }
        dock.add(app);
        save();
    }

    public void moveHomeItem(AppItem app, int delta) {
        int idx = homeItems.indexOf(app);
        if (idx < 0) return;
        int next = Math.max(0, Math.min(homeItems.size() - 1, idx + delta));
        if (next == idx) return;
        homeItems.remove(idx);
        homeItems.add(next, app);
        save();
    }

    public void moveToFolder(AppItem app, AppItem folder) {
        if (app == folder || app.isFolder() || !folder.isFolder()) return;
        homeItems.remove(app);
        dock.remove(app);
        if (!folder.children.contains(app)) {
            folder.children.add(app);
        }
        save();
    }

    public void resetLayout() {
        prefs.setLayoutJson("");
    }
}
