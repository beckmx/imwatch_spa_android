package it.imwatch.common;

import android.util.Log;
import it.kynetics.imwatch.ssl.DummySSLSocketFactory;
import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import javax.net.ssl.HttpsURLConnection;

/* loaded from: classes.dex */
public class DownloadManager {
    public static byte[] execute(String str, String str2, String str3) {
        if (Configuration.LOG_ENABLED) {
            Log.i(str, "Contacting url [" + ("IMUSIC".equals(str) ? "undisclosed" : str2) + "]");
        }
        byte[] bArr = null;
        for (int i = 0; i < 3 && bArr == null; i++) {
            try {
                HttpURLConnection httpURLConnection = (HttpURLConnection) new URL(str2).openConnection();
                if (httpURLConnection instanceof HttpsURLConnection) {
                    if (Configuration.LOG_ENABLED) {
                        Log.d(str, "Https connection...");
                    }
                    ((HttpsURLConnection) httpURLConnection).setSSLSocketFactory(new DummySSLSocketFactory());
                }
                httpURLConnection.setConnectTimeout(Configuration.DOWNLOAD_CONNECTION_TIMEOUT_MILLIS);
                if (Configuration.LOG_ENABLED) {
                    Log.d(str, "Connecting...");
                }
                httpURLConnection.connect();
                if (Configuration.LOG_ENABLED) {
                    Log.d(str, "Connected. Downloading data...");
                }
                int responseCode = httpURLConnection.getResponseCode();
                if (responseCode != 200) {
                    Log.e(str, "HttpResponse in error with code [" + responseCode + "]");
                } else if (str3 == null || str3.equals("")) {
                    InputStream inputStream = httpURLConnection.getInputStream();
                    ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
                    try {
                        byte[] bArr2 = new byte[8192];
                        int i2 = 0;
                        while (true) {
                            int read = inputStream.read(bArr2);
                            i2 += read;
                            if (read <= 0) {
                                break;
                            }
                            byteArrayOutputStream.write(bArr2, 0, read);
                        }
                        bArr = byteArrayOutputStream.toByteArray();
                        if (Configuration.LOG_ENABLED) {
                            Log.i(str, "Download done.");
                        }
                        byteArrayOutputStream.close();
                    } catch (Throwable th) {
                        byteArrayOutputStream.close();
                        throw th;
                    }
                } else {
                    String str4 = str3 + ".tmp";
                    if (Configuration.LOG_ENABLED) {
                        Log.i(str, "Writing to file [" + str4 + "]");
                    }
                    BufferedInputStream bufferedInputStream = new BufferedInputStream(httpURLConnection.getInputStream(), 5120);
                    FileOutputStream fileOutputStream = new FileOutputStream(new File(str4));
                    byte[] bArr3 = new byte[8192];
                    int i3 = 0;
                    int i4 = 0;
                    while (true) {
                        int read2 = bufferedInputStream.read(bArr3);
                        if (read2 == -1) {
                            break;
                        }
                        i3 += read2;
                        if (i3 - i4 > 524288) {
                            i4 = i3;
                            if (Configuration.LOG_ENABLED) {
                                Log.i(str, "Downloaded [" + (i3 / 1024) + "] KB");
                            }
                        }
                        fileOutputStream.write(bArr3, 0, read2);
                    }
                    fileOutputStream.flush();
                    fileOutputStream.close();
                    bufferedInputStream.close();
                    if (Configuration.LOG_ENABLED) {
                        Log.i(str, "Download of file [" + str4 + "] completed");
                    }
                    if (new File(str4).renameTo(new File(str3))) {
                        Log.i(str, "File [" + str4 + "] renamed to [" + str3 + "]");
                    } else {
                        Log.w(str, "Error renaming file [" + str4 + "] to [" + str3 + "]");
                    }
                    bArr = "Done".getBytes();
                }
            } catch (Exception e) {
                bArr = null;
                if (str3 != null) {
                    File file = new File(str3);
                    if (file.exists()) {
                        file.delete();
                    }
                }
                Log.e(str, "An error occurred. Will retry [" + (3 - i) + "] times.", e);
            }
        }
        return bArr;
    }
}
