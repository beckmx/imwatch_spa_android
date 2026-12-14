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
    public static byte[] execute(String logTag, String url, String filepath) {
        if (Configuration.LOG_ENABLED) {
            String printedUrl = "IMUSIC".equals(logTag) ? "undisclosed" : url;
            Log.i(logTag, "Contacting url [" + printedUrl + "]");
        }
        byte[] response = null;
        for (int retryCounter = 0; retryCounter < 3 && response == null; retryCounter++) {
            try {
                HttpURLConnection httpConnection = (HttpURLConnection) new URL(url).openConnection();
                if (httpConnection instanceof HttpsURLConnection) {
                    if (Configuration.LOG_ENABLED) {
                        Log.d(logTag, "Https connection...");
                    }
                    ((HttpsURLConnection) httpConnection).setSSLSocketFactory(new DummySSLSocketFactory());
                }
                httpConnection.setConnectTimeout(Configuration.DOWNLOAD_CONNECTION_TIMEOUT_MILLIS);
                if (Configuration.LOG_ENABLED) {
                    Log.d(logTag, "Connecting...");
                }
                httpConnection.connect();
                if (Configuration.LOG_ENABLED) {
                    Log.d(logTag, "Connected. Downloading data...");
                }
                int httpStatus = httpConnection.getResponseCode();
                if (httpStatus == 200) {
                    if (filepath != null && !filepath.equals("")) {
                        String tmpFilepath = filepath + ".tmp";
                        if (Configuration.LOG_ENABLED) {
                            Log.i(logTag, "Writing to file [" + tmpFilepath + "]");
                        }
                        InputStream is = httpConnection.getInputStream();
                        BufferedInputStream in = new BufferedInputStream(is, 5120);
                        FileOutputStream out = new FileOutputStream(new File(tmpFilepath));
                        byte[] buff = new byte[8192];
                        int totalSize = 0;
                        int lastSize = 0;
                        while (true) {
                            int len = in.read(buff);
                            if (len == -1) {
                                break;
                            }
                            totalSize += len;
                            if (totalSize - lastSize > 524288) {
                                lastSize = totalSize;
                                if (Configuration.LOG_ENABLED) {
                                    Log.i(logTag, "Downloaded [" + (totalSize / 1024) + "] KB");
                                }
                            }
                            out.write(buff, 0, len);
                        }
                        out.flush();
                        out.close();
                        in.close();
                        if (Configuration.LOG_ENABLED) {
                            Log.i(logTag, "Download of file [" + tmpFilepath + "] completed");
                        }
                        File tmpFile = new File(tmpFilepath);
                        if (tmpFile.renameTo(new File(filepath))) {
                            Log.i(logTag, "File [" + tmpFilepath + "] renamed to [" + filepath + "]");
                        } else {
                            Log.w(logTag, "Error renaming file [" + tmpFilepath + "] to [" + filepath + "]");
                        }
                        response = "Done".getBytes();
                    } else {
                        InputStream inputStream = httpConnection.getInputStream();
                        ByteArrayOutputStream outStream = new ByteArrayOutputStream();
                        try {
                            byte[] buffer = new byte[8192];
                            int totalSize2 = 0;
                            while (true) {
                                int size = inputStream.read(buffer);
                                totalSize2 += size;
                                if (size <= 0) {
                                    break;
                                }
                                outStream.write(buffer, 0, size);
                            }
                            response = outStream.toByteArray();
                            if (Configuration.LOG_ENABLED) {
                                Log.i(logTag, "Download done.");
                            }
                            outStream.close();
                        } catch (Throwable th) {
                            outStream.close();
                            throw th;
                        }
                    }
                } else {
                    Log.e(logTag, "HttpResponse in error with code [" + httpStatus + "]");
                }
            } catch (Exception e) {
                response = null;
                if (filepath != null) {
                    File file = new File(filepath);
                    if (file.exists()) {
                        file.delete();
                    }
                }
                Log.e(logTag, "An error occurred. Will retry [" + (3 - retryCounter) + "] times.", e);
            }
        }
        return response;
    }
}
