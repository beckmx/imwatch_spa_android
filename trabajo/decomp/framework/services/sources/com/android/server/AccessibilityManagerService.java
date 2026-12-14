package com.android.server;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.accessibilityservice.IAccessibilityServiceConnection;
import android.accessibilityservice.IEventListener;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.pm.ServiceInfo;
import android.database.ContentObserver;
import android.net.Uri;
import android.os.Binder;
import android.os.DeadObjectException;
import android.os.Handler;
import android.os.IBinder;
import android.os.Message;
import android.os.Process;
import android.os.RemoteException;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.Log;
import android.util.SparseArray;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.IAccessibilityManager;
import android.view.accessibility.IAccessibilityManagerClient;
import com.android.internal.os.HandlerCaller;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/* loaded from: classes.dex */
public class AccessibilityManagerService extends IAccessibilityManager.Stub implements HandlerCaller.Callback {
    private static final int DO_SET_SERVICE_INFO = 10;
    private static final String LOG_TAG = "AccessibilityManagerService";
    final HandlerCaller mCaller;
    final Context mContext;
    private boolean mIsEnabled;
    private PackageManager mPackageManager;
    private static int sIdCounter = 0;
    private static final int OWN_PROCESS_ID = Process.myPid();
    final Object mLock = new Object();
    final List<Service> mServices = new ArrayList();
    final List<IAccessibilityManagerClient> mClients = new ArrayList();
    final Map<ComponentName, Service> mComponentNameToServiceMap = new HashMap();
    private final List<ServiceInfo> mInstalledServices = new ArrayList();
    private final Set<ComponentName> mEnabledServices = new HashSet();
    private final TextUtils.SimpleStringSplitter mStringColonSplitter = new TextUtils.SimpleStringSplitter(':');
    private int mHandledFeedbackTypes = 0;
    private Handler mHandler = new Handler() { // from class: com.android.server.AccessibilityManagerService.1
        @Override // android.os.Handler
        public void handleMessage(Message message) {
            Service service = (Service) message.obj;
            int eventType = message.arg1;
            synchronized (AccessibilityManagerService.this.mLock) {
                AccessibilityManagerService.this.notifyEventListenerLocked(service, eventType);
                AccessibilityEvent oldEvent = service.mPendingEvents.get(eventType);
                service.mPendingEvents.remove(eventType);
                AccessibilityManagerService.this.tryRecycleLocked(oldEvent);
            }
        }
    };

    static /* synthetic */ int access$708() {
        int i = sIdCounter;
        sIdCounter = i + 1;
        return i;
    }

    AccessibilityManagerService(Context context) {
        this.mContext = context;
        this.mPackageManager = this.mContext.getPackageManager();
        this.mCaller = new HandlerCaller(context, this);
        registerPackageChangeAndBootCompletedBroadcastReceiver();
        registerSettingsContentObservers();
        synchronized (this.mLock) {
            populateAccessibilityServiceListLocked();
        }
    }

    private void registerPackageChangeAndBootCompletedBroadcastReceiver() {
        Context context = this.mContext;
        BroadcastReceiver broadcastReceiver = new BroadcastReceiver() { // from class: com.android.server.AccessibilityManagerService.2
            @Override // android.content.BroadcastReceiver
            public void onReceive(Context context2, Intent intent) {
                synchronized (AccessibilityManagerService.this.mLock) {
                    AccessibilityManagerService.this.populateAccessibilityServiceListLocked();
                    AccessibilityManagerService.this.manageServicesLocked();
                    if (intent.getAction() == "android.intent.action.BOOT_COMPLETED") {
                        AccessibilityManagerService.this.mIsEnabled = Settings.Secure.getInt(AccessibilityManagerService.this.mContext.getContentResolver(), "accessibility_enabled", 0) == 1;
                        AccessibilityManagerService.this.updateClientsLocked();
                    }
                }
            }
        };
        IntentFilter packageFilter = new IntentFilter();
        packageFilter.addAction("android.intent.action.PACKAGE_ADDED");
        packageFilter.addAction("android.intent.action.PACKAGE_CHANGED");
        packageFilter.addAction("android.intent.action.PACKAGE_REMOVED");
        packageFilter.addAction("android.intent.action.PACKAGE_RESTARTED");
        packageFilter.addDataScheme("package");
        context.registerReceiver(broadcastReceiver, packageFilter);
        IntentFilter bootFiler = new IntentFilter("android.intent.action.BOOT_COMPLETED");
        this.mContext.registerReceiver(broadcastReceiver, bootFiler);
    }

    private void registerSettingsContentObservers() {
        ContentResolver contentResolver = this.mContext.getContentResolver();
        Uri enabledUri = Settings.Secure.getUriFor("accessibility_enabled");
        contentResolver.registerContentObserver(enabledUri, false, new ContentObserver(new Handler()) { // from class: com.android.server.AccessibilityManagerService.3
            @Override // android.database.ContentObserver
            public void onChange(boolean selfChange) {
                super.onChange(selfChange);
                AccessibilityManagerService.this.mIsEnabled = Settings.Secure.getInt(AccessibilityManagerService.this.mContext.getContentResolver(), "accessibility_enabled", 0) == 1;
                synchronized (AccessibilityManagerService.this.mLock) {
                    if (AccessibilityManagerService.this.mIsEnabled) {
                        AccessibilityManagerService.this.manageServicesLocked();
                    } else {
                        AccessibilityManagerService.this.unbindAllServicesLocked();
                    }
                    AccessibilityManagerService.this.updateClientsLocked();
                }
            }
        });
        Uri providersUri = Settings.Secure.getUriFor("enabled_accessibility_services");
        contentResolver.registerContentObserver(providersUri, false, new ContentObserver(new Handler()) { // from class: com.android.server.AccessibilityManagerService.4
            @Override // android.database.ContentObserver
            public void onChange(boolean selfChange) {
                super.onChange(selfChange);
                synchronized (AccessibilityManagerService.this.mLock) {
                    AccessibilityManagerService.this.manageServicesLocked();
                }
            }
        });
    }

    public void addClient(IAccessibilityManagerClient client) {
        synchronized (this.mLock) {
            try {
                client.setEnabled(this.mIsEnabled);
                this.mClients.add(client);
            } catch (RemoteException re) {
                Log.w(LOG_TAG, "Dead AccessibilityManagerClient: " + client, re);
            }
        }
    }

    public boolean sendAccessibilityEvent(AccessibilityEvent event) {
        synchronized (this.mLock) {
            notifyAccessibilityServicesDelayedLocked(event, false);
            notifyAccessibilityServicesDelayedLocked(event, true);
        }
        if (this.mHandledFeedbackTypes == 0) {
            event.recycle();
        } else {
            this.mHandledFeedbackTypes = 0;
        }
        return OWN_PROCESS_ID != Binder.getCallingPid();
    }

    public List<ServiceInfo> getAccessibilityServiceList() {
        List<ServiceInfo> list;
        synchronized (this.mLock) {
            list = this.mInstalledServices;
        }
        return list;
    }

    public void interrupt() {
        synchronized (this.mLock) {
            int i = 0;
            int count = this.mServices.size();
            while (i < count) {
                Service service = this.mServices.get(i);
                try {
                    service.mServiceInterface.onInterrupt();
                } catch (RemoteException re) {
                    if (re instanceof DeadObjectException) {
                        Log.w(LOG_TAG, "Dead " + service.mService + ". Cleaning up.");
                        if (removeDeadServiceLocked(service)) {
                            count--;
                            i--;
                        }
                    } else {
                        Log.e(LOG_TAG, "Error during sending interrupt request to " + service.mService, re);
                    }
                }
                i++;
            }
        }
    }

    public void executeMessage(Message message) {
        switch (message.what) {
            case DO_SET_SERVICE_INFO /* 10 */:
                HandlerCaller.SomeArgs arguments = (HandlerCaller.SomeArgs) message.obj;
                AccessibilityServiceInfo info = (AccessibilityServiceInfo) arguments.arg1;
                Service service = (Service) arguments.arg2;
                synchronized (this.mLock) {
                    service.mEventTypes = info.eventTypes;
                    service.mFeedbackType = info.feedbackType;
                    String[] packageNames = info.packageNames;
                    if (packageNames != null) {
                        service.mPackageNames.addAll(Arrays.asList(packageNames));
                    }
                    service.mNotificationTimeout = info.notificationTimeout;
                    service.mIsDefault = (info.flags & 1) != 0;
                }
                return;
            default:
                Log.w(LOG_TAG, "Unknown message type: " + message.what);
                return;
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void populateAccessibilityServiceListLocked() {
        this.mInstalledServices.clear();
        List<ResolveInfo> installedServices = this.mPackageManager.queryIntentServices(new Intent("android.accessibilityservice.AccessibilityService"), 4);
        int count = installedServices.size();
        for (int i = 0; i < count; i++) {
            this.mInstalledServices.add(installedServices.get(i).serviceInfo);
        }
    }

    private void notifyAccessibilityServicesDelayedLocked(AccessibilityEvent event, boolean isDefault) {
        try {
            int count = this.mServices.size();
            for (int i = 0; i < count; i++) {
                Service service = this.mServices.get(i);
                if (service.mIsDefault == isDefault && canDispathEventLocked(service, event, this.mHandledFeedbackTypes)) {
                    this.mHandledFeedbackTypes |= service.mFeedbackType;
                    notifyAccessibilityServiceDelayedLocked(service, event);
                }
            }
        } catch (IndexOutOfBoundsException e) {
        }
    }

    private void notifyAccessibilityServiceDelayedLocked(Service service, AccessibilityEvent event) {
        synchronized (this.mLock) {
            int eventType = event.getEventType();
            AccessibilityEvent oldEvent = service.mPendingEvents.get(eventType);
            service.mPendingEvents.put(eventType, event);
            int what = eventType | (service.mId << 16);
            if (oldEvent != null) {
                this.mHandler.removeMessages(what);
                tryRecycleLocked(oldEvent);
            }
            Message message = this.mHandler.obtainMessage(what, service);
            message.arg1 = event.getEventType();
            this.mHandler.sendMessageDelayed(message, service.mNotificationTimeout);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void tryRecycleLocked(AccessibilityEvent event) {
        if (event != null) {
            int eventType = event.getEventType();
            List<Service> services = this.mServices;
            int count = services.size();
            for (int i = 0; i < count; i++) {
                Service service = services.get(i);
                if (service.mPendingEvents.get(eventType) == event) {
                    return;
                }
            }
            event.recycle();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void notifyEventListenerLocked(Service service, int eventType) {
        IEventListener listener = service.mServiceInterface;
        AccessibilityEvent event = service.mPendingEvents.get(eventType);
        try {
            listener.onAccessibilityEvent(event);
        } catch (RemoteException re) {
            if (re instanceof DeadObjectException) {
                Log.w(LOG_TAG, "Dead " + service.mService + ". Cleaning up.");
                synchronized (this.mLock) {
                    removeDeadServiceLocked(service);
                    return;
                }
            }
            Log.e(LOG_TAG, "Error during sending " + event + " to " + service.mService, re);
        }
    }

    private boolean removeDeadServiceLocked(Service service) {
        this.mServices.remove(service);
        this.mHandler.removeMessages(service.mId);
        if (this.mServices.isEmpty()) {
            this.mIsEnabled = false;
            updateClientsLocked();
            return true;
        }
        return true;
    }

    private boolean canDispathEventLocked(Service service, AccessibilityEvent event, int handledFeedbackTypes) {
        if (!service.isConfigured()) {
            return false;
        }
        if (!service.mService.isBinderAlive()) {
            removeDeadServiceLocked(service);
            return false;
        }
        int eventType = event.getEventType();
        if ((service.mEventTypes & eventType) != eventType) {
            return false;
        }
        Set<String> packageNames = service.mPackageNames;
        CharSequence packageName = event.getPackageName();
        if (packageNames.isEmpty() || packageNames.contains(packageName)) {
            int feedbackType = service.mFeedbackType;
            if ((handledFeedbackTypes & feedbackType) != feedbackType || feedbackType == 16) {
                return true;
            }
        }
        return false;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void manageServicesLocked() {
        populateEnabledServicesLocked(this.mEnabledServices);
        updateServicesStateLocked(this.mInstalledServices, this.mEnabledServices);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void unbindAllServicesLocked() {
        List<Service> services = this.mServices;
        int count = services.size();
        for (int i = 0; i < count; i++) {
            Service service = services.get(i);
            service.unbind();
            this.mComponentNameToServiceMap.remove(service.mComponentName);
        }
        services.clear();
    }

    private void populateEnabledServicesLocked(Set<ComponentName> enabledServices) {
        enabledServices.clear();
        String servicesValue = Settings.Secure.getString(this.mContext.getContentResolver(), "enabled_accessibility_services");
        if (servicesValue != null) {
            TextUtils.SimpleStringSplitter splitter = this.mStringColonSplitter;
            splitter.setString(servicesValue);
            while (splitter.hasNext()) {
                ComponentName enabledService = ComponentName.unflattenFromString(splitter.next());
                enabledServices.add(enabledService);
            }
        }
    }

    private void updateServicesStateLocked(List<ServiceInfo> installedServices, Set<ComponentName> enabledServices) {
        Map<ComponentName, Service> componentNameToServiceMap = this.mComponentNameToServiceMap;
        List<Service> services = this.mServices;
        int count = installedServices.size();
        for (int i = 0; i < count; i++) {
            ServiceInfo intalledService = installedServices.get(i);
            ComponentName componentName = new ComponentName(intalledService.packageName, intalledService.name);
            Service service = componentNameToServiceMap.get(componentName);
            if (enabledServices.contains(componentName)) {
                if (service == null) {
                    new Service(componentName).bind();
                }
            } else if (service != null) {
                service.unbind();
                componentNameToServiceMap.remove(componentName);
                services.remove(service);
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void updateClientsLocked() {
        int count = this.mClients.size();
        for (int i = 0; i < count; i++) {
            try {
                this.mClients.get(i).setEnabled(this.mIsEnabled);
            } catch (RemoteException e) {
                this.mClients.remove(i);
                count--;
            }
        }
    }

    class Service extends IAccessibilityServiceConnection.Stub implements ServiceConnection {
        ComponentName mComponentName;
        int mEventTypes;
        int mFeedbackType;
        int mId;
        Intent mIntent;
        boolean mIsActive;
        boolean mIsDefault;
        long mNotificationTimeout;
        Set<String> mPackageNames = new HashSet();
        final SparseArray<AccessibilityEvent> mPendingEvents = new SparseArray<>();
        IBinder mService;
        IEventListener mServiceInterface;

        Service(ComponentName componentName) {
            this.mId = 0;
            this.mId = AccessibilityManagerService.access$708();
            this.mComponentName = componentName;
            this.mIntent = new Intent().setComponent(this.mComponentName);
        }

        public void bind() {
            if (this.mService == null) {
                AccessibilityManagerService.this.mContext.bindService(this.mIntent, this, 1);
            }
        }

        public void unbind() {
            if (this.mService != null) {
                AccessibilityManagerService.this.mContext.unbindService(this);
            }
        }

        public boolean isConfigured() {
            return (this.mEventTypes == 0 || this.mFeedbackType == 0) ? false : true;
        }

        public void setServiceInfo(AccessibilityServiceInfo info) {
            AccessibilityManagerService.this.mCaller.obtainMessageOO(AccessibilityManagerService.DO_SET_SERVICE_INFO, info, this).sendToTarget();
        }

        @Override // android.content.ServiceConnection
        public void onServiceConnected(ComponentName componentName, IBinder service) {
            this.mService = service;
            this.mServiceInterface = IEventListener.Stub.asInterface(service);
            try {
                this.mServiceInterface.setConnection(this);
                synchronized (AccessibilityManagerService.this.mLock) {
                    if (!AccessibilityManagerService.this.mServices.contains(this)) {
                        AccessibilityManagerService.this.mServices.add(this);
                        AccessibilityManagerService.this.mComponentNameToServiceMap.put(componentName, this);
                    }
                }
            } catch (RemoteException re) {
                Log.w(AccessibilityManagerService.LOG_TAG, "Error while setting Controller for service: " + service, re);
            }
        }

        @Override // android.content.ServiceConnection
        public void onServiceDisconnected(ComponentName componentName) {
            synchronized (AccessibilityManagerService.this.mLock) {
                Service service = AccessibilityManagerService.this.mComponentNameToServiceMap.remove(componentName);
                AccessibilityManagerService.this.mServices.remove(service);
            }
        }
    }
}
