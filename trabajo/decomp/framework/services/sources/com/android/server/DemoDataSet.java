package com.android.server;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.res.AssetManager;
import android.net.Uri;
import android.os.Environment;
import android.provider.Contacts;
import android.provider.MediaStore;
import android.provider.Settings;
import android.util.Log;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.InputStream;
import java.io.OutputStream;

/* loaded from: classes.dex */
public class DemoDataSet {
    private static final String LOG_TAG = "DemoDataSet";
    private ContentResolver mContentResolver;

    public final void add(Context context) {
        this.mContentResolver = context.getContentResolver();
        this.mContentResolver.delete(Contacts.People.CONTENT_URI, null, null);
        addDefaultData();
        addDefaultImages();
    }

    private final void addDefaultImages() {
        File rootDirectory = Environment.getRootDirectory();
        String[] files = new File(rootDirectory, "images").list();
        int count = files.length;
        if (count != 0) {
            for (String name : files) {
                String path = rootDirectory + "/" + name;
                try {
                    MediaStore.Images.Media.insertImage(this.mContentResolver, path, name, (String) null);
                } catch (FileNotFoundException e) {
                    Log.e(LOG_TAG, "Failed to import image " + path, e);
                }
            }
            return;
        }
        Log.i(LOG_TAG, "addDefaultImages: no images found!");
    }

    private final void addDefaultData() {
        Log.i(LOG_TAG, "Adding default data...");
        Intent intent = new Intent("android.intent.action.CALL", Uri.fromParts("voicemail", "", null));
        addShortcut("1", intent);
    }

    private final Uri addImage(String name, Uri file) {
        int count;
        ContentValues imagev = new ContentValues();
        imagev.put("name", name);
        AssetManager ass = AssetManager.getSystem();
        try {
            InputStream in = ass.open(file.toString());
            Uri url = this.mContentResolver.insert(MediaStore.Images.Media.INTERNAL_CONTENT_URI, imagev);
            OutputStream out = this.mContentResolver.openOutputStream(url);
            byte[] buf = new byte[8192];
            do {
                count = in.read(buf, 0, 8192);
                if (count > 0) {
                    out.write(buf, 0, count);
                }
            } while (count > 0);
            return url;
        } catch (Exception e) {
            Log.e(LOG_TAG, "Failed to insert image '" + file + "'", e);
            return null;
        }
    }

    private final Uri addShortcut(String shortcut, Intent intent) {
        return Settings.Bookmarks.add(this.mContentResolver, intent, (String) null, (String) null, shortcut != null ? shortcut.charAt(0) : (char) 0, 0);
    }
}
