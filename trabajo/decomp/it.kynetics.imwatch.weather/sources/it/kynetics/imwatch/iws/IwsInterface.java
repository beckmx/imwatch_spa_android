package it.kynetics.imwatch.iws;

import android.os.Binder;
import android.os.Bundle;
import android.os.IBinder;
import android.os.IInterface;
import android.os.Parcel;
import android.os.RemoteException;
import it.kynetics.imwatch.iws.IwsHfpCallback;

/* loaded from: classes.dex */
public interface IwsInterface extends IInterface {

    public static abstract class Stub extends Binder implements IwsInterface {
        private static final String DESCRIPTOR = "it.kynetics.imwatch.iws.IwsInterface";
        static final int TRANSACTION_addCallbackHandler = 9;
        static final int TRANSACTION_answerIncomingCall = 5;
        static final int TRANSACTION_cancelDownload = 13;
        static final int TRANSACTION_dialPhoneNumber = 7;
        static final int TRANSACTION_downloadAddressBook = 12;
        static final int TRANSACTION_getConnectedPhoneName = 17;
        static final int TRANSACTION_getCurrentCallInfo = 8;
        static final int TRANSACTION_getPreferredPhoneName = 18;
        static final int TRANSACTION_getStartCallTime = 11;
        static final int TRANSACTION_hangUpCall = 6;
        static final int TRANSACTION_isBluetoothOn = 15;
        static final int TRANSACTION_isCalling = 3;
        static final int TRANSACTION_isContactsDownloading = 14;
        static final int TRANSACTION_isHfpInCall = 4;
        static final int TRANSACTION_isHfrmConnected = 1;
        static final int TRANSACTION_isPbaConnected = 2;
        static final int TRANSACTION_muteRingtone = 19;
        static final int TRANSACTION_removeCallbackHandler = 10;
        static final int TRANSACTION_setBluetoothPower = 16;

        private static class Proxy implements IwsInterface {
            private IBinder mRemote;

            Proxy(IBinder iBinder) {
                this.mRemote = iBinder;
            }

            @Override // it.kynetics.imwatch.iws.IwsInterface
            public void addCallbackHandler(IwsHfpCallback iwsHfpCallback) throws RemoteException {
                Parcel obtain = Parcel.obtain();
                Parcel obtain2 = Parcel.obtain();
                try {
                    obtain.writeInterfaceToken(Stub.DESCRIPTOR);
                    obtain.writeStrongBinder(iwsHfpCallback != null ? iwsHfpCallback.asBinder() : null);
                    this.mRemote.transact(Stub.TRANSACTION_addCallbackHandler, obtain, obtain2, 0);
                    obtain2.readException();
                } finally {
                    obtain2.recycle();
                    obtain.recycle();
                }
            }

            @Override // it.kynetics.imwatch.iws.IwsInterface
            public int answerIncomingCall() throws RemoteException {
                Parcel obtain = Parcel.obtain();
                Parcel obtain2 = Parcel.obtain();
                try {
                    obtain.writeInterfaceToken(Stub.DESCRIPTOR);
                    this.mRemote.transact(Stub.TRANSACTION_answerIncomingCall, obtain, obtain2, 0);
                    obtain2.readException();
                    return obtain2.readInt();
                } finally {
                    obtain2.recycle();
                    obtain.recycle();
                }
            }

            @Override // android.os.IInterface
            public IBinder asBinder() {
                return this.mRemote;
            }

            @Override // it.kynetics.imwatch.iws.IwsInterface
            public int cancelDownload() throws RemoteException {
                Parcel obtain = Parcel.obtain();
                Parcel obtain2 = Parcel.obtain();
                try {
                    obtain.writeInterfaceToken(Stub.DESCRIPTOR);
                    this.mRemote.transact(Stub.TRANSACTION_cancelDownload, obtain, obtain2, 0);
                    obtain2.readException();
                    return obtain2.readInt();
                } finally {
                    obtain2.recycle();
                    obtain.recycle();
                }
            }

            @Override // it.kynetics.imwatch.iws.IwsInterface
            public int dialPhoneNumber(String str) throws RemoteException {
                Parcel obtain = Parcel.obtain();
                Parcel obtain2 = Parcel.obtain();
                try {
                    obtain.writeInterfaceToken(Stub.DESCRIPTOR);
                    obtain.writeString(str);
                    this.mRemote.transact(Stub.TRANSACTION_dialPhoneNumber, obtain, obtain2, 0);
                    obtain2.readException();
                    return obtain2.readInt();
                } finally {
                    obtain2.recycle();
                    obtain.recycle();
                }
            }

            @Override // it.kynetics.imwatch.iws.IwsInterface
            public int downloadAddressBook() throws RemoteException {
                Parcel obtain = Parcel.obtain();
                Parcel obtain2 = Parcel.obtain();
                try {
                    obtain.writeInterfaceToken(Stub.DESCRIPTOR);
                    this.mRemote.transact(Stub.TRANSACTION_downloadAddressBook, obtain, obtain2, 0);
                    obtain2.readException();
                    return obtain2.readInt();
                } finally {
                    obtain2.recycle();
                    obtain.recycle();
                }
            }

            @Override // it.kynetics.imwatch.iws.IwsInterface
            public String getConnectedPhoneName() throws RemoteException {
                Parcel obtain = Parcel.obtain();
                Parcel obtain2 = Parcel.obtain();
                try {
                    obtain.writeInterfaceToken(Stub.DESCRIPTOR);
                    this.mRemote.transact(Stub.TRANSACTION_getConnectedPhoneName, obtain, obtain2, 0);
                    obtain2.readException();
                    return obtain2.readString();
                } finally {
                    obtain2.recycle();
                    obtain.recycle();
                }
            }

            @Override // it.kynetics.imwatch.iws.IwsInterface
            public Bundle getCurrentCallInfo() throws RemoteException {
                Parcel obtain = Parcel.obtain();
                Parcel obtain2 = Parcel.obtain();
                try {
                    obtain.writeInterfaceToken(Stub.DESCRIPTOR);
                    this.mRemote.transact(8, obtain, obtain2, 0);
                    obtain2.readException();
                    return obtain2.readInt() != 0 ? (Bundle) Bundle.CREATOR.createFromParcel(obtain2) : null;
                } finally {
                    obtain2.recycle();
                    obtain.recycle();
                }
            }

            public String getInterfaceDescriptor() {
                return Stub.DESCRIPTOR;
            }

            @Override // it.kynetics.imwatch.iws.IwsInterface
            public String getPreferredPhoneName() throws RemoteException {
                Parcel obtain = Parcel.obtain();
                Parcel obtain2 = Parcel.obtain();
                try {
                    obtain.writeInterfaceToken(Stub.DESCRIPTOR);
                    this.mRemote.transact(Stub.TRANSACTION_getPreferredPhoneName, obtain, obtain2, 0);
                    obtain2.readException();
                    return obtain2.readString();
                } finally {
                    obtain2.recycle();
                    obtain.recycle();
                }
            }

            @Override // it.kynetics.imwatch.iws.IwsInterface
            public long getStartCallTime() throws RemoteException {
                Parcel obtain = Parcel.obtain();
                Parcel obtain2 = Parcel.obtain();
                try {
                    obtain.writeInterfaceToken(Stub.DESCRIPTOR);
                    this.mRemote.transact(Stub.TRANSACTION_getStartCallTime, obtain, obtain2, 0);
                    obtain2.readException();
                    return obtain2.readLong();
                } finally {
                    obtain2.recycle();
                    obtain.recycle();
                }
            }

            @Override // it.kynetics.imwatch.iws.IwsInterface
            public int hangUpCall() throws RemoteException {
                Parcel obtain = Parcel.obtain();
                Parcel obtain2 = Parcel.obtain();
                try {
                    obtain.writeInterfaceToken(Stub.DESCRIPTOR);
                    this.mRemote.transact(Stub.TRANSACTION_hangUpCall, obtain, obtain2, 0);
                    obtain2.readException();
                    return obtain2.readInt();
                } finally {
                    obtain2.recycle();
                    obtain.recycle();
                }
            }

            @Override // it.kynetics.imwatch.iws.IwsInterface
            public boolean isBluetoothOn() throws RemoteException {
                Parcel obtain = Parcel.obtain();
                Parcel obtain2 = Parcel.obtain();
                try {
                    obtain.writeInterfaceToken(Stub.DESCRIPTOR);
                    this.mRemote.transact(Stub.TRANSACTION_isBluetoothOn, obtain, obtain2, 0);
                    obtain2.readException();
                    return obtain2.readInt() != 0;
                } finally {
                    obtain2.recycle();
                    obtain.recycle();
                }
            }

            @Override // it.kynetics.imwatch.iws.IwsInterface
            public boolean isCalling() throws RemoteException {
                Parcel obtain = Parcel.obtain();
                Parcel obtain2 = Parcel.obtain();
                try {
                    obtain.writeInterfaceToken(Stub.DESCRIPTOR);
                    this.mRemote.transact(Stub.TRANSACTION_isCalling, obtain, obtain2, 0);
                    obtain2.readException();
                    return obtain2.readInt() != 0;
                } finally {
                    obtain2.recycle();
                    obtain.recycle();
                }
            }

            @Override // it.kynetics.imwatch.iws.IwsInterface
            public boolean isContactsDownloading() throws RemoteException {
                Parcel obtain = Parcel.obtain();
                Parcel obtain2 = Parcel.obtain();
                try {
                    obtain.writeInterfaceToken(Stub.DESCRIPTOR);
                    this.mRemote.transact(Stub.TRANSACTION_isContactsDownloading, obtain, obtain2, 0);
                    obtain2.readException();
                    return obtain2.readInt() != 0;
                } finally {
                    obtain2.recycle();
                    obtain.recycle();
                }
            }

            @Override // it.kynetics.imwatch.iws.IwsInterface
            public boolean isHfpInCall() throws RemoteException {
                Parcel obtain = Parcel.obtain();
                Parcel obtain2 = Parcel.obtain();
                try {
                    obtain.writeInterfaceToken(Stub.DESCRIPTOR);
                    this.mRemote.transact(4, obtain, obtain2, 0);
                    obtain2.readException();
                    return obtain2.readInt() != 0;
                } finally {
                    obtain2.recycle();
                    obtain.recycle();
                }
            }

            @Override // it.kynetics.imwatch.iws.IwsInterface
            public boolean isHfrmConnected() throws RemoteException {
                Parcel obtain = Parcel.obtain();
                Parcel obtain2 = Parcel.obtain();
                try {
                    obtain.writeInterfaceToken(Stub.DESCRIPTOR);
                    this.mRemote.transact(1, obtain, obtain2, 0);
                    obtain2.readException();
                    return obtain2.readInt() != 0;
                } finally {
                    obtain2.recycle();
                    obtain.recycle();
                }
            }

            @Override // it.kynetics.imwatch.iws.IwsInterface
            public boolean isPbaConnected() throws RemoteException {
                Parcel obtain = Parcel.obtain();
                Parcel obtain2 = Parcel.obtain();
                try {
                    obtain.writeInterfaceToken(Stub.DESCRIPTOR);
                    this.mRemote.transact(2, obtain, obtain2, 0);
                    obtain2.readException();
                    return obtain2.readInt() != 0;
                } finally {
                    obtain2.recycle();
                    obtain.recycle();
                }
            }

            @Override // it.kynetics.imwatch.iws.IwsInterface
            public void muteRingtone() throws RemoteException {
                Parcel obtain = Parcel.obtain();
                Parcel obtain2 = Parcel.obtain();
                try {
                    obtain.writeInterfaceToken(Stub.DESCRIPTOR);
                    this.mRemote.transact(19, obtain, obtain2, 0);
                    obtain2.readException();
                } finally {
                    obtain2.recycle();
                    obtain.recycle();
                }
            }

            @Override // it.kynetics.imwatch.iws.IwsInterface
            public void removeCallbackHandler(IwsHfpCallback iwsHfpCallback) throws RemoteException {
                Parcel obtain = Parcel.obtain();
                Parcel obtain2 = Parcel.obtain();
                try {
                    obtain.writeInterfaceToken(Stub.DESCRIPTOR);
                    obtain.writeStrongBinder(iwsHfpCallback != null ? iwsHfpCallback.asBinder() : null);
                    this.mRemote.transact(Stub.TRANSACTION_removeCallbackHandler, obtain, obtain2, 0);
                    obtain2.readException();
                } finally {
                    obtain2.recycle();
                    obtain.recycle();
                }
            }

            @Override // it.kynetics.imwatch.iws.IwsInterface
            public void setBluetoothPower(boolean z) throws RemoteException {
                Parcel obtain = Parcel.obtain();
                Parcel obtain2 = Parcel.obtain();
                try {
                    obtain.writeInterfaceToken(Stub.DESCRIPTOR);
                    obtain.writeInt(z ? 1 : 0);
                    this.mRemote.transact(16, obtain, obtain2, 0);
                    obtain2.readException();
                } finally {
                    obtain2.recycle();
                    obtain.recycle();
                }
            }
        }

        public Stub() {
            attachInterface(this, DESCRIPTOR);
        }

        public static IwsInterface asInterface(IBinder iBinder) {
            if (iBinder == null) {
                return null;
            }
            IInterface queryLocalInterface = iBinder.queryLocalInterface(DESCRIPTOR);
            return (queryLocalInterface == null || !(queryLocalInterface instanceof IwsInterface)) ? new Proxy(iBinder) : (IwsInterface) queryLocalInterface;
        }

        @Override // android.os.IInterface
        public IBinder asBinder() {
            return this;
        }

        @Override // android.os.Binder
        public boolean onTransact(int i, Parcel parcel, Parcel parcel2, int i2) throws RemoteException {
            switch (i) {
                case 1:
                    parcel.enforceInterface(DESCRIPTOR);
                    boolean isHfrmConnected = isHfrmConnected();
                    parcel2.writeNoException();
                    parcel2.writeInt(isHfrmConnected ? 1 : 0);
                    return true;
                case 2:
                    parcel.enforceInterface(DESCRIPTOR);
                    boolean isPbaConnected = isPbaConnected();
                    parcel2.writeNoException();
                    parcel2.writeInt(isPbaConnected ? 1 : 0);
                    return true;
                case TRANSACTION_isCalling /* 3 */:
                    parcel.enforceInterface(DESCRIPTOR);
                    boolean isCalling = isCalling();
                    parcel2.writeNoException();
                    parcel2.writeInt(isCalling ? 1 : 0);
                    return true;
                case 4:
                    parcel.enforceInterface(DESCRIPTOR);
                    boolean isHfpInCall = isHfpInCall();
                    parcel2.writeNoException();
                    parcel2.writeInt(isHfpInCall ? 1 : 0);
                    return true;
                case TRANSACTION_answerIncomingCall /* 5 */:
                    parcel.enforceInterface(DESCRIPTOR);
                    int answerIncomingCall = answerIncomingCall();
                    parcel2.writeNoException();
                    parcel2.writeInt(answerIncomingCall);
                    return true;
                case TRANSACTION_hangUpCall /* 6 */:
                    parcel.enforceInterface(DESCRIPTOR);
                    int hangUpCall = hangUpCall();
                    parcel2.writeNoException();
                    parcel2.writeInt(hangUpCall);
                    return true;
                case TRANSACTION_dialPhoneNumber /* 7 */:
                    parcel.enforceInterface(DESCRIPTOR);
                    int dialPhoneNumber = dialPhoneNumber(parcel.readString());
                    parcel2.writeNoException();
                    parcel2.writeInt(dialPhoneNumber);
                    return true;
                case 8:
                    parcel.enforceInterface(DESCRIPTOR);
                    Bundle currentCallInfo = getCurrentCallInfo();
                    parcel2.writeNoException();
                    if (currentCallInfo == null) {
                        parcel2.writeInt(0);
                        return true;
                    }
                    parcel2.writeInt(1);
                    currentCallInfo.writeToParcel(parcel2, 1);
                    return true;
                case TRANSACTION_addCallbackHandler /* 9 */:
                    parcel.enforceInterface(DESCRIPTOR);
                    addCallbackHandler(IwsHfpCallback.Stub.asInterface(parcel.readStrongBinder()));
                    parcel2.writeNoException();
                    return true;
                case TRANSACTION_removeCallbackHandler /* 10 */:
                    parcel.enforceInterface(DESCRIPTOR);
                    removeCallbackHandler(IwsHfpCallback.Stub.asInterface(parcel.readStrongBinder()));
                    parcel2.writeNoException();
                    return true;
                case TRANSACTION_getStartCallTime /* 11 */:
                    parcel.enforceInterface(DESCRIPTOR);
                    long startCallTime = getStartCallTime();
                    parcel2.writeNoException();
                    parcel2.writeLong(startCallTime);
                    return true;
                case TRANSACTION_downloadAddressBook /* 12 */:
                    parcel.enforceInterface(DESCRIPTOR);
                    int downloadAddressBook = downloadAddressBook();
                    parcel2.writeNoException();
                    parcel2.writeInt(downloadAddressBook);
                    return true;
                case TRANSACTION_cancelDownload /* 13 */:
                    parcel.enforceInterface(DESCRIPTOR);
                    int cancelDownload = cancelDownload();
                    parcel2.writeNoException();
                    parcel2.writeInt(cancelDownload);
                    return true;
                case TRANSACTION_isContactsDownloading /* 14 */:
                    parcel.enforceInterface(DESCRIPTOR);
                    boolean isContactsDownloading = isContactsDownloading();
                    parcel2.writeNoException();
                    parcel2.writeInt(isContactsDownloading ? 1 : 0);
                    return true;
                case TRANSACTION_isBluetoothOn /* 15 */:
                    parcel.enforceInterface(DESCRIPTOR);
                    boolean isBluetoothOn = isBluetoothOn();
                    parcel2.writeNoException();
                    parcel2.writeInt(isBluetoothOn ? 1 : 0);
                    return true;
                case 16:
                    parcel.enforceInterface(DESCRIPTOR);
                    setBluetoothPower(parcel.readInt() != 0);
                    parcel2.writeNoException();
                    return true;
                case TRANSACTION_getConnectedPhoneName /* 17 */:
                    parcel.enforceInterface(DESCRIPTOR);
                    String connectedPhoneName = getConnectedPhoneName();
                    parcel2.writeNoException();
                    parcel2.writeString(connectedPhoneName);
                    return true;
                case TRANSACTION_getPreferredPhoneName /* 18 */:
                    parcel.enforceInterface(DESCRIPTOR);
                    String preferredPhoneName = getPreferredPhoneName();
                    parcel2.writeNoException();
                    parcel2.writeString(preferredPhoneName);
                    return true;
                case 19:
                    parcel.enforceInterface(DESCRIPTOR);
                    muteRingtone();
                    parcel2.writeNoException();
                    return true;
                case 1598968902:
                    parcel2.writeString(DESCRIPTOR);
                    return true;
                default:
                    return super.onTransact(i, parcel, parcel2, i2);
            }
        }
    }

    void addCallbackHandler(IwsHfpCallback iwsHfpCallback) throws RemoteException;

    int answerIncomingCall() throws RemoteException;

    int cancelDownload() throws RemoteException;

    int dialPhoneNumber(String str) throws RemoteException;

    int downloadAddressBook() throws RemoteException;

    String getConnectedPhoneName() throws RemoteException;

    Bundle getCurrentCallInfo() throws RemoteException;

    String getPreferredPhoneName() throws RemoteException;

    long getStartCallTime() throws RemoteException;

    int hangUpCall() throws RemoteException;

    boolean isBluetoothOn() throws RemoteException;

    boolean isCalling() throws RemoteException;

    boolean isContactsDownloading() throws RemoteException;

    boolean isHfpInCall() throws RemoteException;

    boolean isHfrmConnected() throws RemoteException;

    boolean isPbaConnected() throws RemoteException;

    void muteRingtone() throws RemoteException;

    void removeCallbackHandler(IwsHfpCallback iwsHfpCallback) throws RemoteException;

    void setBluetoothPower(boolean z) throws RemoteException;
}
