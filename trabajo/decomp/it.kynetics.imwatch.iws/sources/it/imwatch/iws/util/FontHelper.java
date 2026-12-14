package it.imwatch.iws.util;

import android.content.Context;
import android.graphics.Typeface;
import android.util.Log;
import it.imwatch.common.util.DebugHelper;
import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Set;

/* loaded from: classes.dex */
public class FontHelper {
    private static final String TAG = FontHelper.class.getSimpleName();
    private static final boolean DEBUG = DebugHelper.isDebug();
    private static final boolean VERBOSE = DebugHelper.isVerboseDebug();
    private static final HashMap<String, Typeface> mFontsCache = new HashMap<>();

    public static String getCachedFontName(Typeface typeface) {
        Collection<Typeface> values;
        String str;
        int i = 0;
        synchronized (mFontsCache) {
            values = mFontsCache.values();
        }
        Iterator<Typeface> it2 = values.iterator();
        while (it2.hasNext()) {
            if (it2.next().equals(typeface)) {
                if (VERBOSE) {
                    Log.v(TAG, "Memcache HIT for Typeface \"" + typeface + "\".");
                }
                synchronized (mFontsCache) {
                    str = (String) mFontsCache.keySet().toArray()[i];
                }
                return str;
            }
            i++;
        }
        if (VERBOSE) {
            Log.v(TAG, "Memcache MISS for Typeface \"" + typeface + "\".");
        }
        return null;
    }

    public static Typeface getFont(Context context, String str) {
        Typeface typeface;
        if (isFontCached(str)) {
            if (DEBUG) {
                Log.d(TAG, "Loading font \"" + str + "\" from memcache...");
            }
            synchronized (mFontsCache) {
                typeface = mFontsCache.get(str);
            }
            return typeface;
        }
        if (context == null) {
            Log.w(TAG, "Trying to load a font using a null Context, operation aborted.");
            return null;
        }
        Typeface createFromAsset = Typeface.createFromAsset(context.getAssets(), str);
        if (createFromAsset == null) {
            Log.w(TAG, "Font \"" + str + "\" not found or corrupted!");
            return createFromAsset;
        }
        if (DEBUG) {
            Log.i(TAG, "Font \"" + str + "\" successfully loaded. Adding to memcache...");
        }
        synchronized (mFontsCache) {
            mFontsCache.put(str, createFromAsset);
        }
        return createFromAsset;
    }

    public static Typeface getRobotoBold(Context context) {
        Typeface font = getFont(context, "Roboto-Bold.ttf");
        if (font != null) {
            return font;
        }
        Log.w(TAG, "Roboto Bold font not found; falling back to system's default bold font");
        return Typeface.DEFAULT_BOLD;
    }

    public static Typeface getRobotoRegular(Context context) {
        Typeface font = getFont(context, "Roboto-Regular.ttf");
        if (font != null) {
            return font;
        }
        Log.w(TAG, "Roboto Regular font not found; falling back to system's default font");
        return Typeface.DEFAULT;
    }

    public static boolean isFontCached(String str) {
        Set<String> keySet;
        synchronized (mFontsCache) {
            keySet = mFontsCache.keySet();
        }
        Iterator<String> it2 = keySet.iterator();
        while (it2.hasNext()) {
            if (it2.next().equals(str)) {
                if (VERBOSE) {
                    Log.v(TAG, "Memcache HIT for font \"" + str + "\".");
                }
                return true;
            }
        }
        if (VERBOSE) {
            Log.v(TAG, "Memcache MISS for font \"" + str + "\".");
        }
        return false;
    }

    public static String putFontInCache(String str, Typeface typeface) {
        if (typeface == null) {
            Log.w(TAG, "Tried adding a null font to memcache.");
            return null;
        }
        String cachedFontName = getCachedFontName(typeface);
        if (cachedFontName != null) {
            return cachedFontName;
        }
        if (str == null || str.length() == 0) {
            Log.w(TAG, "Tried adding a font to memcache with a null or empty name.");
            return null;
        }
        if (VERBOSE) {
            Log.d(TAG, "Putting font \"" + str + "\" into memcache");
        }
        synchronized (mFontsCache) {
            mFontsCache.put(str, typeface);
        }
        return str;
    }
}
