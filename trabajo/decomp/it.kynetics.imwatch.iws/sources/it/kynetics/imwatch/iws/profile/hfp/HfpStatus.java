package it.kynetics.imwatch.iws.profile.hfp;

import com.stonestreetone.bluetopiapm.HFRM;
import it.kynetics.imwatch.iws.Status;

/* loaded from: classes.dex */
class HfpStatus {
    private HFRM.CallDirection mCallDirection;
    private String mCallNumber;
    private Status mCallSetup = Status.FINISHED;
    private boolean mCalling;

    HfpStatus() {
    }

    public HFRM.CallDirection getCallDirection() {
        return this.mCallDirection;
    }

    public String getCallNumber() {
        return this.mCallNumber;
    }

    public Status getCallSetup() {
        return this.mCallSetup;
    }

    public boolean isCalling() {
        return this.mCalling || !(this.mCallSetup == null || this.mCallSetup == Status.FINISHED);
    }

    public boolean isHfpInCall() {
        return this.mCalling;
    }

    public void setCallActive(boolean z) {
        this.mCalling = z;
        if (z) {
            return;
        }
        this.mCallDirection = null;
    }

    public void setCallActive(boolean z, HFRM.CallDirection callDirection) {
        this.mCalling = z;
        if (z) {
            this.mCallDirection = callDirection;
        } else {
            this.mCallDirection = null;
        }
    }

    public void setCallDirection(HFRM.CallDirection callDirection) {
        this.mCallDirection = callDirection;
    }

    public void setCallNumber(String str) {
        this.mCallNumber = str;
    }

    public void setCallSetup(Status status) {
        this.mCallSetup = status;
        if (status == null) {
            this.mCallNumber = null;
            this.mCallDirection = null;
        }
    }

    public void setCallSetup(Status status, HFRM.CallDirection callDirection) {
        this.mCallSetup = status;
        if (this.mCallSetup != null) {
            this.mCallDirection = callDirection;
        } else {
            this.mCallNumber = null;
            this.mCallDirection = null;
        }
    }
}
