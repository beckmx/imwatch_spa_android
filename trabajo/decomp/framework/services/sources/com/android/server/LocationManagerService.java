package com.android.server;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.ContentQueryMap;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.database.Cursor;
import android.location.Address;
import android.location.IGeocodeProvider;
import android.location.IGpsStatusListener;
import android.location.IGpsStatusProvider;
import android.location.ILocationListener;
import android.location.ILocationManager;
import android.location.ILocationProvider;
import android.location.Location;
import android.os.Binder;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Message;
import android.os.PowerManager;
import android.os.Process;
import android.os.RemoteException;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.Log;
import android.util.PrintWriterPrinter;
import com.android.internal.location.GpsLocationProvider;
import com.android.internal.location.LocationProviderProxy;
import com.android.internal.location.MockProvider;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileDescriptor;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Observable;
import java.util.Observer;
import java.util.Set;
import java.util.regex.Pattern;

/* loaded from: classes.dex */
public class LocationManagerService extends ILocationManager.Stub implements Runnable {
    private static final String ACCESS_COARSE_LOCATION = "android.permission.ACCESS_COARSE_LOCATION";
    private static final String ACCESS_FINE_LOCATION = "android.permission.ACCESS_FINE_LOCATION";
    private static final String ACCESS_LOCATION_EXTRA_COMMANDS = "android.permission.ACCESS_LOCATION_EXTRA_COMMANDS";
    private static final String ACCESS_MOCK_LOCATION = "android.permission.ACCESS_MOCK_LOCATION";
    private static final String INSTALL_LOCATION_PROVIDER = "android.permission.INSTALL_LOCATION_PROVIDER";
    private static final long MAX_TIME_FOR_WAKE_LOCK = 60000;
    private static final int MESSAGE_LOCATION_CHANGED = 1;
    private static final long MIN_LAST_KNOWN_LOCATION_TIME = 60000;
    private static final String TAG = "LocationManagerService";
    private static final String WAKELOCK_KEY = "LocationManagerService";
    private final Context mContext;
    private IGeocodeProvider mGeocodeProvider;
    LocationProviderProxy mGpsLocationProvider;
    private IGpsStatusProvider mGpsStatusProvider;
    private LocationWorkerHandler mLocationHandler;
    LocationProviderProxy mNetworkLocationProvider;
    private int mPendingBroadcasts;
    private ContentQueryMap mSettings;
    private static final Pattern PATTERN_COMMA = Pattern.compile(",");
    private static final boolean LOCAL_LOGV = false;
    private static boolean sProvidersLoaded = LOCAL_LOGV;
    private HashMap<String, Long> mLastWriteTime = new HashMap<>();
    private final Set<String> mEnabledProviders = new HashSet();
    private final Set<String> mDisabledProviders = new HashSet();
    private final HashMap<String, MockProvider> mMockProviders = new HashMap<>();
    private PowerManager.WakeLock mWakeLock = null;
    private final HashMap<Object, Receiver> mReceivers = new HashMap<>();
    private final ArrayList<LocationProviderProxy> mProviders = new ArrayList<>();
    private final HashMap<String, LocationProviderProxy> mProvidersByName = new HashMap<>();
    private final Object mLock = new Object();
    private final HashMap<String, ArrayList<UpdateRecord>> mRecordsByProvider = new HashMap<>();
    private Receiver mProximityReceiver = null;
    private ILocationListener mProximityListener = null;
    private HashMap<PendingIntent, ProximityAlert> mProximityAlerts = new HashMap<>();
    private HashSet<ProximityAlert> mProximitiesEntered = new HashSet<>();
    private HashMap<String, Location> mLastKnownLocation = new HashMap<>();
    private int mNetworkState = 1;
    private final BroadcastReceiver mBroadcastReceiver = new BroadcastReceiver() { // from class: com.android.server.LocationManagerService.1
        @Override // android.content.BroadcastReceiver
        public void onReceive(Context context, Intent intent) {
            String action = intent.getAction();
            if (action.equals("android.intent.action.PACKAGE_REMOVED") || action.equals("android.intent.action.PACKAGE_RESTARTED")) {
                synchronized (LocationManagerService.this.mLock) {
                    int uid = intent.getIntExtra("android.intent.extra.UID", -1);
                    if (uid >= 0) {
                        ArrayList<Receiver> removedRecs = null;
                        for (ArrayList<UpdateRecord> i : LocationManagerService.this.mRecordsByProvider.values()) {
                            for (int j = i.size() - 1; j >= 0; j--) {
                                UpdateRecord ur = i.get(j);
                                if (ur.mReceiver.isPendingIntent() && ur.mUid == uid) {
                                    if (removedRecs == null) {
                                        removedRecs = new ArrayList<>();
                                    }
                                    if (!removedRecs.contains(ur.mReceiver)) {
                                        removedRecs.add(ur.mReceiver);
                                    }
                                }
                            }
                        }
                        ArrayList<ProximityAlert> removedAlerts = null;
                        for (ProximityAlert i2 : LocationManagerService.this.mProximityAlerts.values()) {
                            if (i2.mUid == uid) {
                                if (removedAlerts == null) {
                                    removedAlerts = new ArrayList<>();
                                }
                                if (!removedAlerts.contains(i2)) {
                                    removedAlerts.add(i2);
                                }
                            }
                        }
                        if (removedRecs != null) {
                            for (int i3 = removedRecs.size() - 1; i3 >= 0; i3--) {
                                LocationManagerService.this.removeUpdatesLocked(removedRecs.get(i3));
                            }
                        }
                        if (removedAlerts != null) {
                            for (int i4 = removedAlerts.size() - 1; i4 >= 0; i4--) {
                                LocationManagerService.this.removeProximityAlertLocked(removedAlerts.get(i4).mIntent);
                            }
                        }
                    }
                }
                return;
            }
            if (action.equals("android.net.conn.CONNECTIVITY_CHANGE")) {
                boolean noConnectivity = intent.getBooleanExtra("noConnectivity", LocationManagerService.LOCAL_LOGV);
                if (!noConnectivity) {
                    LocationManagerService.this.mNetworkState = 2;
                } else {
                    LocationManagerService.this.mNetworkState = 1;
                }
                synchronized (LocationManagerService.this.mLock) {
                    for (int i5 = LocationManagerService.this.mProviders.size() - 1; i5 >= 0; i5--) {
                        LocationProviderProxy provider = (LocationProviderProxy) LocationManagerService.this.mProviders.get(i5);
                        if (provider.requiresNetwork()) {
                            provider.updateNetworkState(LocationManagerService.this.mNetworkState);
                        }
                    }
                }
            }
        }
    };

    private final class Receiver implements IBinder.DeathRecipient, PendingIntent.OnFinished {
        final Object mKey;
        final ILocationListener mListener;
        int mPendingBroadcasts;
        final PendingIntent mPendingIntent;
        final HashMap<String, UpdateRecord> mUpdateRecords;

        Receiver(ILocationListener listener) {
            this.mUpdateRecords = new HashMap<>();
            this.mListener = listener;
            this.mPendingIntent = null;
            this.mKey = listener.asBinder();
        }

        Receiver(PendingIntent intent) {
            this.mUpdateRecords = new HashMap<>();
            this.mPendingIntent = intent;
            this.mListener = null;
            this.mKey = intent;
        }

        public boolean equals(Object otherObj) {
            return otherObj instanceof Receiver ? this.mKey.equals(((Receiver) otherObj).mKey) : LocationManagerService.LOCAL_LOGV;
        }

        public int hashCode() {
            return this.mKey.hashCode();
        }

        public String toString() {
            return this.mListener != null ? "Receiver{" + Integer.toHexString(System.identityHashCode(this)) + " Listener " + this.mKey + "}" : "Receiver{" + Integer.toHexString(System.identityHashCode(this)) + " Intent " + this.mKey + "}";
        }

        public boolean isListener() {
            if (this.mListener != null) {
                return true;
            }
            return LocationManagerService.LOCAL_LOGV;
        }

        public boolean isPendingIntent() {
            if (this.mPendingIntent != null) {
                return true;
            }
            return LocationManagerService.LOCAL_LOGV;
        }

        public ILocationListener getListener() {
            if (this.mListener != null) {
                return this.mListener;
            }
            throw new IllegalStateException("Request for non-existent listener");
        }

        public PendingIntent getPendingIntent() {
            if (this.mPendingIntent != null) {
                return this.mPendingIntent;
            }
            throw new IllegalStateException("Request for non-existent intent");
        }

        public boolean callStatusChangedLocked(String provider, int status, Bundle extras) {
            if (this.mListener != null) {
                try {
                    synchronized (this) {
                        this.mListener.onStatusChanged(provider, status, extras);
                        if (this.mListener != LocationManagerService.this.mProximityListener) {
                            incrementPendingBroadcastsLocked();
                        }
                    }
                } catch (RemoteException e) {
                    return LocationManagerService.LOCAL_LOGV;
                }
            } else {
                Intent statusChanged = new Intent();
                statusChanged.putExtras(extras);
                statusChanged.putExtra("status", status);
                try {
                    synchronized (this) {
                        this.mPendingIntent.send(LocationManagerService.this.mContext, 0, statusChanged, this, LocationManagerService.this.mLocationHandler);
                        incrementPendingBroadcastsLocked();
                    }
                } catch (PendingIntent.CanceledException e2) {
                    return LocationManagerService.LOCAL_LOGV;
                }
            }
            return true;
        }

        public boolean callLocationChangedLocked(Location location) {
            if (this.mListener != null) {
                try {
                    synchronized (this) {
                        this.mListener.onLocationChanged(location);
                        if (this.mListener != LocationManagerService.this.mProximityListener) {
                            incrementPendingBroadcastsLocked();
                        }
                    }
                } catch (RemoteException e) {
                    return LocationManagerService.LOCAL_LOGV;
                }
            } else {
                Intent locationChanged = new Intent();
                locationChanged.putExtra("location", location);
                try {
                    synchronized (this) {
                        this.mPendingIntent.send(LocationManagerService.this.mContext, 0, locationChanged, this, LocationManagerService.this.mLocationHandler);
                        incrementPendingBroadcastsLocked();
                    }
                } catch (PendingIntent.CanceledException e2) {
                    return LocationManagerService.LOCAL_LOGV;
                }
            }
            return true;
        }

        public boolean callProviderEnabledLocked(String provider, boolean enabled) {
            if (this.mListener != null) {
                try {
                    synchronized (this) {
                        if (enabled) {
                            this.mListener.onProviderEnabled(provider);
                        } else {
                            this.mListener.onProviderDisabled(provider);
                        }
                        if (this.mListener != LocationManagerService.this.mProximityListener) {
                            incrementPendingBroadcastsLocked();
                        }
                    }
                } catch (RemoteException e) {
                    return LocationManagerService.LOCAL_LOGV;
                }
            } else {
                Intent providerIntent = new Intent();
                providerIntent.putExtra("providerEnabled", enabled);
                try {
                    synchronized (this) {
                        this.mPendingIntent.send(LocationManagerService.this.mContext, 0, providerIntent, this, LocationManagerService.this.mLocationHandler);
                        incrementPendingBroadcastsLocked();
                    }
                } catch (PendingIntent.CanceledException e2) {
                    return LocationManagerService.LOCAL_LOGV;
                }
            }
            return true;
        }

        @Override // android.os.IBinder.DeathRecipient
        public void binderDied() {
            synchronized (LocationManagerService.this.mLock) {
                LocationManagerService.this.removeUpdatesLocked(this);
            }
            synchronized (this) {
                if (this.mPendingBroadcasts > 0) {
                    LocationManagerService.this.decrementPendingBroadcasts();
                    this.mPendingBroadcasts = 0;
                }
            }
        }

        @Override // android.app.PendingIntent.OnFinished
        public void onSendFinished(PendingIntent pendingIntent, Intent intent, int resultCode, String resultData, Bundle resultExtras) {
            synchronized (this) {
                decrementPendingBroadcastsLocked();
            }
        }

        private void incrementPendingBroadcastsLocked() {
            int i = this.mPendingBroadcasts;
            this.mPendingBroadcasts = i + 1;
            if (i == 0) {
                LocationManagerService.this.incrementPendingBroadcasts();
            }
        }

        /* JADX INFO: Access modifiers changed from: private */
        public void decrementPendingBroadcastsLocked() {
            int i = this.mPendingBroadcasts - 1;
            this.mPendingBroadcasts = i;
            if (i == 0) {
                LocationManagerService.this.decrementPendingBroadcasts();
            }
        }
    }

    public void locationCallbackFinished(ILocationListener listener) {
        Receiver receiver = getReceiver(listener);
        if (receiver != null) {
            synchronized (receiver) {
                long identity = Binder.clearCallingIdentity();
                receiver.decrementPendingBroadcastsLocked();
                Binder.restoreCallingIdentity(identity);
            }
        }
    }

    private final class SettingsObserver implements Observer {
        private SettingsObserver() {
        }

        @Override // java.util.Observer
        public void update(Observable o, Object arg) {
            synchronized (LocationManagerService.this.mLock) {
                LocationManagerService.this.updateProvidersLocked();
            }
        }
    }

    private Location readLastKnownLocationLocked(String provider) {
        NumberFormatException nfe;
        File f;
        String s = null;
        try {
            f = new File("/data/system/location/location." + provider);
        } catch (IOException e) {
            Log.w("LocationManagerService", "Unable to read last known location", e);
        }
        if (!f.exists()) {
            return null;
        }
        BufferedReader reader = new BufferedReader(new FileReader(f), 256);
        s = reader.readLine();
        if (s == null) {
            return null;
        }
        try {
            String[] tokens = PATTERN_COMMA.split(s);
            int idx = 0 + 1;
            long time = Long.parseLong(tokens[0]);
            int idx2 = idx + 1;
            double latitude = Double.parseDouble(tokens[idx]);
            int idx3 = idx2 + 1;
            double longitude = Double.parseDouble(tokens[idx2]);
            int idx4 = idx3 + 1;
            double altitude = Double.parseDouble(tokens[idx3]);
            int idx5 = idx4 + 1;
            float bearing = Float.parseFloat(tokens[idx4]);
            int i = idx5 + 1;
            float speed = Float.parseFloat(tokens[idx5]);
            Location location = new Location(provider);
            try {
                location.setTime(time);
                location.setLatitude(latitude);
                location.setLongitude(longitude);
                location.setAltitude(altitude);
                location.setBearing(bearing);
                location.setSpeed(speed);
                return location;
            } catch (NumberFormatException e2) {
                nfe = e2;
                Log.e("LocationManagerService", "NumberFormatException reading last known location", nfe);
                return null;
            }
        } catch (NumberFormatException e3) {
            nfe = e3;
        }
    }

    /* JADX WARN: Unsupported multi-entry loop pattern (BACK_EDGE: B:39:0x00d9 -> B:15:0x001b). Please report as a decompilation issue!!! */
    /* JADX WARN: Unsupported multi-entry loop pattern (BACK_EDGE: B:41:0x00db -> B:15:0x001b). Please report as a decompilation issue!!! */
    /* JADX WARN: Unsupported multi-entry loop pattern (BACK_EDGE: B:44:0x00e1 -> B:15:0x001b). Please report as a decompilation issue!!! */
    private void writeLastKnownLocationLocked(String provider, Location location) {
        IOException e;
        long now = SystemClock.elapsedRealtime();
        Long last = this.mLastWriteTime.get(provider);
        if (last == null || now - last.longValue() >= 60000) {
            this.mLastWriteTime.put(provider, Long.valueOf(now));
            StringBuilder sb = new StringBuilder(100);
            sb.append(location.getTime());
            sb.append(',');
            sb.append(location.getLatitude());
            sb.append(',');
            sb.append(location.getLongitude());
            sb.append(',');
            sb.append(location.getAltitude());
            sb.append(',');
            sb.append(location.getBearing());
            sb.append(',');
            sb.append(location.getSpeed());
            FileWriter writer = null;
            try {
                try {
                    File d = new File("/data/system/location");
                    if (d.exists() || d.mkdirs()) {
                        File f = new File("/data/system/location/location." + provider);
                        FileWriter writer2 = new FileWriter(f);
                        try {
                            writer2.write(sb.toString());
                            if (writer2 != null) {
                                try {
                                    writer2.close();
                                    writer = writer2;
                                } catch (IOException e2) {
                                    Log.w("LocationManagerService", "Exception closing file", e2);
                                    writer = writer2;
                                }
                            } else {
                                writer = writer2;
                            }
                        } catch (IOException e3) {
                            e = e3;
                            writer = writer2;
                            Log.w("LocationManagerService", "Unable to write location", e);
                            if (writer != null) {
                                try {
                                    writer.close();
                                } catch (IOException e4) {
                                    Log.w("LocationManagerService", "Exception closing file", e4);
                                }
                            }
                        } catch (Throwable th) {
                            th = th;
                            writer = writer2;
                            if (writer != null) {
                                try {
                                    writer.close();
                                } catch (IOException e5) {
                                    Log.w("LocationManagerService", "Exception closing file", e5);
                                }
                            }
                            throw th;
                        }
                    } else {
                        Log.w("LocationManagerService", "Unable to create directory to write location");
                        if (0 != 0) {
                            try {
                                writer.close();
                            } catch (IOException e6) {
                                Log.w("LocationManagerService", "Exception closing file", e6);
                            }
                        }
                    }
                } catch (Throwable th2) {
                    th = th2;
                }
            } catch (IOException e7) {
                e = e7;
            }
        }
    }

    private void addProvider(LocationProviderProxy provider) {
        this.mProviders.add(provider);
        this.mProvidersByName.put(provider.getName(), provider);
    }

    private void removeProvider(LocationProviderProxy provider) {
        this.mProviders.remove(provider);
        provider.unlinkProvider();
        this.mProvidersByName.remove(provider.getName());
    }

    private void loadProviders() {
        synchronized (this.mLock) {
            if (!sProvidersLoaded) {
                loadProvidersLocked();
                sProvidersLoaded = true;
            }
        }
    }

    private void loadProvidersLocked() {
        try {
            _loadProvidersLocked();
        } catch (Exception e) {
            Log.e("LocationManagerService", "Exception loading providers:", e);
        }
    }

    private void _loadProvidersLocked() {
        if (GpsLocationProvider.isSupported()) {
            GpsLocationProvider provider = new GpsLocationProvider(this.mContext, this);
            this.mGpsStatusProvider = provider.getGpsStatusProvider();
            LocationProviderProxy proxy = new LocationProviderProxy("gps", provider);
            addProvider(proxy);
            this.mGpsLocationProvider = proxy;
        }
        updateProvidersLocked();
    }

    public LocationManagerService(Context context) {
        this.mContext = context;
        Thread thread = new Thread(null, this, "LocationManagerService");
        thread.start();
    }

    private void initialize() {
        PowerManager powerManager = (PowerManager) this.mContext.getSystemService("power");
        this.mWakeLock = powerManager.newWakeLock(1, "LocationManagerService");
        loadProviders();
        IntentFilter intentFilter = new IntentFilter();
        intentFilter.addAction("android.net.conn.CONNECTIVITY_CHANGE");
        intentFilter.addAction("android.intent.action.PACKAGE_REMOVED");
        intentFilter.addAction("android.intent.action.PACKAGE_RESTARTED");
        this.mContext.registerReceiver(this.mBroadcastReceiver, intentFilter);
        ContentResolver resolver = this.mContext.getContentResolver();
        Cursor settingsCursor = resolver.query(Settings.Secure.CONTENT_URI, null, "(name=?)", new String[]{"location_providers_allowed"}, null);
        this.mSettings = new ContentQueryMap(settingsCursor, "name", true, this.mLocationHandler);
        SettingsObserver settingsObserver = new SettingsObserver();
        this.mSettings.addObserver(settingsObserver);
    }

    @Override // java.lang.Runnable
    public void run() {
        Process.setThreadPriority(10);
        Looper.prepare();
        this.mLocationHandler = new LocationWorkerHandler();
        initialize();
        Looper.loop();
    }

    public void installLocationProvider(String name, ILocationProvider provider) {
        if (this.mContext.checkCallingOrSelfPermission(INSTALL_LOCATION_PROVIDER) != 0) {
            throw new SecurityException("Requires INSTALL_LOCATION_PROVIDER permission");
        }
        synchronized (this.mLock) {
            LocationProviderProxy oldProvider = this.mProvidersByName.get(name);
            if (oldProvider != null) {
                if (oldProvider.isDead()) {
                    Log.d("LocationManagerService", "replacing dead provider");
                    removeProvider(oldProvider);
                } else {
                    throw new IllegalArgumentException("Provider \"" + name + "\" already exists");
                }
            }
            LocationProviderProxy proxy = new LocationProviderProxy(name, provider);
            addProvider(proxy);
            updateProvidersLocked();
            if ("network".equals(name)) {
                this.mNetworkLocationProvider = proxy;
            }
            proxy.updateNetworkState(this.mNetworkState);
        }
    }

    public void installGeocodeProvider(IGeocodeProvider provider) {
        if (this.mContext.checkCallingOrSelfPermission(INSTALL_LOCATION_PROVIDER) != 0) {
            throw new SecurityException("Requires INSTALL_LOCATION_PROVIDER permission");
        }
        this.mGeocodeProvider = provider;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public boolean isAllowedBySettingsLocked(String provider) {
        if (this.mEnabledProviders.contains(provider)) {
            return true;
        }
        if (this.mDisabledProviders.contains(provider)) {
            return LOCAL_LOGV;
        }
        ContentResolver resolver = this.mContext.getContentResolver();
        String allowedProviders = Settings.Secure.getString(resolver, "location_providers_allowed");
        if (allowedProviders == null || !allowedProviders.contains(provider)) {
            return LOCAL_LOGV;
        }
        return true;
    }

    private void checkPermissionsSafe(String provider) {
        if ("gps".equals(provider) && this.mContext.checkCallingOrSelfPermission(ACCESS_FINE_LOCATION) != 0) {
            throw new SecurityException("Requires ACCESS_FINE_LOCATION permission");
        }
        if ("network".equals(provider) && this.mContext.checkCallingOrSelfPermission(ACCESS_FINE_LOCATION) != 0 && this.mContext.checkCallingOrSelfPermission(ACCESS_COARSE_LOCATION) != 0) {
            throw new SecurityException("Requires ACCESS_FINE_LOCATION or ACCESS_COARSE_LOCATION permission");
        }
    }

    private boolean isAllowedProviderSafe(String provider) {
        if ("gps".equals(provider) && this.mContext.checkCallingOrSelfPermission(ACCESS_FINE_LOCATION) != 0) {
            return LOCAL_LOGV;
        }
        if (!"network".equals(provider) || this.mContext.checkCallingOrSelfPermission(ACCESS_FINE_LOCATION) == 0 || this.mContext.checkCallingOrSelfPermission(ACCESS_COARSE_LOCATION) == 0) {
            return true;
        }
        return LOCAL_LOGV;
    }

    public List<String> getAllProviders() {
        List<String> _getAllProvidersLocked;
        try {
            synchronized (this.mLock) {
                _getAllProvidersLocked = _getAllProvidersLocked();
            }
            return _getAllProvidersLocked;
        } catch (SecurityException se) {
            throw se;
        } catch (Exception e) {
            Log.e("LocationManagerService", "getAllProviders got exception:", e);
            return null;
        }
    }

    private List<String> _getAllProvidersLocked() {
        ArrayList<String> out = new ArrayList<>(this.mProviders.size());
        for (int i = this.mProviders.size() - 1; i >= 0; i--) {
            LocationProviderProxy p = this.mProviders.get(i);
            out.add(p.getName());
        }
        return out;
    }

    public List<String> getProviders(boolean enabledOnly) {
        List<String> _getProvidersLocked;
        try {
            synchronized (this.mLock) {
                _getProvidersLocked = _getProvidersLocked(enabledOnly);
            }
            return _getProvidersLocked;
        } catch (SecurityException se) {
            throw se;
        } catch (Exception e) {
            Log.e("LocationManagerService", "getProviders got exception:", e);
            return null;
        }
    }

    private List<String> _getProvidersLocked(boolean enabledOnly) {
        ArrayList<String> out = new ArrayList<>(this.mProviders.size());
        for (int i = this.mProviders.size() - 1; i >= 0; i--) {
            LocationProviderProxy p = this.mProviders.get(i);
            String name = p.getName();
            if (isAllowedProviderSafe(name) && (!enabledOnly || isAllowedBySettingsLocked(name))) {
                out.add(name);
            }
        }
        return out;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void updateProvidersLocked() {
        for (int i = this.mProviders.size() - 1; i >= 0; i--) {
            LocationProviderProxy p = this.mProviders.get(i);
            boolean isEnabled = p.isEnabled();
            String name = p.getName();
            boolean shouldBeEnabled = isAllowedBySettingsLocked(name);
            if (isEnabled && !shouldBeEnabled) {
                updateProviderListenersLocked(name, LOCAL_LOGV);
            } else if (!isEnabled && shouldBeEnabled) {
                updateProviderListenersLocked(name, true);
            }
        }
    }

    private void updateProviderListenersLocked(String provider, boolean enabled) {
        int listeners = 0;
        LocationProviderProxy p = this.mProvidersByName.get(provider);
        if (p != null) {
            ArrayList<Receiver> deadReceivers = null;
            ArrayList<UpdateRecord> records = this.mRecordsByProvider.get(provider);
            if (records != null) {
                int N = records.size();
                for (int i = 0; i < N; i++) {
                    UpdateRecord record = records.get(i);
                    if (!record.mReceiver.callProviderEnabledLocked(provider, enabled)) {
                        if (deadReceivers == null) {
                            deadReceivers = new ArrayList<>();
                        }
                        deadReceivers.add(record.mReceiver);
                    }
                    listeners++;
                }
            }
            if (deadReceivers != null) {
                for (int i2 = deadReceivers.size() - 1; i2 >= 0; i2--) {
                    removeUpdatesLocked(deadReceivers.get(i2));
                }
            }
            if (enabled) {
                p.enable();
                if (listeners > 0) {
                    p.setMinTime(getMinTimeLocked(provider));
                    p.enableLocationTracking(true);
                    return;
                }
                return;
            }
            p.enableLocationTracking(LOCAL_LOGV);
            p.disable();
        }
    }

    private long getMinTimeLocked(String provider) {
        long minTime = Long.MAX_VALUE;
        ArrayList<UpdateRecord> records = this.mRecordsByProvider.get(provider);
        if (records != null) {
            for (int i = records.size() - 1; i >= 0; i--) {
                minTime = Math.min(minTime, records.get(i).mMinTime);
            }
        }
        return minTime;
    }

    private class UpdateRecord {
        Location mLastFixBroadcast;
        long mLastStatusBroadcast;
        final float mMinDistance;
        final long mMinTime;
        final String mProvider;
        final Receiver mReceiver;
        final int mUid;

        UpdateRecord(String provider, long minTime, float minDistance, Receiver receiver, int uid) {
            this.mProvider = provider;
            this.mReceiver = receiver;
            this.mMinTime = minTime;
            this.mMinDistance = minDistance;
            this.mUid = uid;
            ArrayList<UpdateRecord> records = (ArrayList) LocationManagerService.this.mRecordsByProvider.get(provider);
            if (records == null) {
                records = new ArrayList<>();
                LocationManagerService.this.mRecordsByProvider.put(provider, records);
            }
            if (!records.contains(this)) {
                records.add(this);
            }
        }

        void disposeLocked() {
            ArrayList<UpdateRecord> records = (ArrayList) LocationManagerService.this.mRecordsByProvider.get(this.mProvider);
            records.remove(this);
        }

        public String toString() {
            return "UpdateRecord{" + Integer.toHexString(System.identityHashCode(this)) + " " + this.mProvider + " " + this.mReceiver + "}";
        }

        void dump(PrintWriter pw, String prefix) {
            pw.println(prefix + this);
            pw.println(prefix + "mProvider=" + this.mProvider + " mReceiver=" + this.mReceiver);
            pw.println(prefix + "mMinTime=" + this.mMinTime + " mMinDistance=" + this.mMinDistance);
            pw.println(prefix + "mUid=" + this.mUid);
            pw.println(prefix + "mLastFixBroadcast:");
            this.mLastFixBroadcast.dump(new PrintWriterPrinter(pw), prefix + "  ");
            pw.println(prefix + "mLastStatusBroadcast=" + this.mLastStatusBroadcast);
        }

        protected void finalize() {
            synchronized (LocationManagerService.this.mLock) {
                disposeLocked();
            }
        }
    }

    private Receiver getReceiver(ILocationListener listener) {
        IBinder binder = listener.asBinder();
        Receiver receiver = this.mReceivers.get(binder);
        if (receiver == null) {
            receiver = new Receiver(listener);
            this.mReceivers.put(binder, receiver);
            try {
                if (receiver.isListener()) {
                    receiver.getListener().asBinder().linkToDeath(receiver, 0);
                }
            } catch (RemoteException e) {
                Log.e("LocationManagerService", "linkToDeath failed:", e);
                return null;
            }
        }
        return receiver;
    }

    private Receiver getReceiver(PendingIntent intent) {
        Receiver receiver = this.mReceivers.get(intent);
        if (receiver == null) {
            Receiver receiver2 = new Receiver(intent);
            this.mReceivers.put(intent, receiver2);
            return receiver2;
        }
        return receiver;
    }

    private boolean providerHasListener(String provider, int uid, Receiver excludedReceiver) {
        ArrayList<UpdateRecord> records = this.mRecordsByProvider.get(provider);
        if (records != null) {
            for (int i = records.size() - 1; i >= 0; i--) {
                UpdateRecord record = records.get(i);
                if (record.mUid == uid && record.mReceiver != excludedReceiver) {
                    return true;
                }
            }
        }
        for (ProximityAlert alert : this.mProximityAlerts.values()) {
            if (alert.mUid == uid) {
                return true;
            }
        }
        return LOCAL_LOGV;
    }

    public void requestLocationUpdates(String provider, long minTime, float minDistance, ILocationListener listener) {
        try {
            synchronized (this.mLock) {
                requestLocationUpdatesLocked(provider, minTime, minDistance, getReceiver(listener));
            }
        } catch (SecurityException se) {
            throw se;
        } catch (Exception e) {
            Log.e("LocationManagerService", "requestUpdates got exception:", e);
        }
    }

    public void requestLocationUpdatesPI(String provider, long minTime, float minDistance, PendingIntent intent) {
        try {
            synchronized (this.mLock) {
                requestLocationUpdatesLocked(provider, minTime, minDistance, getReceiver(intent));
            }
        } catch (SecurityException se) {
            throw se;
        } catch (Exception e) {
            Log.e("LocationManagerService", "requestUpdates got exception:", e);
        }
    }

    private void requestLocationUpdatesLocked(String provider, long minTime, float minDistance, Receiver receiver) {
        LocationProviderProxy proxy = this.mProvidersByName.get(provider);
        if (proxy == null) {
            throw new IllegalArgumentException("provider=" + provider);
        }
        checkPermissionsSafe(provider);
        int callingUid = Binder.getCallingUid();
        boolean newUid = !providerHasListener(provider, callingUid, null);
        long identity = Binder.clearCallingIdentity();
        try {
            UpdateRecord r = new UpdateRecord(provider, minTime, minDistance, receiver, callingUid);
            UpdateRecord oldRecord = receiver.mUpdateRecords.put(provider, r);
            if (oldRecord != null) {
                oldRecord.disposeLocked();
            }
            if (newUid) {
                proxy.addListener(callingUid);
            }
            boolean isProviderEnabled = isAllowedBySettingsLocked(provider);
            if (isProviderEnabled) {
                long minTimeForProvider = getMinTimeLocked(provider);
                proxy.setMinTime(minTimeForProvider);
                proxy.enableLocationTracking(true);
            } else {
                receiver.callProviderEnabledLocked(provider, LOCAL_LOGV);
            }
        } finally {
            Binder.restoreCallingIdentity(identity);
        }
    }

    public void removeUpdates(ILocationListener listener) {
        try {
            synchronized (this.mLock) {
                removeUpdatesLocked(getReceiver(listener));
            }
        } catch (SecurityException se) {
            throw se;
        } catch (Exception e) {
            Log.e("LocationManagerService", "removeUpdates got exception:", e);
        }
    }

    public void removeUpdatesPI(PendingIntent intent) {
        try {
            synchronized (this.mLock) {
                removeUpdatesLocked(getReceiver(intent));
            }
        } catch (SecurityException se) {
            throw se;
        } catch (Exception e) {
            Log.e("LocationManagerService", "removeUpdates got exception:", e);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void removeUpdatesLocked(Receiver receiver) {
        LocationProviderProxy proxy;
        int callingUid = Binder.getCallingUid();
        long identity = Binder.clearCallingIdentity();
        try {
            if (this.mReceivers.remove(receiver.mKey) != null && receiver.isListener()) {
                receiver.getListener().asBinder().unlinkToDeath(receiver, 0);
            }
            HashSet<String> providers = new HashSet<>();
            HashMap<String, UpdateRecord> oldRecords = receiver.mUpdateRecords;
            if (oldRecords != null) {
                for (UpdateRecord record : oldRecords.values()) {
                    if (!providerHasListener(record.mProvider, callingUid, receiver) && (proxy = this.mProvidersByName.get(record.mProvider)) != null) {
                        proxy.removeListener(callingUid);
                    }
                    record.disposeLocked();
                }
                providers.addAll(oldRecords.keySet());
            }
            Iterator i$ = providers.iterator();
            while (i$.hasNext()) {
                String provider = i$.next();
                if (isAllowedBySettingsLocked(provider)) {
                    boolean hasOtherListener = LOCAL_LOGV;
                    ArrayList<UpdateRecord> recordsForProvider = this.mRecordsByProvider.get(provider);
                    if (recordsForProvider != null && recordsForProvider.size() > 0) {
                        hasOtherListener = true;
                    }
                    LocationProviderProxy p = this.mProvidersByName.get(provider);
                    if (p != null) {
                        if (hasOtherListener) {
                            p.setMinTime(getMinTimeLocked(provider));
                        } else {
                            p.enableLocationTracking(LOCAL_LOGV);
                        }
                    }
                }
            }
        } finally {
            Binder.restoreCallingIdentity(identity);
        }
    }

    public boolean addGpsStatusListener(IGpsStatusListener listener) {
        if (this.mGpsStatusProvider == null) {
            return LOCAL_LOGV;
        }
        if (this.mContext.checkCallingOrSelfPermission(ACCESS_FINE_LOCATION) != 0) {
            throw new SecurityException("Requires ACCESS_FINE_LOCATION permission");
        }
        try {
            this.mGpsStatusProvider.addGpsStatusListener(listener);
            return true;
        } catch (RemoteException e) {
            Log.e("LocationManagerService", "mGpsStatusProvider.addGpsStatusListener failed", e);
            return LOCAL_LOGV;
        }
    }

    public void removeGpsStatusListener(IGpsStatusListener listener) {
        synchronized (this.mLock) {
            try {
                this.mGpsStatusProvider.removeGpsStatusListener(listener);
            } catch (Exception e) {
                Log.e("LocationManagerService", "mGpsStatusProvider.removeGpsStatusListener failed", e);
            }
        }
    }

    public boolean sendExtraCommand(String provider, String command, Bundle extras) {
        checkPermissionsSafe(provider);
        if (this.mContext.checkCallingOrSelfPermission(ACCESS_LOCATION_EXTRA_COMMANDS) != 0) {
            throw new SecurityException("Requires ACCESS_LOCATION_EXTRA_COMMANDS permission");
        }
        synchronized (this.mLock) {
            LocationProviderProxy proxy = this.mProvidersByName.get(provider);
            if (provider == null) {
                return LOCAL_LOGV;
            }
            return proxy.sendExtraCommand(command, extras);
        }
    }

    class ProximityAlert {
        final long mExpiration;
        final PendingIntent mIntent;
        final double mLatitude;
        final Location mLocation = new Location("");
        final double mLongitude;
        final float mRadius;
        final int mUid;

        public ProximityAlert(int uid, double latitude, double longitude, float radius, long expiration, PendingIntent intent) {
            this.mUid = uid;
            this.mLatitude = latitude;
            this.mLongitude = longitude;
            this.mRadius = radius;
            this.mExpiration = expiration;
            this.mIntent = intent;
            this.mLocation.setLatitude(latitude);
            this.mLocation.setLongitude(longitude);
        }

        long getExpiration() {
            return this.mExpiration;
        }

        PendingIntent getIntent() {
            return this.mIntent;
        }

        boolean isInProximity(double latitude, double longitude) {
            Location loc = new Location("");
            loc.setLatitude(latitude);
            loc.setLongitude(longitude);
            double radius = loc.distanceTo(this.mLocation);
            if (radius <= this.mRadius) {
                return true;
            }
            return LocationManagerService.LOCAL_LOGV;
        }

        public String toString() {
            return "ProximityAlert{" + Integer.toHexString(System.identityHashCode(this)) + " uid " + this.mUid + this.mIntent + "}";
        }

        void dump(PrintWriter pw, String prefix) {
            pw.println(prefix + this);
            pw.println(prefix + "mLatitude=" + this.mLatitude + " mLongitude=" + this.mLongitude);
            pw.println(prefix + "mRadius=" + this.mRadius + " mExpiration=" + this.mExpiration);
            pw.println(prefix + "mIntent=" + this.mIntent);
            pw.println(prefix + "mLocation:");
            this.mLocation.dump(new PrintWriterPrinter(pw), prefix + "  ");
        }
    }

    class ProximityListener extends ILocationListener.Stub implements PendingIntent.OnFinished {
        boolean isGpsAvailable = LocationManagerService.LOCAL_LOGV;

        ProximityListener() {
        }

        public void onLocationChanged(Location loc) {
            if (loc.getProvider().equals("gps")) {
                this.isGpsAvailable = true;
            }
            if (!this.isGpsAvailable || !loc.getProvider().equals("network")) {
                long now = System.currentTimeMillis();
                double latitude = loc.getLatitude();
                double longitude = loc.getLongitude();
                ArrayList<PendingIntent> intentsToRemove = null;
                for (ProximityAlert alert : LocationManagerService.this.mProximityAlerts.values()) {
                    PendingIntent intent = alert.getIntent();
                    long expiration = alert.getExpiration();
                    if (expiration == -1 || now <= expiration) {
                        boolean entered = LocationManagerService.this.mProximitiesEntered.contains(alert);
                        boolean inProximity = alert.isInProximity(latitude, longitude);
                        if (!entered && inProximity) {
                            LocationManagerService.this.mProximitiesEntered.add(alert);
                            Intent enteredIntent = new Intent();
                            enteredIntent.putExtra("entering", true);
                            try {
                                synchronized (this) {
                                    intent.send(LocationManagerService.this.mContext, 0, enteredIntent, this, LocationManagerService.this.mLocationHandler);
                                    LocationManagerService.this.incrementPendingBroadcasts();
                                }
                            } catch (PendingIntent.CanceledException e) {
                                if (intentsToRemove == null) {
                                    intentsToRemove = new ArrayList<>();
                                }
                                intentsToRemove.add(intent);
                            }
                        } else if (entered && !inProximity) {
                            LocationManagerService.this.mProximitiesEntered.remove(alert);
                            Intent exitedIntent = new Intent();
                            exitedIntent.putExtra("entering", LocationManagerService.LOCAL_LOGV);
                            try {
                                synchronized (this) {
                                    intent.send(LocationManagerService.this.mContext, 0, exitedIntent, this, LocationManagerService.this.mLocationHandler);
                                    LocationManagerService.this.incrementPendingBroadcasts();
                                }
                            } catch (PendingIntent.CanceledException e2) {
                                if (intentsToRemove == null) {
                                    intentsToRemove = new ArrayList<>();
                                }
                                intentsToRemove.add(intent);
                            }
                        }
                    } else {
                        if (intentsToRemove == null) {
                            intentsToRemove = new ArrayList<>();
                        }
                        intentsToRemove.add(alert.getIntent());
                    }
                }
                if (intentsToRemove != null) {
                    Iterator i$ = intentsToRemove.iterator();
                    while (i$.hasNext()) {
                        PendingIntent i = i$.next();
                        LocationManagerService.this.mProximityAlerts.remove(i);
                        LocationManagerService.this.mProximitiesEntered.remove((ProximityAlert) LocationManagerService.this.mProximityAlerts.get(i));
                    }
                }
            }
        }

        public void onProviderDisabled(String provider) {
            if (provider.equals("gps")) {
                this.isGpsAvailable = LocationManagerService.LOCAL_LOGV;
            }
        }

        public void onProviderEnabled(String provider) {
        }

        public void onStatusChanged(String provider, int status, Bundle extras) {
            if (provider.equals("gps") && status != 2) {
                this.isGpsAvailable = LocationManagerService.LOCAL_LOGV;
            }
        }

        @Override // android.app.PendingIntent.OnFinished
        public void onSendFinished(PendingIntent pendingIntent, Intent intent, int resultCode, String resultData, Bundle resultExtras) {
            synchronized (this) {
                LocationManagerService.this.decrementPendingBroadcasts();
            }
        }
    }

    public void addProximityAlert(double latitude, double longitude, float radius, long expiration, PendingIntent intent) {
        try {
            synchronized (this.mLock) {
                addProximityAlertLocked(latitude, longitude, radius, expiration, intent);
            }
        } catch (SecurityException se) {
            throw se;
        } catch (Exception e) {
            Log.e("LocationManagerService", "addProximityAlert got exception:", e);
        }
    }

    private void addProximityAlertLocked(double latitude, double longitude, float radius, long expiration, PendingIntent intent) {
        if (!isAllowedProviderSafe("gps") || !isAllowedProviderSafe("network")) {
            throw new SecurityException("Requires ACCESS_FINE_LOCATION permission");
        }
        if (expiration != -1) {
            expiration += System.currentTimeMillis();
        }
        ProximityAlert alert = new ProximityAlert(Binder.getCallingUid(), latitude, longitude, radius, expiration, intent);
        this.mProximityAlerts.put(intent, alert);
        if (this.mProximityReceiver == null) {
            this.mProximityListener = new ProximityListener();
            this.mProximityReceiver = new Receiver(this.mProximityListener);
            for (int i = this.mProviders.size() - 1; i >= 0; i--) {
                LocationProviderProxy provider = this.mProviders.get(i);
                requestLocationUpdatesLocked(provider.getName(), 1000L, 1.0f, this.mProximityReceiver);
            }
        }
    }

    public void removeProximityAlert(PendingIntent intent) {
        try {
            synchronized (this.mLock) {
                removeProximityAlertLocked(intent);
            }
        } catch (SecurityException se) {
            throw se;
        } catch (Exception e) {
            Log.e("LocationManagerService", "removeProximityAlert got exception:", e);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void removeProximityAlertLocked(PendingIntent intent) {
        this.mProximityAlerts.remove(intent);
        if (this.mProximityAlerts.size() == 0) {
            removeUpdatesLocked(this.mProximityReceiver);
            this.mProximityReceiver = null;
            this.mProximityListener = null;
        }
    }

    public Bundle getProviderInfo(String provider) {
        Bundle _getProviderInfoLocked;
        try {
            synchronized (this.mLock) {
                _getProviderInfoLocked = _getProviderInfoLocked(provider);
            }
            return _getProviderInfoLocked;
        } catch (SecurityException se) {
            throw se;
        } catch (Exception e) {
            Log.e("LocationManagerService", "_getProviderInfo got exception:", e);
            return null;
        }
    }

    private Bundle _getProviderInfoLocked(String provider) {
        LocationProviderProxy p = this.mProvidersByName.get(provider);
        if (p == null) {
            return null;
        }
        checkPermissionsSafe(provider);
        Bundle b = new Bundle();
        b.putBoolean("network", p.requiresNetwork());
        b.putBoolean("satellite", p.requiresSatellite());
        b.putBoolean("cell", p.requiresCell());
        b.putBoolean("cost", p.hasMonetaryCost());
        b.putBoolean("altitude", p.supportsAltitude());
        b.putBoolean("speed", p.supportsSpeed());
        b.putBoolean("bearing", p.supportsBearing());
        b.putInt("power", p.getPowerRequirement());
        b.putInt("accuracy", p.getAccuracy());
        return b;
    }

    public boolean isProviderEnabled(String provider) {
        boolean _isProviderEnabledLocked;
        try {
            synchronized (this.mLock) {
                _isProviderEnabledLocked = _isProviderEnabledLocked(provider);
            }
            return _isProviderEnabledLocked;
        } catch (SecurityException se) {
            throw se;
        } catch (Exception e) {
            Log.e("LocationManagerService", "isProviderEnabled got exception:", e);
            return LOCAL_LOGV;
        }
    }

    public void reportLocation(Location location) {
        if (this.mContext.checkCallingOrSelfPermission(INSTALL_LOCATION_PROVIDER) != 0) {
            throw new SecurityException("Requires INSTALL_LOCATION_PROVIDER permission");
        }
        this.mLocationHandler.removeMessages(1, location);
        Message m = Message.obtain(this.mLocationHandler, 1, location);
        this.mLocationHandler.sendMessageAtFrontOfQueue(m);
    }

    private boolean _isProviderEnabledLocked(String provider) {
        checkPermissionsSafe(provider);
        LocationProviderProxy p = this.mProvidersByName.get(provider);
        if (p == null) {
            throw new IllegalArgumentException("provider=" + provider);
        }
        return isAllowedBySettingsLocked(provider);
    }

    public Location getLastKnownLocation(String provider) {
        Location _getLastKnownLocationLocked;
        try {
            synchronized (this.mLock) {
                _getLastKnownLocationLocked = _getLastKnownLocationLocked(provider);
            }
            return _getLastKnownLocationLocked;
        } catch (SecurityException se) {
            throw se;
        } catch (Exception e) {
            Log.e("LocationManagerService", "getLastKnownLocation got exception:", e);
            return null;
        }
    }

    private Location _getLastKnownLocationLocked(String provider) {
        checkPermissionsSafe(provider);
        LocationProviderProxy p = this.mProvidersByName.get(provider);
        if (p == null) {
            throw new IllegalArgumentException("provider=" + provider);
        }
        if (!isAllowedBySettingsLocked(provider)) {
            return null;
        }
        Location location = this.mLastKnownLocation.get(provider);
        if (location == null && (location = readLastKnownLocationLocked(provider)) != null) {
            this.mLastKnownLocation.put(provider, location);
        }
        return location;
    }

    private static boolean shouldBroadcastSafe(Location loc, Location lastLoc, UpdateRecord record) {
        if (lastLoc == null) {
            return true;
        }
        if (loc.getTime() == lastLoc.getTime()) {
            return LOCAL_LOGV;
        }
        double minDistance = record.mMinDistance;
        if (minDistance <= 0.0d || loc.distanceTo(lastLoc) > minDistance) {
            return true;
        }
        return LOCAL_LOGV;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handleLocationChangedLocked(Location location) {
        LocationProviderProxy p;
        String provider = location.getProvider();
        ArrayList<UpdateRecord> records = this.mRecordsByProvider.get(provider);
        if (records != null && records.size() != 0 && (p = this.mProvidersByName.get(provider)) != null) {
            Location lastLocation = this.mLastKnownLocation.get(provider);
            if (lastLocation == null) {
                this.mLastKnownLocation.put(provider, new Location(location));
            } else {
                lastLocation.set(location);
            }
            writeLastKnownLocationLocked(provider, location);
            long newStatusUpdateTime = p.getStatusUpdateTime();
            Bundle extras = new Bundle();
            int status = p.getStatus(extras);
            ArrayList<Receiver> deadReceivers = null;
            int N = records.size();
            for (int i = 0; i < N; i++) {
                UpdateRecord r = records.get(i);
                Receiver receiver = r.mReceiver;
                Location lastLoc = r.mLastFixBroadcast;
                if (lastLoc == null || shouldBroadcastSafe(location, lastLoc, r)) {
                    if (lastLoc == null) {
                        r.mLastFixBroadcast = new Location(location);
                    } else {
                        lastLoc.set(location);
                    }
                    if (!receiver.callLocationChangedLocked(location)) {
                        Log.w("LocationManagerService", "RemoteException calling onLocationChanged on " + receiver);
                        if (deadReceivers == null) {
                            deadReceivers = new ArrayList<>();
                        }
                        deadReceivers.add(receiver);
                    }
                }
                long prevStatusUpdateTime = r.mLastStatusBroadcast;
                if (newStatusUpdateTime > prevStatusUpdateTime && (prevStatusUpdateTime != 0 || status != 2)) {
                    r.mLastStatusBroadcast = newStatusUpdateTime;
                    if (!receiver.callStatusChangedLocked(provider, status, extras)) {
                        Log.w("LocationManagerService", "RemoteException calling onStatusChanged on " + receiver);
                        if (deadReceivers == null) {
                            deadReceivers = new ArrayList<>();
                        }
                        if (!deadReceivers.contains(receiver)) {
                            deadReceivers.add(receiver);
                        }
                    }
                }
            }
            if (deadReceivers != null) {
                for (int i2 = deadReceivers.size() - 1; i2 >= 0; i2--) {
                    removeUpdatesLocked(deadReceivers.get(i2));
                }
            }
        }
    }

    private class LocationWorkerHandler extends Handler {
        private LocationWorkerHandler() {
        }

        @Override // android.os.Handler
        public void handleMessage(Message msg) {
            try {
                if (msg.what == 1) {
                    synchronized (LocationManagerService.this.mLock) {
                        Location location = (Location) msg.obj;
                        String provider = location.getProvider();
                        for (int i = LocationManagerService.this.mProviders.size() - 1; i >= 0; i--) {
                            LocationProviderProxy proxy = (LocationProviderProxy) LocationManagerService.this.mProviders.get(i);
                            if (!provider.equals(proxy.getName())) {
                                proxy.updateLocation(location);
                            }
                        }
                        if (LocationManagerService.this.isAllowedBySettingsLocked(provider)) {
                            LocationManagerService.this.handleLocationChangedLocked(location);
                        }
                    }
                }
            } catch (Exception e) {
                Log.e("LocationManagerService", "Exception in LocationWorkerHandler.handleMessage:", e);
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void incrementPendingBroadcasts() {
        synchronized (this.mWakeLock) {
            int i = this.mPendingBroadcasts;
            this.mPendingBroadcasts = i + 1;
            if (i == 0) {
                try {
                    this.mWakeLock.acquire();
                    log("Acquired wakelock");
                } catch (Exception e) {
                    Log.e("LocationManagerService", "exception in acquireWakeLock()", e);
                }
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void decrementPendingBroadcasts() {
        synchronized (this.mWakeLock) {
            int i = this.mPendingBroadcasts - 1;
            this.mPendingBroadcasts = i;
            if (i == 0) {
                try {
                    if (this.mWakeLock.isHeld()) {
                        this.mWakeLock.release();
                        log("Released wakelock");
                    } else {
                        log("Can't release wakelock again!");
                    }
                } catch (Exception e) {
                    Log.e("LocationManagerService", "exception in releaseWakeLock()", e);
                }
            }
        }
    }

    public String getFromLocation(double latitude, double longitude, int maxResults, String language, String country, String variant, String appName, List<Address> addrs) {
        if (this.mGeocodeProvider != null) {
            try {
                return this.mGeocodeProvider.getFromLocation(latitude, longitude, maxResults, language, country, variant, appName, addrs);
            } catch (RemoteException e) {
                Log.e("LocationManagerService", "getFromLocation failed", e);
                this.mGeocodeProvider = null;
            }
        }
        return null;
    }

    public String getFromLocationName(String locationName, double lowerLeftLatitude, double lowerLeftLongitude, double upperRightLatitude, double upperRightLongitude, int maxResults, String language, String country, String variant, String appName, List<Address> addrs) {
        if (this.mGeocodeProvider != null) {
            try {
                return this.mGeocodeProvider.getFromLocationName(locationName, lowerLeftLatitude, lowerLeftLongitude, upperRightLatitude, upperRightLongitude, maxResults, language, country, variant, appName, addrs);
            } catch (RemoteException e) {
                Log.e("LocationManagerService", "getFromLocationName failed", e);
                this.mGeocodeProvider = null;
            }
        }
        return null;
    }

    private void checkMockPermissionsSafe() {
        boolean allowMocks = Settings.Secure.getInt(this.mContext.getContentResolver(), "mock_location", 0) == 1;
        if (!allowMocks) {
            throw new SecurityException("Requires ACCESS_MOCK_LOCATION secure setting");
        }
        if (this.mContext.checkCallingPermission(ACCESS_MOCK_LOCATION) != 0) {
            throw new SecurityException("Requires ACCESS_MOCK_LOCATION permission");
        }
    }

    public void addTestProvider(String name, boolean requiresNetwork, boolean requiresSatellite, boolean requiresCell, boolean hasMonetaryCost, boolean supportsAltitude, boolean supportsSpeed, boolean supportsBearing, int powerRequirement, int accuracy) {
        LocationProviderProxy proxy;
        checkMockPermissionsSafe();
        synchronized (this.mLock) {
            MockProvider provider = new MockProvider(name, this, requiresNetwork, requiresSatellite, requiresCell, hasMonetaryCost, supportsAltitude, supportsSpeed, supportsBearing, powerRequirement, accuracy);
            if (("gps".equals(name) || "network".equals(name)) && (proxy = this.mProvidersByName.get(name)) != null) {
                proxy.enableLocationTracking(LOCAL_LOGV);
                removeProvider(proxy);
            }
            if (this.mProvidersByName.get(name) != null) {
                throw new IllegalArgumentException("Provider \"" + name + "\" already exists");
            }
            addProvider(new LocationProviderProxy(name, provider));
            this.mMockProviders.put(name, provider);
            this.mLastKnownLocation.put(name, null);
            updateProvidersLocked();
        }
    }

    public void removeTestProvider(String provider) {
        checkMockPermissionsSafe();
        synchronized (this.mLock) {
            MockProvider mockProvider = this.mMockProviders.get(provider);
            if (mockProvider == null) {
                throw new IllegalArgumentException("Provider \"" + provider + "\" unknown");
            }
            removeProvider(this.mProvidersByName.get(provider));
            this.mMockProviders.remove(mockProvider);
            if ("gps".equals(provider) && this.mGpsLocationProvider != null) {
                addProvider(this.mGpsLocationProvider);
            } else if ("network".equals(provider) && this.mNetworkLocationProvider != null) {
                addProvider(this.mNetworkLocationProvider);
            }
            this.mLastKnownLocation.put(provider, null);
            updateProvidersLocked();
        }
    }

    public void setTestProviderLocation(String provider, Location loc) {
        checkMockPermissionsSafe();
        synchronized (this.mLock) {
            MockProvider mockProvider = this.mMockProviders.get(provider);
            if (mockProvider == null) {
                throw new IllegalArgumentException("Provider \"" + provider + "\" unknown");
            }
            long identity = Binder.clearCallingIdentity();
            mockProvider.setLocation(loc);
            Binder.restoreCallingIdentity(identity);
        }
    }

    public void clearTestProviderLocation(String provider) {
        checkMockPermissionsSafe();
        synchronized (this.mLock) {
            MockProvider mockProvider = this.mMockProviders.get(provider);
            if (mockProvider == null) {
                throw new IllegalArgumentException("Provider \"" + provider + "\" unknown");
            }
            mockProvider.clearLocation();
        }
    }

    public void setTestProviderEnabled(String provider, boolean enabled) {
        checkMockPermissionsSafe();
        synchronized (this.mLock) {
            MockProvider mockProvider = this.mMockProviders.get(provider);
            if (mockProvider == null) {
                throw new IllegalArgumentException("Provider \"" + provider + "\" unknown");
            }
            if (enabled) {
                mockProvider.enable();
                this.mEnabledProviders.add(provider);
                this.mDisabledProviders.remove(provider);
            } else {
                mockProvider.disable();
                this.mEnabledProviders.remove(provider);
                this.mDisabledProviders.add(provider);
            }
            updateProvidersLocked();
        }
    }

    public void clearTestProviderEnabled(String provider) {
        checkMockPermissionsSafe();
        synchronized (this.mLock) {
            MockProvider mockProvider = this.mMockProviders.get(provider);
            if (mockProvider == null) {
                throw new IllegalArgumentException("Provider \"" + provider + "\" unknown");
            }
            this.mEnabledProviders.remove(provider);
            this.mDisabledProviders.remove(provider);
            updateProvidersLocked();
        }
    }

    public void setTestProviderStatus(String provider, int status, Bundle extras, long updateTime) {
        checkMockPermissionsSafe();
        synchronized (this.mLock) {
            MockProvider mockProvider = this.mMockProviders.get(provider);
            if (mockProvider == null) {
                throw new IllegalArgumentException("Provider \"" + provider + "\" unknown");
            }
            mockProvider.setStatus(status, extras, updateTime);
        }
    }

    public void clearTestProviderStatus(String provider) {
        checkMockPermissionsSafe();
        synchronized (this.mLock) {
            MockProvider mockProvider = this.mMockProviders.get(provider);
            if (mockProvider == null) {
                throw new IllegalArgumentException("Provider \"" + provider + "\" unknown");
            }
            mockProvider.clearStatus();
        }
    }

    private void log(String log) {
        if (Log.isLoggable("LocationManagerService", 2)) {
            Log.d("LocationManagerService", log);
        }
    }

    protected void dump(FileDescriptor fd, PrintWriter pw, String[] args) {
        if (this.mContext.checkCallingOrSelfPermission("android.permission.DUMP") != 0) {
            pw.println("Permission Denial: can't dump LocationManagerService from from pid=" + Binder.getCallingPid() + ", uid=" + Binder.getCallingUid());
            return;
        }
        synchronized (this.mLock) {
            pw.println("Current Location Manager state:");
            pw.println("  sProvidersLoaded=" + sProvidersLoaded);
            pw.println("  Listeners:");
            int N = this.mReceivers.size();
            for (int i = 0; i < N; i++) {
                pw.println("    " + this.mReceivers.get(Integer.valueOf(i)));
            }
            pw.println("  Location Listeners:");
            for (Receiver i2 : this.mReceivers.values()) {
                pw.println("    " + i2 + ":");
                for (Map.Entry<String, UpdateRecord> j : i2.mUpdateRecords.entrySet()) {
                    pw.println("      " + j.getKey() + ":");
                    j.getValue().dump(pw, "        ");
                }
            }
            pw.println("  Records by Provider:");
            for (Map.Entry<String, ArrayList<UpdateRecord>> i3 : this.mRecordsByProvider.entrySet()) {
                pw.println("    " + i3.getKey() + ":");
                Iterator i$ = i3.getValue().iterator();
                while (i$.hasNext()) {
                    UpdateRecord j2 = i$.next();
                    pw.println("      " + j2 + ":");
                    j2.dump(pw, "        ");
                }
            }
            pw.println("  Last Known Locations:");
            for (Map.Entry<String, Location> i4 : this.mLastKnownLocation.entrySet()) {
                pw.println("    " + i4.getKey() + ":");
                i4.getValue().dump(new PrintWriterPrinter(pw), "      ");
            }
            if (this.mProximityAlerts.size() > 0) {
                pw.println("  Proximity Alerts:");
                for (Map.Entry<PendingIntent, ProximityAlert> i5 : this.mProximityAlerts.entrySet()) {
                    pw.println("    " + i5.getKey() + ":");
                    i5.getValue().dump(pw, "      ");
                }
            }
            if (this.mProximitiesEntered.size() > 0) {
                pw.println("  Proximities Entered:");
                Iterator i$2 = this.mProximitiesEntered.iterator();
                while (i$2.hasNext()) {
                    ProximityAlert i6 = i$2.next();
                    pw.println("    " + i6 + ":");
                    i6.dump(pw, "      ");
                }
            }
            pw.println("  mProximityReceiver=" + this.mProximityReceiver);
            pw.println("  mProximityListener=" + this.mProximityListener);
            if (this.mEnabledProviders.size() > 0) {
                pw.println("  Enabled Providers:");
                for (String i7 : this.mEnabledProviders) {
                    pw.println("    " + i7);
                }
            }
            if (this.mDisabledProviders.size() > 0) {
                pw.println("  Disabled Providers:");
                for (String i8 : this.mDisabledProviders) {
                    pw.println("    " + i8);
                }
            }
            if (this.mMockProviders.size() > 0) {
                pw.println("  Mock Providers:");
                for (Map.Entry<String, MockProvider> i9 : this.mMockProviders.entrySet()) {
                    i9.getValue().dump(pw, "      ");
                }
            }
        }
    }
}
