package com.android.server.status;

import android.os.IBinder;
import android.view.View;
import java.util.ArrayList;

/* loaded from: classes.dex */
class NotificationViewList {
    private ArrayList<StatusBarNotification> mOngoing = new ArrayList<>();
    private ArrayList<StatusBarNotification> mLatest = new ArrayList<>();

    NotificationViewList() {
    }

    private static final int indexInList(ArrayList<StatusBarNotification> list, NotificationData n) {
        int N = list.size();
        for (int i = 0; i < N; i++) {
            StatusBarNotification that = list.get(i);
            if (that.data == n) {
                return i;
            }
        }
        return -1;
    }

    int getIconIndex(NotificationData n) {
        this.mOngoing.size();
        int latestSize = this.mLatest.size();
        if (n.ongoingEvent) {
            int index = indexInList(this.mOngoing, n);
            if (index >= 0) {
                return latestSize + index + 1;
            }
            return -1;
        }
        return indexInList(this.mLatest, n) + 1;
    }

    void remove(StatusBarNotification notification) {
        NotificationData n = notification.data;
        int index = indexInList(this.mOngoing, n);
        if (index >= 0) {
            this.mOngoing.remove(index);
            return;
        }
        int index2 = indexInList(this.mLatest, n);
        if (index2 >= 0) {
            this.mLatest.remove(index2);
        }
    }

    ArrayList<StatusBarNotification> notificationsForPackage(String packageName) {
        ArrayList<StatusBarNotification> list = new ArrayList<>();
        int N = this.mOngoing.size();
        for (int i = 0; i < N; i++) {
            if (matchPackage(this.mOngoing.get(i), packageName)) {
                list.add(this.mOngoing.get(i));
            }
        }
        int N2 = this.mLatest.size();
        for (int i2 = 0; i2 < N2; i2++) {
            if (matchPackage(this.mLatest.get(i2), packageName)) {
                list.add(this.mLatest.get(i2));
            }
        }
        return list;
    }

    private final boolean matchPackage(StatusBarNotification snb, String packageName) {
        if (snb.data.contentIntent != null) {
            if (snb.data.contentIntent.getTargetPackage().equals(packageName)) {
                return true;
            }
        } else if (snb.data.pkg != null && snb.data.pkg.equals(packageName)) {
            return true;
        }
        return false;
    }

    private static final int indexForKey(ArrayList<StatusBarNotification> list, IBinder key) {
        int N = list.size();
        for (int i = 0; i < N; i++) {
            if (list.get(i).key == key) {
                return i;
            }
        }
        return -1;
    }

    StatusBarNotification get(IBinder key) {
        int index = indexForKey(this.mOngoing, key);
        if (index >= 0) {
            return this.mOngoing.get(index);
        }
        int index2 = indexForKey(this.mLatest, key);
        if (index2 >= 0) {
            return this.mLatest.get(index2);
        }
        return null;
    }

    int getExpandedIndex(StatusBarNotification notification) {
        ArrayList<StatusBarNotification> list = notification.data.ongoingEvent ? this.mOngoing : this.mLatest;
        return (list.size() - indexForKey(list, notification.key)) - 1;
    }

    void clearViews() {
        int N = this.mOngoing.size();
        for (int i = 0; i < N; i++) {
            this.mOngoing.get(i).view = null;
        }
        int N2 = this.mLatest.size();
        for (int i2 = 0; i2 < N2; i2++) {
            this.mLatest.get(i2).view = null;
        }
    }

    int ongoingCount() {
        return this.mOngoing.size();
    }

    int latestCount() {
        return this.mLatest.size();
    }

    StatusBarNotification getOngoing(int index) {
        return this.mOngoing.get(index);
    }

    StatusBarNotification getLatest(int index) {
        return this.mLatest.get(index);
    }

    int size() {
        return this.mOngoing.size() + this.mLatest.size();
    }

    void add(StatusBarNotification notification) {
        ArrayList<StatusBarNotification> list = notification.data.ongoingEvent ? this.mOngoing : this.mLatest;
        long when = notification.data.when;
        int N = list.size();
        int index = N;
        int i = 0;
        while (true) {
            if (i >= N) {
                break;
            }
            StatusBarNotification that = list.get(i);
            if (that.data.when <= when) {
                i++;
            } else {
                index = i;
                break;
            }
        }
        list.add(index, notification);
    }

    StatusBarNotification get(View view) {
        int N = this.mOngoing.size();
        for (int i = 0; i < N; i++) {
            StatusBarNotification notification = this.mOngoing.get(i);
            View v = notification.view;
            if (v == view) {
                return notification;
            }
        }
        int N2 = this.mLatest.size();
        for (int i2 = 0; i2 < N2; i2++) {
            StatusBarNotification notification2 = this.mLatest.get(i2);
            View v2 = notification2.view;
            if (v2 == view) {
                return notification2;
            }
        }
        return null;
    }

    void update(StatusBarNotification notification) {
        remove(notification);
        add(notification);
    }

    boolean hasClearableItems() {
        int N = this.mLatest.size();
        for (int i = 0; i < N; i++) {
            if (this.mLatest.get(i).data.clearable) {
                return true;
            }
        }
        return false;
    }
}
