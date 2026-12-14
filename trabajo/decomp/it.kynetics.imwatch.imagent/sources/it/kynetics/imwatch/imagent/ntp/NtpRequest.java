package it.kynetics.imwatch.imagent.ntp;

import android.content.Context;
import android.provider.Settings;

/* loaded from: classes.dex */
public class NtpRequest {
    private static final String NTP_HOST = "pool.ntp.org";
    private static final int REQUEST_TIMEOUT = 5000;
    private Context mContext;
    private ClientNTP mSntpClient = new ClientNTP();

    public NtpRequest(Context context) {
        this.mContext = context;
    }

    private boolean requestTime() {
        return this.mSntpClient.requestTime(NTP_HOST, REQUEST_TIMEOUT);
    }

    public long getTime() {
        if (requestTime()) {
            return this.mSntpClient.getNtpTime();
        }
        return 0L;
    }

    public boolean isAutoTimeEnabled() {
        return Settings.System.getInt(this.mContext.getContentResolver(), "auto_time", 0) == 1;
    }
}
