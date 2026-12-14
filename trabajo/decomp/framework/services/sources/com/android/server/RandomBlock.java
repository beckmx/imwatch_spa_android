package com.android.server;

import android.util.Log;
import java.io.Closeable;
import java.io.DataOutput;
import java.io.EOFException;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.RandomAccessFile;

/* loaded from: classes.dex */
class RandomBlock {
    private static final int BLOCK_SIZE = 4096;
    private static final String TAG = "RandomBlock";
    private byte[] block = new byte[BLOCK_SIZE];

    private RandomBlock() {
    }

    static RandomBlock fromFile(String filename) throws IOException {
        InputStream stream;
        Log.v(TAG, "reading from file " + filename);
        InputStream stream2 = null;
        try {
            stream = new FileInputStream(filename);
        } catch (Throwable th) {
            th = th;
        }
        try {
            RandomBlock fromStream = fromStream(stream);
            close(stream);
            return fromStream;
        } catch (Throwable th2) {
            th = th2;
            stream2 = stream;
            close(stream2);
            throw th;
        }
    }

    private static RandomBlock fromStream(InputStream in) throws IOException {
        RandomBlock retval = new RandomBlock();
        int total = 0;
        while (total < BLOCK_SIZE) {
            int result = in.read(retval.block, total, BLOCK_SIZE - total);
            if (result == -1) {
                throw new EOFException();
            }
            total += result;
        }
        return retval;
    }

    void toFile(String filename) throws IOException {
        RandomAccessFile out;
        Log.v(TAG, "writing to file " + filename);
        RandomAccessFile out2 = null;
        try {
            out = new RandomAccessFile(filename, "rws");
        } catch (Throwable th) {
            th = th;
        }
        try {
            toDataOut(out);
            truncateIfPossible(out);
            close(out);
        } catch (Throwable th2) {
            th = th2;
            out2 = out;
            close(out2);
            throw th;
        }
    }

    private static void truncateIfPossible(RandomAccessFile f) {
        try {
            f.setLength(4096L);
        } catch (IOException e) {
        }
    }

    private void toDataOut(DataOutput out) throws IOException {
        out.write(this.block);
    }

    private static void close(Closeable c) {
        if (c != null) {
            try {
                c.close();
            } catch (IOException e) {
                Log.w(TAG, "IOException thrown while closing Closeable", e);
            }
        }
    }
}
