package it.kynetics.imwatch.iws;

import android.os.Parcel;
import android.os.Parcelable;

/* loaded from: classes.dex */
public enum Status implements Parcelable {
    INCOMING_CALL(0),
    DIALING(1),
    NOTIFYING_REMOTE(2),
    IN_CALL(3),
    HANGING_UP(4),
    FINISHED(5),
    UNKNOWN(6);

    public static final Parcelable.Creator<Status> CREATOR = new Parcelable.Creator<Status>() { // from class: it.kynetics.imwatch.iws.Status.1
        /* JADX WARN: Can't rename method to resolve collision */
        @Override // android.os.Parcelable.Creator
        public Status createFromParcel(Parcel source) {
            return Status.values()[source.readInt()];
        }

        /* JADX WARN: Can't rename method to resolve collision */
        @Override // android.os.Parcelable.Creator
        public Status[] newArray(int size) {
            return new Status[size];
        }
    };
    public static final String EXTRA_CALL_STATUS = "CallDirection";
    private final int mStatus;

    Status(int status) {
        this.mStatus = status;
    }

    public int getStatus() {
        return this.mStatus;
    }

    @Override // android.os.Parcelable
    public int describeContents() {
        return 0;
    }

    @Override // android.os.Parcelable
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeInt(ordinal());
    }
}
