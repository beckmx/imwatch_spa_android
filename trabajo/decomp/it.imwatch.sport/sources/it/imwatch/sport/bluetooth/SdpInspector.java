package it.imwatch.sport.bluetooth;

import android.support.v4.view.accessibility.AccessibilityNodeInfoCompat;
import android.util.Log;
import it.imwatch.sport.R;
import it.imwatch.sport.bluetooth.spp.ZephyrMessageParser;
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
    private static final short SERIAL_PORT_SVCLASS_ID = 4353;
    private static final String TAG = SdpInspector.class.getSimpleName();
    private static final SizedValue<UUID> RFCOMM_UUID_UUID = new SizedValue<>(new UUID(0, 3), SizedValue.Size.S16);
    private static final SizedValue<UUID> HANDSFREE_AGW_SVCLASS_ID_UUID = new SizedValue<>(new UUID(0, 4383), SizedValue.Size.S16);
    private static final SizedValue<UUID> PBAP_PSE_SVCLASS_ID_UUID = new SizedValue<>(new UUID(0, 4399), SizedValue.Size.S16);
    private static final SizedValue<UUID> NAP_SVCLASS_ID_UUID = new SizedValue<>(new UUID(0, 4374), SizedValue.Size.S16);
    private static final SizedValue<UUID> SERIAL_PORT_SVCLASS_ID_UUID_POLAR = new SizedValue<>(new UUID(0, 4353), SizedValue.Size.S16);
    private static final SizedValue<UUID> SERIAL_PORT_SVCLASS_ID_UUID_ZEPHYR = new SizedValue<>(new UUID(0, 4353), SizedValue.Size.S128);

    interface Element {
    }

    public static final class BtSupport {
        public final int SPP_PORT;

        public BtSupport(int spp_port) {
            this.SPP_PORT = spp_port;
        }
    }

    public static BtSupport findBtSupport(byte[] sdpRawData) {
        Sequence root = (Sequence) parse(ByteBuffer.wrap(sdpRawData)).get(0);
        int spp = -1;
        for (Element e : root.elements) {
            Sequence s = (Sequence) e;
            ServiceRecord sr = new ServiceRecord(s);
            Sequence clz_list = (Sequence) sr.getAtribute(SDP_ATTR_SVCLASS_ID_LIST);
            if (clz_list.elements.contains(SERIAL_PORT_SVCLASS_ID_UUID_POLAR)) {
                spp = findPort(sr);
            } else {
                spp = findPort(sr);
            }
        }
        return new BtSupport(spp);
    }

    private SdpInspector() {
    }

    private static class Value<T> implements Element {
        private final T value;

        Value(T value) {
            this.value = value;
        }

        T get() {
            return this.value;
        }

        public int hashCode() {
            int result = (this.value == null ? 0 : this.value.hashCode()) + 31;
            return result;
        }

        public boolean equals(Object obj) {
            if (this == obj) {
                return true;
            }
            if (obj != null && getClass() == obj.getClass()) {
                Value<?> other = (Value) obj;
                return this.value == null ? other.value == null : this.value.equals(other.value);
            }
            return false;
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

        SizedValue(T value, Size size) {
            super(value);
            this.size = size;
        }

        Size getSize() {
            return this.size;
        }

        @Override // it.imwatch.sport.bluetooth.SdpInspector.Value
        public int hashCode() {
            int result = super.hashCode();
            return (result * 31) + (this.size == null ? 0 : this.size.hashCode());
        }

        @Override // it.imwatch.sport.bluetooth.SdpInspector.Value
        public boolean equals(Object obj) {
            if (this == obj) {
                return true;
            }
            if (super.equals(obj) && getClass() == obj.getClass()) {
                SizedValue<?> other = (SizedValue) obj;
                return this.size == other.size;
            }
            return false;
        }
    }

    static class NumericValue<T extends Number> extends SizedValue<T> {
        private final boolean signed;

        NumericValue(T value, SizedValue.Size size, boolean signed) {
            super(value, size);
            this.signed = signed;
        }

        boolean isSigned() {
            return this.signed;
        }

        @Override // it.imwatch.sport.bluetooth.SdpInspector.SizedValue, it.imwatch.sport.bluetooth.SdpInspector.Value
        public int hashCode() {
            int result = super.hashCode();
            return (result * 31) + (this.signed ? 1231 : 1237);
        }

        @Override // it.imwatch.sport.bluetooth.SdpInspector.SizedValue, it.imwatch.sport.bluetooth.SdpInspector.Value
        public boolean equals(Object obj) {
            if (this == obj) {
                return true;
            }
            if (super.equals(obj) && getClass() == obj.getClass()) {
                NumericValue<?> other = (NumericValue) obj;
                return this.signed == other.signed;
            }
            return false;
        }
    }

    static class UrlValue extends Value<String> {
        private UrlValue(String url) {
            super(url);
        }
    }

    static class Sequence implements Element {
        private final List<Element> elements;

        private Sequence(List<Element> elements) {
            this.elements = elements;
        }

        /* JADX INFO: Access modifiers changed from: private */
        public List<Element> getElements() {
            return Collections.unmodifiableList(this.elements);
        }

        public int hashCode() {
            int result = (this.elements == null ? 0 : this.elements.hashCode()) + 31;
            return result;
        }

        public boolean equals(Object obj) {
            if (this == obj) {
                return true;
            }
            if (obj != null && getClass() == obj.getClass()) {
                Sequence other = (Sequence) obj;
                return this.elements == null ? other.elements == null : this.elements.equals(other.elements);
            }
            return false;
        }
    }

    static class Alt extends Sequence {
        Alt(List<Element> elements) {
            super(elements);
        }
    }

    static class ServiceRecord {
        private Map<Short, Element> attributes;

        /* JADX WARN: Multi-variable type inference failed */
        private ServiceRecord(Sequence s) {
            this.attributes = new HashMap(s.elements.size());
            Iterator<Element> it2 = s.elements.iterator();
            while (it2.hasNext()) {
                try {
                    Element el = it2.next();
                    Short attrId = Short.valueOf(((Number) ((NumericValue) el).get()).shortValue());
                    Element el2 = it2.next();
                    this.attributes.put(attrId, el2);
                } catch (NoSuchElementException e) {
                    Log.e(SdpInspector.TAG, "Error scanning for BT services");
                    e.printStackTrace();
                }
            }
        }

        /* JADX INFO: Access modifiers changed from: private */
        public Element getAtribute(short id) {
            return this.attributes.get(Short.valueOf(id));
        }
    }

    private static List<Element> parse(ByteBuffer bb) {
        List<Element> elements = new ArrayList<>();
        byte[] bb64 = new byte[8];
        byte[] bb128 = new byte[16];
        while (bb.position() < bb.limit()) {
            byte h = bb.get();
            switch (h) {
                case 8:
                    elements.add(new NumericValue(Short.valueOf(getUnsignedByte(bb)), SizedValue.Size.S8, false));
                    break;
                case 9:
                    elements.add(new NumericValue(Integer.valueOf(getUnsignedShort(bb)), SizedValue.Size.S16, false));
                    break;
                case 10:
                    elements.add(new NumericValue(Long.valueOf(getUnsignedInt(bb)), SizedValue.Size.S32, false));
                    break;
                case R.styleable.TitlePageIndicator_linePosition /* 11 */:
                    bb.get(bb64);
                    elements.add(new NumericValue(new BigInteger(1, bb64), SizedValue.Size.S64, false));
                    break;
                case R.styleable.TitlePageIndicator_selectedBold /* 12 */:
                    bb.get(bb128);
                    elements.add(new NumericValue(new BigInteger(1, bb128), SizedValue.Size.S128, false));
                    break;
                case R.styleable.TitlePageIndicator_titlePadding /* 13 */:
                case R.styleable.TitlePageIndicator_topPadding /* 14 */:
                case 15:
                case 21:
                case 22:
                case 23:
                case 24:
                case 27:
                case 29:
                case 30:
                case 31:
                case AccessibilityNodeInfoCompat.ACTION_LONG_CLICK /* 32 */:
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
                case ZephyrMessageParser.ZEPHYR_HXM_BYTE_CRC /* 58 */:
                case ZephyrMessageParser.ZEPHYR_HXM_BYTE_ETX /* 59 */:
                case 60:
                case AccessibilityNodeInfoCompat.ACTION_ACCESSIBILITY_FOCUS /* 64 */:
                case 65:
                case 66:
                case 67:
                case 68:
                default:
                    throw new IllegalStateException("Unable to parse service raw data");
                case 16:
                    elements.add(new NumericValue(Byte.valueOf(bb.get()), SizedValue.Size.S8, true));
                    break;
                case 17:
                    elements.add(new NumericValue(Short.valueOf(bb.getShort()), SizedValue.Size.S16, true));
                    break;
                case 18:
                    elements.add(new NumericValue(Integer.valueOf(bb.getInt()), SizedValue.Size.S32, true));
                    break;
                case 19:
                    elements.add(new NumericValue(Long.valueOf(bb.getLong()), SizedValue.Size.S64, true));
                    break;
                case 20:
                    bb.get(bb128);
                    elements.add(new NumericValue(new BigInteger(bb128), SizedValue.Size.S128, true));
                    break;
                case 25:
                    elements.add(new SizedValue(new UUID(0L, getUnsignedShort(bb)), SizedValue.Size.S16));
                    break;
                case 26:
                    elements.add(new SizedValue(new UUID(0L, getUnsignedInt(bb)), SizedValue.Size.S32));
                    break;
                case 28:
                    elements.add(new SizedValue(new UUID(bb.getLong(), bb.getLong()), SizedValue.Size.S128));
                    break;
                case 37:
                    elements.add(new Value(getString(bb, getUnsignedByte(bb))));
                    break;
                case 38:
                    elements.add(new Value(getString(bb, getUnsignedShort(bb))));
                    break;
                case 39:
                    elements.add(new Value(getString(bb, getUnsignedInt(bb))));
                    break;
                case 40:
                    bb.position(bb.position() + 1);
                    break;
                case 53:
                    elements.add(getSequence(bb, getUnsignedByte(bb)));
                    break;
                case 54:
                    elements.add(getSequence(bb, getUnsignedShort(bb)));
                    break;
                case 55:
                    elements.add(getSequence(bb, getUnsignedInt(bb)));
                    break;
                case 61:
                    elements.add(getAlt(bb, getUnsignedByte(bb)));
                    break;
                case 62:
                    elements.add(getAlt(bb, getUnsignedShort(bb)));
                    break;
                case 63:
                    elements.add(getAlt(bb, getUnsignedInt(bb)));
                    break;
                case 69:
                    elements.add(new UrlValue(getString(bb, getUnsignedByte(bb))));
                    break;
                case 70:
                    elements.add(new UrlValue(getString(bb, getUnsignedShort(bb))));
                    break;
                case 71:
                    elements.add(new UrlValue(getString(bb, getUnsignedInt(bb))));
                    break;
            }
        }
        return elements;
    }

    private static List<Element> getCompound(ByteBuffer bb, long len) {
        if (len > 2147483647L) {
            throw new IllegalStateException("sequence too big");
        }
        int l = (int) len;
        ByteBuffer bb2 = bb.slice();
        bb2.limit(l);
        bb.position(bb.position() + l);
        return parse(bb2);
    }

    private static Sequence getSequence(ByteBuffer bb, long len) {
        return new Sequence(getCompound(bb, len));
    }

    private static Alt getAlt(ByteBuffer bb, long len) {
        return new Alt(getCompound(bb, len));
    }

    private static String getString(ByteBuffer bb, long len) {
        if (len > 2147483647L) {
            throw new IllegalStateException("string too long");
        }
        byte[] bts = new byte[(int) len];
        bb.get(bts);
        return new String(bts);
    }

    private static short getUnsignedByte(ByteBuffer bb) {
        return (short) (bb.get() & 255);
    }

    private static int getUnsignedShort(ByteBuffer bb) {
        return bb.getShort() & 65535;
    }

    private static long getUnsignedInt(ByteBuffer bb) {
        return bb.getInt() & 4294967295L;
    }

    /* JADX WARN: Multi-variable type inference failed */
    private static int findPort(ServiceRecord sr) {
        Sequence protSeq = (Sequence) sr.getAtribute(SDP_ATTR_PROTO_DESC_LIST);
        for (Element protData : protSeq.elements) {
            if (((Element) ((Sequence) protData).getElements().get(0)).equals(RFCOMM_UUID_UUID)) {
                return ((Number) ((NumericValue) ((Sequence) protData).getElements().get(1)).get()).intValue();
            }
        }
        return -1;
    }
}
