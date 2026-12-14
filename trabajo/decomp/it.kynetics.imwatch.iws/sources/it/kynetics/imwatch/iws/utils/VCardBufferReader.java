package it.kynetics.imwatch.iws.utils;

import android.util.Log;
import it.imwatch.common.util.DebugHelper;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;
import java.util.InputMismatchException;
import java.util.Iterator;
import java.util.Scanner;
import net.sourceforge.cardme.engine.VCardEngine;
import net.sourceforge.cardme.vcard.VCard;

/* loaded from: classes.dex */
public class VCardBufferReader implements Iterator<VCard> {
    private static final String DELIMITER_END_VCARD = "END:VCARD";
    private static final boolean NERDING_HARD = false;
    private static final boolean UBERVERBOSE;
    Scanner mScanner;
    final VCardEngine mVCardEngine;
    private static final String TAG = VCardBufferReader.class.getSimpleName();
    private static final boolean DEBUG = DebugHelper.isDebug();
    private static final boolean VERBOSE = DebugHelper.isVerboseDebug();

    static {
        if (VERBOSE) {
        }
        UBERVERBOSE = false;
    }

    public VCardBufferReader(File file) throws IOException {
        if (file == null) {
            throw new NullPointerException("The buffer files list cannot be null");
        }
        if (DEBUG) {
            Log.i(TAG, "Initializing the VCardBufferReader");
        }
        this.mVCardEngine = new VCardEngine();
        this.mScanner = getScannerForFile(file);
        if (this.mScanner == null) {
            throw new IOException("Unable to read the buffer file");
        }
    }

    private static Scanner getScannerForFile(File file) {
        try {
            return new Scanner(new FileReader(file)).useDelimiter(DELIMITER_END_VCARD);
        } catch (FileNotFoundException e) {
            Log.e(TAG, "Couldn't initialize the buffer Scanner", e);
            return null;
        }
    }

    public void close() {
        this.mScanner.close();
    }

    @Override // java.util.Iterator
    public boolean hasNext() {
        return this.mScanner.hasNext();
    }

    @Override // java.util.Iterator
    public VCard next() {
        String str = null;
        try {
            str = this.mScanner.next() + DELIMITER_END_VCARD;
            if (UBERVERBOSE) {
                Log.v(TAG, "Parsing vCard:\n" + str);
            }
            return this.mVCardEngine.parse(str);
        } catch (IOException e) {
            Log.w(TAG, "Unable to parse a vCard:\n" + str, e);
            return null;
        } catch (InputMismatchException e2) {
            Log.w(TAG, "Unable to parse a vCard (mismatch): " + this.mScanner.next(), e2);
            return null;
        }
    }

    @Override // java.util.Iterator
    public void remove() {
        throw new UnsupportedOperationException("Removing is not supported by this Iterator");
    }
}
