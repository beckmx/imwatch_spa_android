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

        public Stub() {
            attachInterface(this, DESCRIPTOR);
        }

        public static IwsInterface asInterface(IBinder obj) {
            if (obj == null) {
                return null;
            }
            IInterface iin = obj.queryLocalInterface(DESCRIPTOR);
            if (iin != null && (iin instanceof IwsInterface)) {
                return (IwsInterface) iin;
            }
            return new Proxy(obj);
        }

        @Override // android.os.IInterface
        public IBinder asBinder() {
            return this;
        }

        @Override // android.os.Binder
        public boolean onTransact(int code, Parcel data, Parcel reply, int flags) throws RemoteException {
            switch (code) {
                case 1:
                    data.enforceInterface(DESCRIPTOR);
                    boolean _result = isHfrmConnected();
                    reply.writeNoException();
                    reply.writeInt(_result ? 1 : 0);
                    return true;
                case 2:
                    data.enforceInterface(DESCRIPTOR);
                    boolean _result2 = isPbaConnected();
                    reply.writeNoException();
                    reply.writeInt(_result2 ? 1 : 0);
                    return true;
                case 3:
                    data.enforceInterface(DESCRIPTOR);
                    boolean _result3 = isCalling();
                    reply.writeNoException();
                    reply.writeInt(_result3 ? 1 : 0);
                    return true;
                case 4:
                    data.enforceInterface(DESCRIPTOR);
                    boolean _result4 = isHfpInCall();
                    reply.writeNoException();
                    reply.writeInt(_result4 ? 1 : 0);
                    return true;
                case 5:
                    data.enforceInterface(DESCRIPTOR);
                    int _result5 = answerIncomingCall();
                    reply.writeNoException();
                    reply.writeInt(_result5);
                    return true;
                case 6:
                    data.enforceInterface(DESCRIPTOR);
                    int _result6 = hangUpCall();
                    reply.writeNoException();
                    reply.writeInt(_result6);
                    return true;
                case 7:
                    data.enforceInterface(DESCRIPTOR);
                    String _arg0 = data.readString();
                    int _result7 = dialPhoneNumber(_arg0);
                    reply.writeNoException();
                    reply.writeInt(_result7);
                    return true;
                case 8:
                    data.enforceInterface(DESCRIPTOR);
                    Bundle _result8 = getCurrentCallInfo();
                    reply.writeNoException();
                    if (_result8 != null) {
                        reply.writeInt(1);
                        _result8.writeToParcel(reply, 1);
                        return true;
                    }
                    reply.writeInt(0);
                    return true;
                case 9:
                    data.enforceInterface(DESCRIPTOR);
                    IwsHfpCallback _arg02 = IwsHfpCallback.Stub.asInterface(data.readStrongBinder());
                    addCallbackHandler(_arg02);
                    reply.writeNoException();
                    return true;
                case 10:
                    data.enforceInterface(DESCRIPTOR);
                    IwsHfpCallback _arg03 = IwsHfpCallback.Stub.asInterface(data.readStrongBinder());
                    removeCallbackHandler(_arg03);
                    reply.writeNoException();
                    return true;
                case 11:
                    data.enforceInterface(DESCRIPTOR);
                    long _result9 = getStartCallTime();
                    reply.writeNoException();
                    reply.writeLong(_result9);
                    return true;
                case 12:
                    data.enforceInterface(DESCRIPTOR);
                    int _result10 = downloadAddressBook();
                    reply.writeNoException();
                    reply.writeInt(_result10);
                    return true;
                case 13:
                    data.enforceInterface(DESCRIPTOR);
                    int _result11 = cancelDownload();
                    reply.writeNoException();
                    reply.writeInt(_result11);
                    return true;
                case 14:
                    data.enforceInterface(DESCRIPTOR);
                    boolean _result12 = isContactsDownloading();
                    reply.writeNoException();
                    reply.writeInt(_result12 ? 1 : 0);
                    return true;
                case TRANSACTION_isBluetoothOn /* 15 */:
                    data.enforceInterface(DESCRIPTOR);
                    boolean _result13 = isBluetoothOn();
                    reply.writeNoException();
                    reply.writeInt(_result13 ? 1 : 0);
                    return true;
                case 16:
                    data.enforceInterface(DESCRIPTOR);
                    boolean _arg04 = data.readInt() != 0;
                    setBluetoothPower(_arg04);
                    reply.writeNoException();
                    return true;
                case TRANSACTION_getConnectedPhoneName /* 17 */:
                    data.enforceInterface(DESCRIPTOR);
                    String _result14 = getConnectedPhoneName();
                    reply.writeNoException();
                    reply.writeString(_result14);
                    return true;
                case TRANSACTION_getPreferredPhoneName /* 18 */:
                    data.enforceInterface(DESCRIPTOR);
                    String _result15 = getPreferredPhoneName();
                    reply.writeNoException();
                    reply.writeString(_result15);
                    return true;
                case 19:
                    data.enforceInterface(DESCRIPTOR);
                    muteRingtone();
                    reply.writeNoException();
                    return true;
                case 1598968902:
                    reply.writeString(DESCRIPTOR);
                    return true;
                default:
                    return super.onTransact(code, data, reply, flags);
            }
        }

        private static class Proxy implements IwsInterface {
            private IBinder mRemote;

            Proxy(IBinder remote) {
                this.mRemote = remote;
            }

            @Override // android.os.IInterface
            public IBinder asBinder() {
                return this.mRemote;
            }

            public String getInterfaceDescriptor() {
                return Stub.DESCRIPTOR;
            }

            @Override // it.kynetics.imwatch.iws.IwsInterface
            public boolean isHfrmConnected() throws RemoteException {
                Parcel _data = Parcel.obtain();
                Parcel _reply = Parcel.obtain();
                try {
                    _data.writeInterfaceToken(Stub.DESCRIPTOR);
                    this.mRemote.transact(1, _data, _reply, 0);
                    _reply.readException();
                    boolean _result = _reply.readInt() != 0;
                    return _result;
                } finally {
                    _reply.recycle();
                    _data.recycle();
                }
            }

            @Override // it.kynetics.imwatch.iws.IwsInterface
            public boolean isPbaConnected() throws RemoteException {
                Parcel _data = Parcel.obtain();
                Parcel _reply = Parcel.obtain();
                try {
                    _data.writeInterfaceToken(Stub.DESCRIPTOR);
                    this.mRemote.transact(2, _data, _reply, 0);
                    _reply.readException();
                    boolean _result = _reply.readInt() != 0;
                    return _result;
                } finally {
                    _reply.recycle();
                    _data.recycle();
                }
            }

            @Override // it.kynetics.imwatch.iws.IwsInterface
            public boolean isCalling() throws RemoteException {
                Parcel _data = Parcel.obtain();
                Parcel _reply = Parcel.obtain();
                try {
                    _data.writeInterfaceToken(Stub.DESCRIPTOR);
                    this.mRemote.transact(3, _data, _reply, 0);
                    _reply.readException();
                    boolean _result = _reply.readInt() != 0;
                    return _result;
                } finally {
                    _reply.recycle();
                    _data.recycle();
                }
            }

            @Override // it.kynetics.imwatch.iws.IwsInterface
            public boolean isHfpInCall() throws RemoteException {
                Parcel _data = Parcel.obtain();
                Parcel _reply = Parcel.obtain();
                try {
                    _data.writeInterfaceToken(Stub.DESCRIPTOR);
                    this.mRemote.transact(4, _data, _reply, 0);
                    _reply.readException();
                    boolean _result = _reply.readInt() != 0;
                    return _result;
                } finally {
                    _reply.recycle();
                    _data.recycle();
                }
            }

            @Override // it.kynetics.imwatch.iws.IwsInterface
            public int answerIncomingCall() throws RemoteException {
                Parcel _data = Parcel.obtain();
                Parcel _reply = Parcel.obtain();
                try {
                    _data.writeInterfaceToken(Stub.DESCRIPTOR);
                    this.mRemote.transact(5, _data, _reply, 0);
                    _reply.readException();
                    int _result = _reply.readInt();
                    return _result;
                } finally {
                    _reply.recycle();
                    _data.recycle();
                }
            }

            @Override // it.kynetics.imwatch.iws.IwsInterface
            public int hangUpCall() throws RemoteException {
                Parcel _data = Parcel.obtain();
                Parcel _reply = Parcel.obtain();
                try {
                    _data.writeInterfaceToken(Stub.DESCRIPTOR);
                    this.mRemote.transact(6, _data, _reply, 0);
                    _reply.readException();
                    int _result = _reply.readInt();
                    return _result;
                } finally {
                    _reply.recycle();
                    _data.recycle();
                }
            }

            @Override // it.kynetics.imwatch.iws.IwsInterface
            public int dialPhoneNumber(String number) throws RemoteException {
                Parcel _data = Parcel.obtain();
                Parcel _reply = Parcel.obtain();
                try {
                    _data.writeInterfaceToken(Stub.DESCRIPTOR);
                    _data.writeString(number);
                    this.mRemote.transact(7, _data, _reply, 0);
                    _reply.readException();
                    int _result = _reply.readInt();
                    return _result;
                } finally {
                    _reply.recycle();
                    _data.recycle();
                }
            }

            @Override // it.kynetics.imwatch.iws.IwsInterface
            public Bundle getCurrentCallInfo() throws RemoteException {
                Bundle _result;
                Parcel _data = Parcel.obtain();
                Parcel _reply = Parcel.obtain();
                try {
                    _data.writeInterfaceToken(Stub.DESCRIPTOR);
                    this.mRemote.transact(8, _data, _reply, 0);
                    _reply.readException();
                    if (_reply.readInt() != 0) {
                        _result = (Bundle) Bundle.CREATOR.createFromParcel(_reply);
                    } else {
                        _result = null;
                    }
                    return _result;
                } finally {
                    _reply.recycle();
                    _data.recycle();
                }
            }

            @Override // it.kynetics.imwatch.iws.IwsInterface
            public void addCallbackHandler(IwsHfpCallback ch) throws RemoteException {
                Parcel _data = Parcel.obtain();
                Parcel _reply = Parcel.obtain();
                try {
                    _data.writeInterfaceToken(Stub.DESCRIPTOR);
                    _data.writeStrongBinder(ch != null ? ch.asBinder() : null);
                    this.mRemote.transact(9, _data, _reply, 0);
                    _reply.readException();
                } finally {
                    _reply.recycle();
                    _data.recycle();
                }
            }

            @Override // it.kynetics.imwatch.iws.IwsInterface
            public void removeCallbackHandler(IwsHfpCallback ch) throws RemoteException {
                Parcel _data = Parcel.obtain();
                Parcel _reply = Parcel.obtain();
                try {
                    _data.writeInterfaceToken(Stub.DESCRIPTOR);
                    _data.writeStrongBinder(ch != null ? ch.asBinder() : null);
                    this.mRemote.transact(10, _data, _reply, 0);
                    _reply.readException();
                } finally {
                    _reply.recycle();
                    _data.recycle();
                }
            }

            @Override // it.kynetics.imwatch.iws.IwsInterface
            public long getStartCallTime() throws RemoteException {
                Parcel _data = Parcel.obtain();
                Parcel _reply = Parcel.obtain();
                try {
                    _data.writeInterfaceToken(Stub.DESCRIPTOR);
                    this.mRemote.transact(11, _data, _reply, 0);
                    _reply.readException();
                    long _result = _reply.readLong();
                    return _result;
                } finally {
                    _reply.recycle();
                    _data.recycle();
                }
            }

            @Override // it.kynetics.imwatch.iws.IwsInterface
            public int downloadAddressBook() throws RemoteException {
                Parcel _data = Parcel.obtain();
                Parcel _reply = Parcel.obtain();
                try {
                    _data.writeInterfaceToken(Stub.DESCRIPTOR);
                    this.mRemote.transact(12, _data, _reply, 0);
                    _reply.readException();
                    int _result = _reply.readInt();
                    return _result;
                } finally {
                    _reply.recycle();
                    _data.recycle();
                }
            }

            @Override // it.kynetics.imwatch.iws.IwsInterface
            public int cancelDownload() throws RemoteException {
                Parcel _data = Parcel.obtain();
                Parcel _reply = Parcel.obtain();
                try {
                    _data.writeInterfaceToken(Stub.DESCRIPTOR);
                    this.mRemote.transact(13, _data, _reply, 0);
                    _reply.readException();
                    int _result = _reply.readInt();
                    return _result;
                } finally {
                    _reply.recycle();
                    _data.recycle();
                }
            }

            @Override // it.kynetics.imwatch.iws.IwsInterface
            public boolean isContactsDownloading() throws RemoteException {
                Parcel _data = Parcel.obtain();
                Parcel _reply = Parcel.obtain();
                try {
                    _data.writeInterfaceToken(Stub.DESCRIPTOR);
                    this.mRemote.transact(14, _data, _reply, 0);
                    _reply.readException();
                    boolean _result = _reply.readInt() != 0;
                    return _result;
                } finally {
                    _reply.recycle();
                    _data.recycle();
                }
            }

            @Override // it.kynetics.imwatch.iws.IwsInterface
            public boolean isBluetoothOn() throws RemoteException {
                Parcel _data = Parcel.obtain();
                Parcel _reply = Parcel.obtain();
                try {
                    _data.writeInterfaceToken(Stub.DESCRIPTOR);
                    this.mRemote.transact(Stub.TRANSACTION_isBluetoothOn, _data, _reply, 0);
                    _reply.readException();
                    boolean _result = _reply.readInt() != 0;
                    return _result;
                } finally {
                    _reply.recycle();
                    _data.recycle();
                }
            }

            @Override // it.kynetics.imwatch.iws.IwsInterface
            public void setBluetoothPower(boolean powerOn) throws RemoteException {
                Parcel _data = Parcel.obtain();
                Parcel _reply = Parcel.obtain();
                try {
                    _data.writeInterfaceToken(Stub.DESCRIPTOR);
                    _data.writeInt(powerOn ? 1 : 0);
                    this.mRemote.transact(16, _data, _reply, 0);
                    _reply.readException();
                } finally {
                    _reply.recycle();
                    _data.recycle();
                }
            }

            @Override // it.kynetics.imwatch.iws.IwsInterface
            public String getConnectedPhoneName() throws RemoteException {
                Parcel _data = Parcel.obtain();
                Parcel _reply = Parcel.obtain();
                try {
                    _data.writeInterfaceToken(Stub.DESCRIPTOR);
                    this.mRemote.transact(Stub.TRANSACTION_getConnectedPhoneName, _data, _reply, 0);
                    _reply.readException();
                    String _result = _reply.readString();
                    return _result;
                } finally {
                    _reply.recycle();
                    _data.recycle();
                }
            }

            @Override // it.kynetics.imwatch.iws.IwsInterface
            public String getPreferredPhoneName() throws RemoteException {
                Parcel _data = Parcel.obtain();
                Parcel _reply = Parcel.obtain();
                try {
                    _data.writeInterfaceToken(Stub.DESCRIPTOR);
                    this.mRemote.transact(Stub.TRANSACTION_getPreferredPhoneName, _data, _reply, 0);
                    _reply.readException();
                    String _result = _reply.readString();
                    return _result;
                } finally {
                    _reply.recycle();
                    _data.recycle();
                }
            }

            @Override // it.kynetics.imwatch.iws.IwsInterface
            public void muteRingtone() throws RemoteException {
                Parcel _data = Parcel.obtain();
                Parcel _reply = Parcel.obtain();
                try {
                    _data.writeInterfaceToken(Stub.DESCRIPTOR);
                    this.mRemote.transact(19, _data, _reply, 0);
                    _reply.readException();
                } finally {
                    _reply.recycle();
                    _data.recycle();
                }
            }
        }
    }
}
