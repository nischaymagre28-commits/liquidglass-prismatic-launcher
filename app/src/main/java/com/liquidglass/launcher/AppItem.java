package com.liquidglass.launcher;

import android.graphics.Bitmap;

import java.util.ArrayList;
import java.util.List;

/**
 * Represents either an installed application or a glass folder on the home screen.
 */
public class AppItem {
    public static final int TYPE_APP = 0;
    public static final int TYPE_FOLDER = 1;

    public final int type;
    public final String id;          // packageName/activityName or folder_<uuid>
    public String label;
    public final String packageName;
    public final String className;
    public final List<AppItem> children = new ArrayList<>();
    public Bitmap cachedGlassIcon;
    public String cachedIconKey;

    public static AppItem forApp(String pkg, String cls, String label) {
        String key = pkg + "/" + cls;
        return new AppItem(TYPE_APP, key, label, pkg, cls);
    }

    public static AppItem forFolder(String folderId, String name) {
        return new AppItem(TYPE_FOLDER, folderId, name, "", "");
    }

    private AppItem(int type, String id, String label, String pkg, String cls) {
        this.type = type;
        this.id = id;
        this.label = label != null ? label : "";
        this.packageName = pkg != null ? pkg : "";
        this.className = cls != null ? cls : "";
    }

    public boolean isFolder() {
        return type == TYPE_FOLDER;
    }
}
