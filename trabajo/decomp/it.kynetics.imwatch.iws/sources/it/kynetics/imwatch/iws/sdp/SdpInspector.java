package it.kynetics.imwatch.iws.sdp;

import android.util.Log;
import it.imwatch.common.util.Base64;
import it.kynetics.imwatch.imagent.ImAgentConstants;
import it.kynetics.imwatch.iws.devm.DevmHelper;
import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.UUID;
import net.sourceforge.cardme.util.Base64;
import org.apache.commons.codec.binary.BaseNCodec;

/* loaded from: classes.dex */
public final class SdpInspector {
    private static final short HANDSFREE_AGW_SVCLASS_ID = 4383;
    private static final short NAP_SVCLASS_ID = 4374;
    private static final short PBAP_PSE_SVCLASS_ID = 4399;
    private static final short RFCOMM_UUID = 3;
    private static final byte SDP_ALT16 = 62;
    private static final byte SDP_ALT32 = 63;
    private static final byte SDP_ALT8 = 61;
    private static final short SDP_ATTR_PROTO_DESC_LIST = 4;
    private static final short SDP_ATTR_SVCLASS_ID_LIST = 1;
    private static final byte SDP_BOOL = 40;
    private static final byte SDP_INT128 = 20;
    private static final byte SDP_INT16 = 17;
    private static final byte SDP_INT32 = 18;
    private static final byte SDP_INT64 = 19;
    private static final byte SDP_INT8 = 16;
    private static final byte SDP_SEQ16 = 54;
    private static final byte SDP_SEQ32 = 55;
    private static final byte SDP_SEQ8 = 53;
    private static final byte SDP_TEXT_STR16 = 38;
    private static final byte SDP_TEXT_STR32 = 39;
    private static final byte SDP_TEXT_STR8 = 37;
    private static final byte SDP_UINT128 = 12;
    private static final byte SDP_UINT16 = 9;
    private static final byte SDP_UINT32 = 10;
    private static final byte SDP_UINT64 = 11;
    private static final byte SDP_UINT8 = 8;
    private static final byte SDP_URL_STR16 = 70;
    private static final byte SDP_URL_STR32 = 71;
    private static final byte SDP_URL_STR8 = 69;
    private static final byte SDP_UUID128 = 28;
    private static final byte SDP_UUID16 = 25;
    private static final byte SDP_UUID32 = 26;
    private static final String TAG = SdpInspector.class.getSimpleName();
    private static final SizedValue<UUID> RFCOMM_UUID_UUID = new SizedValue<>(new UUID(0, 3), SizedValue.Size.S16);
    private static final SizedValue<UUID> HANDSFREE_AGW_SVCLASS_ID_UUID = new SizedValue<>(new UUID(0, 4383), SizedValue.Size.S16);
    private static final SizedValue<UUID> PBAP_PSE_SVCLASS_ID_UUID = new SizedValue<>(new UUID(0, 4399), SizedValue.Size.S16);
    private static final SizedValue<UUID> NAP_SVCLASS_ID_UUID = new SizedValue<>(new UUID(0, 4374), SizedValue.Size.S16);

    static class Alt extends Sequence {
        Alt(List<Element> list) {
            super(list);
        }
    }

    public static final class BtSupport {
        public final int HFRP_PORT;
        public final boolean NAP_SUPPORT;
        public final int PBAP_PORT;

        public BtSupport(int i, int i2, boolean z) {
            this.PBAP_PORT = i;
            this.HFRP_PORT = i2;
            this.NAP_SUPPORT = z;
        }
    }

    interface Element {
    }

    static class NumericValue<T extends Number> extends SizedValue<T> {
        private final boolean signed;

        NumericValue(T t, SizedValue.Size size, boolean z) {
            super(t, size);
            this.signed = z;
        }

        @Override // it.kynetics.imwatch.iws.sdp.SdpInspector.SizedValue, it.kynetics.imwatch.iws.sdp.SdpInspector.Value
        public boolean equals(Object obj) {
            if (this == obj) {
                return true;
            }
            return super.equals(obj) && getClass() == obj.getClass() && this.signed == ((NumericValue) obj).signed;
        }

        @Override // it.kynetics.imwatch.iws.sdp.SdpInspector.SizedValue, it.kynetics.imwatch.iws.sdp.SdpInspector.Value
        public int hashCode() {
            return (super.hashCode() * 31) + (this.signed ? 1231 : 1237);
        }

        boolean isSigned() {
            return this.signed;
        }
    }

    static class Sequence implements Element {
        private final List<Element> elements;

        private Sequence(List<Element> list) {
            this.elements = list;
        }

        /* JADX INFO: Access modifiers changed from: private */
        public List<Element> getElements() {
            return Collections.unmodifiableList(this.elements);
        }

        public boolean equals(Object obj) {
            if (this == obj) {
                return true;
            }
            if (obj != null && getClass() == obj.getClass()) {
                Sequence sequence = (Sequence) obj;
                return this.elements == null ? sequence.elements == null : this.elements.equals(sequence.elements);
            }
            return false;
        }

        public int hashCode() {
            return (this.elements == null ? 0 : this.elements.hashCode()) + 31;
        }
    }

    static class ServiceRecord {
        private Map<Short, Element> attributes;

        /* JADX WARN: Multi-variable type inference failed */
        private ServiceRecord(Sequence sequence) {
            this.attributes = new HashMap(sequence.elements.size());
            Iterator it2 = sequence.elements.iterator();
            while (it2.hasNext()) {
                try {
                    this.attributes.put(Short.valueOf(((Number) ((NumericValue) ((Element) it2.next())).get()).shortValue()), (Element) it2.next());
                } catch (NoSuchElementException e) {
                    Log.e(SdpInspector.TAG, "Error scanning for BT services");
                    e.printStackTrace();
                }
            }
        }

        /* JADX INFO: Access modifiers changed from: private */
        public Element getAtribute(short s) {
            return this.attributes.get(Short.valueOf(s));
        }
    }

    static class SizedValue<T> extends Value<T> {
        private final Size size;

        enum Size {
            S8,
            S16,
            S32,
            S64,
            S128
        }

        SizedValue(T t, Size size) {
            super(t);
            this.size = size;
        }

        @Override // it.kynetics.imwatch.iws.sdp.SdpInspector.Value
        public boolean equals(Object obj) {
            if (this == obj) {
                return true;
            }
            return super.equals(obj) && getClass() == obj.getClass() && this.size == ((SizedValue) obj).size;
        }

        Size getSize() {
            return this.size;
        }

        @Override // it.kynetics.imwatch.iws.sdp.SdpInspector.Value
        public int hashCode() {
            return (super.hashCode() * 31) + (this.size == null ? 0 : this.size.hashCode());
        }
    }

    static class UrlValue extends Value<String> {
        private UrlValue(String str) {
            super(str);
        }
    }

    private static class Value<T> implements Element {
        private final T value;

        Value(T t) {
            this.value = t;
        }

        public boolean equals(Object obj) {
            if (this == obj) {
                return true;
            }
            if (obj != null && getClass() == obj.getClass()) {
                Value value = (Value) obj;
                return this.value == null ? value.value == null : this.value.equals(value.value);
            }
            return false;
        }

        T get() {
            return this.value;
        }

        public int hashCode() {
            return (this.value == null ? 0 : this.value.hashCode()) + 31;
        }
    }

    private SdpInspector() {
    }

    public static BtSupport findBtSupport(byte[] bArr) {
        int i = -1;
        int i2 = -1;
        boolean z = false;
        Iterator it2 = ((Sequence) parse(ByteBuffer.wrap(bArr)).get(0)).elements.iterator();
        while (it2.hasNext()) {
            ServiceRecord serviceRecord = new ServiceRecord((Sequence) ((Element) it2.next()));
            Sequence sequence = (Sequence) serviceRecord.getAtribute(SDP_ATTR_SVCLASS_ID_LIST);
            if (sequence.elements.contains(HANDSFREE_AGW_SVCLASS_ID_UUID)) {
                i = findPort(serviceRecord);
            }
            if (sequence.elements.contains(PBAP_PSE_SVCLASS_ID_UUID)) {
                i2 = findPort(serviceRecord);
            }
            if (sequence.elements.contains(NAP_SVCLASS_ID_UUID)) {
                z = true;
            }
        }
        return new BtSupport(i2, i, z);
    }

    /* JADX WARN: Multi-variable type inference failed */
    private static int findPort(ServiceRecord serviceRecord) {
        for (Element element : ((Sequence) serviceRecord.getAtribute(SDP_ATTR_PROTO_DESC_LIST)).elements) {
            if (((Element) ((Sequence) element).getElements().get(0)).equals(RFCOMM_UUID_UUID)) {
                return ((Number) ((NumericValue) ((Sequence) element).getElements().get(1)).get()).intValue();
            }
        }
        return -1;
    }

    private static Alt getAlt(ByteBuffer byteBuffer, long j) {
        return new Alt(getCompound(byteBuffer, j));
    }

    private static List<Element> getCompound(ByteBuffer byteBuffer, long j) {
        if (j > 2147483647L) {
            throw new IllegalStateException("sequence too big");
        }
        int i = (int) j;
        ByteBuffer slice = byteBuffer.slice();
        slice.limit(i);
        byteBuffer.position(byteBuffer.position() + i);
        return parse(slice);
    }

    private static Sequence getSequence(ByteBuffer byteBuffer, long j) {
        return new Sequence(getCompound(byteBuffer, j));
    }

    private static String getString(ByteBuffer byteBuffer, long j) {
        if (j > 2147483647L) {
            throw new IllegalStateException("string too long");
        }
        byte[] bArr = new byte[(int) j];
        byteBuffer.get(bArr);
        return new String(bArr);
    }

    private static short getUnsignedByte(ByteBuffer byteBuffer) {
        return (short) (byteBuffer.get() & 255);
    }

    private static long getUnsignedInt(ByteBuffer byteBuffer) {
        return byteBuffer.getInt() & 4294967295L;
    }

    private static int getUnsignedShort(ByteBuffer byteBuffer) {
        return byteBuffer.getShort() & 65535;
    }

    private static List<Element> parse(ByteBuffer byteBuffer) {
        ArrayList arrayList = new ArrayList();
        byte[] bArr = new byte[8];
        byte[] bArr2 = new byte[16];
        while (byteBuffer.position() < byteBuffer.limit()) {
            switch (byteBuffer.get()) {
                case 8:
                    arrayList.add(new NumericValue(Short.valueOf(getUnsignedByte(byteBuffer)), SizedValue.Size.S8, false));
                    break;
                case 9:
                    arrayList.add(new NumericValue(Integer.valueOf(getUnsignedShort(byteBuffer)), SizedValue.Size.S16, false));
                    break;
                case 10:
                    arrayList.add(new NumericValue(Long.valueOf(getUnsignedInt(byteBuffer)), SizedValue.Size.S32, false));
                    break;
                case 11:
                    byteBuffer.get(bArr);
                    arrayList.add(new NumericValue(new BigInteger(1, bArr), SizedValue.Size.S64, false));
                    break;
                case 12:
                    byteBuffer.get(bArr2);
                    arrayList.add(new NumericValue(new BigInteger(1, bArr2), SizedValue.Size.S128, false));
                    break;
                case 13:
                case 14:
                case 15:
                case 21:
                case 22:
                case 23:
                case 24:
                case ImAgentConstants.NOTIFICATION_SYNC_STATUS_ID /* 27 */:
                case 29:
                case 30:
                case 31:
                case Base64.ORDERED /* 32 */:
                case 33:
                case 34:
                case 35:
                case 36:
                case 41:
                case 42:
                case 43:
                case 44:
                case 45:
                case 46:
                case 47:
                case 48:
                case 49:
                case 50:
                case 51:
                case 52:
                case 56:
                case 57:
                case 58:
                case 59:
                case 60:
                case BaseNCodec.PEM_CHUNK_SIZE /* 64 */:
                case 65:
                case 66:
                case 67:
                case 68:
                default:
                    throw new IllegalStateException("Unable to parse service raw data");
                case 16:
                    arrayList.add(new NumericValue(Byte.valueOf(byteBuffer.get()), SizedValue.Size.S8, true));
                    break;
                case 17:
                    arrayList.add(new NumericValue(Short.valueOf(byteBuffer.getShort()), SizedValue.Size.S16, true));
                    break;
                case 18:
                    arrayList.add(new NumericValue(Integer.valueOf(byteBuffer.getInt()), SizedValue.Size.S32, true));
                    break;
                case Base64.Encoder.LINE_GROUPS /* 19 */:
                    arrayList.add(new NumericValue(Long.valueOf(byteBuffer.getLong()), SizedValue.Size.S64, true));
                    break;
                case DevmHelper.DISCOVERY_DURATION /* 20 */:
                    byteBuffer.get(bArr2);
                    arrayList.add(new NumericValue(new BigInteger(bArr2), SizedValue.Size.S128, true));
                    break;
                case 25:
                    arrayList.add(new SizedValue(new UUID(0L, getUnsignedShort(byteBuffer)), SizedValue.Size.S16));
                    break;
                case 26:
                    arrayList.add(new SizedValue(new UUID(0L, getUnsignedInt(byteBuffer)), SizedValue.Size.S32));
                    break;
                case 28:
                    arrayList.add(new SizedValue(new UUID(byteBuffer.getLong(), byteBuffer.getLong()), SizedValue.Size.S128));
                    break;
                case 37:
                    arrayList.add(new Value(getString(byteBuffer, getUnsignedByte(byteBuffer))));
                    break;
                case 38:
                    arrayList.add(new Value(getString(byteBuffer, getUnsignedShort(byteBuffer))));
                    break;
                case 39:
                    arrayList.add(new Value(getString(byteBuffer, getUnsignedInt(byteBuffer))));
                    break;
                case 40:
                    byteBuffer.position(byteBuffer.position() + 1);
                    break;
                case 53:
                    arrayList.add(getSequence(byteBuffer, getUnsignedByte(byteBuffer)));
                    break;
                case 54:
                    arrayList.add(getSequence(byteBuffer, getUnsignedShort(byteBuffer)));
                    break;
                case 55:
                    arrayList.add(getSequence(byteBuffer, getUnsignedInt(byteBuffer)));
                    break;
                case 61:
                    arrayList.add(getAlt(byteBuffer, getUnsignedByte(byteBuffer)));
                    break;
                case 62:
                    arrayList.add(getAlt(byteBuffer, getUnsignedShort(byteBuffer)));
                    break;
                case 63:
                    arrayList.add(getAlt(byteBuffer, getUnsignedInt(byteBuffer)));
                    break;
                case 69:
                    arrayList.add(new UrlValue(getString(byteBuffer, getUnsignedByte(byteBuffer))));
                    break;
                case 70:
                    arrayList.add(new UrlValue(getString(byteBuffer, getUnsignedShort(byteBuffer))));
                    break;
                case 71:
                    arrayList.add(new UrlValue(getString(byteBuffer, getUnsignedInt(byteBuffer))));
                    break;
            }
        }
        return arrayList;
    }
}
