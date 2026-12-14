package it.kynetics.imwatch.imagent.gaeauth;

import android.util.Log;
import it.imwatch.common.Configuration;
import it.kynetics.imwatch.imagent.ImAgentService;
import it.kynetics.imwatch.ssl.DummySSLSocketFactory;
import it.kynetics.imwatch.ssl.DummySSLSocketFactoryApache;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.Iterator;
import javax.net.ssl.HttpsURLConnection;
import org.apache.http.Header;
import org.apache.http.HttpResponse;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.conn.scheme.Scheme;
import org.apache.http.cookie.Cookie;
import org.apache.http.impl.client.DefaultHttpClient;
import org.apache.http.impl.cookie.BasicClientCookie;
import org.apache.http.params.HttpConnectionParams;
import org.apache.http.params.HttpParams;
import org.apache.http.util.EntityUtils;

/* loaded from: classes.dex */
public class GoogleAuthentication {
    private static final String PATH_AH_LOGIN = "_ah/login";
    private static final String PATH_GOOGLE_CLIENT_LOGIN = "https://www.google.com/accounts/ClientLogin";

    public class InvalidTokenException extends Exception {
        private static final long serialVersionUID = 1;

        InvalidTokenException() {
            super("Internal Server Error 500");
        }
    }

    private String extractAuthTokenFromResponse(HttpURLConnection httpURLConnection) throws IOException {
        int responseCode = httpURLConnection.getResponseCode();
        StringBuilder sb = new StringBuilder();
        if (responseCode == 200) {
            BufferedReader bufferedReader = new BufferedReader(new InputStreamReader(httpURLConnection.getInputStream()));
            while (true) {
                String readLine = bufferedReader.readLine();
                if (readLine == null) {
                    break;
                }
                if (readLine.startsWith("Auth=")) {
                    sb.append(readLine.substring(5));
                }
            }
            bufferedReader.close();
        }
        return sb.toString();
    }

    private HttpURLConnection getConnection(String str, String str2, String str3, String str4) throws IOException {
        HttpsURLConnection httpsURLConnection = (HttpsURLConnection) new URL(PATH_GOOGLE_CLIENT_LOGIN).openConnection();
        httpsURLConnection.setSSLSocketFactory(new DummySSLSocketFactory());
        httpsURLConnection.setRequestMethod("POST");
        httpsURLConnection.setDoInput(true);
        httpsURLConnection.setDoOutput(true);
        httpsURLConnection.setUseCaches(false);
        httpsURLConnection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
        httpsURLConnection.setConnectTimeout(10000);
        httpsURLConnection.setReadTimeout(ImAgentService.READ_TIMEOUT);
        StringBuilder sb = new StringBuilder();
        sb.append("Email=").append(str3);
        sb.append("&Passwd=").append(str4);
        sb.append("&service=").append(str2);
        sb.append("&accountType=GOOGLE");
        OutputStream outputStream = httpsURLConnection.getOutputStream();
        outputStream.write(sb.toString().getBytes("UTF-8"));
        outputStream.close();
        return httpsURLConnection;
    }

    public Cookie getAuthCookie(String str, String str2) throws Exception {
        if (Configuration.LOG_ENABLED) {
            Log.i(ImAgentService.TAG, "getAuthCookie, entered.");
        }
        String str3 = str + PATH_AH_LOGIN;
        DefaultHttpClient defaultHttpClient = new DefaultHttpClient();
        defaultHttpClient.getConnectionManager().getSchemeRegistry().register(new Scheme("https", new DummySSLSocketFactoryApache(), 443));
        HttpParams params = defaultHttpClient.getParams();
        params.setBooleanParameter("http.protocol.handle-redirects", false);
        HttpConnectionParams.setConnectionTimeout(params, 10000);
        HttpConnectionParams.setSoTimeout(params, ImAgentService.READ_TIMEOUT);
        Cookie cookie = null;
        String str4 = str3 + "?continue=" + URLEncoder.encode(str, "UTF-8") + "&auth=" + URLEncoder.encode(str2, "UTF-8");
        if (Configuration.LOG_ENABLED) {
            Log.w(ImAgentService.TAG, "getAuthCookie, cookie url [" + str4 + "]");
        }
        HttpGet httpGet = new HttpGet(str4);
        httpGet.setHeader("User-Agent", "Mozilla/5.0 (X11; U; Linux i686; en-US; rv:1.9.1.3) Gecko/20090824 Firefox/3.5.3 GTB5");
        httpGet.setHeader("Authorization", "GoogleLogin auth=" + str2);
        HttpResponse execute = defaultHttpClient.execute(httpGet);
        if (Configuration.LOG_ENABLED) {
            Log.i(ImAgentService.TAG, "getAuthCookie, response code [" + execute.getStatusLine().getStatusCode() + "]");
        }
        EntityUtils.toByteArray(execute.getEntity());
        if (execute.getStatusLine().getStatusCode() == 302 || execute.getStatusLine().getStatusCode() == 301) {
            Header[] headers = execute.getHeaders("Set-Cookie");
            if (headers.length != 0) {
                String value = headers[0].getValue();
                value.substring(value.indexOf("SACSID=") + "SACSID=".length());
                cookie = new BasicClientCookie("SACSID", value.substring("SACSID=".length(), value.indexOf(";")));
            } else if (Configuration.LOG_ENABLED) {
                Log.w(ImAgentService.TAG, "Set-Cookie header not found!!!");
            }
        } else {
            if (execute.getStatusLine().getStatusCode() != 200 && execute.getStatusLine().getStatusCode() != 204) {
                if (execute.getStatusLine().getStatusCode() == 500) {
                    throw new InvalidTokenException();
                }
                throw new Exception("Error getting cookie: status code:" + execute.getStatusLine().getStatusCode());
            }
            for (Cookie cookie2 : defaultHttpClient.getCookieStore().getCookies()) {
                if (Configuration.LOG_ENABLED) {
                    Log.w(ImAgentService.TAG, "Cookie [" + cookie2.getName() + "] [" + cookie2.getValue() + "]");
                }
            }
            Iterator<Cookie> it2 = defaultHttpClient.getCookieStore().getCookies().iterator();
            while (true) {
                if (!it2.hasNext()) {
                    break;
                }
                Cookie next = it2.next();
                if (next.getName().equals("SACSID")) {
                    cookie = next;
                    break;
                }
            }
            if (cookie == null) {
                Iterator<Cookie> it3 = defaultHttpClient.getCookieStore().getCookies().iterator();
                while (true) {
                    if (!it3.hasNext()) {
                        break;
                    }
                    Cookie next2 = it3.next();
                    if (next2.getName().equals("ACSID")) {
                        cookie = next2;
                        break;
                    }
                }
            }
        }
        if (cookie == null) {
            if (Configuration.LOG_ENABLED) {
                Log.e(ImAgentService.TAG, "Error! Auth cookie is null!");
            }
            throw new RuntimeException("Null Cookie returned using " + str3 + " and token: " + str2);
        }
        if (Configuration.LOG_ENABLED) {
            Log.i(ImAgentService.TAG, "getAuthCookie, exit with [" + cookie.getName() + "][" + cookie.getValue() + "]");
        }
        return cookie;
    }

    public String getAuthToken(String str, String str2, String str3, String str4) throws IOException {
        if (Configuration.LOG_ENABLED) {
            Log.i(ImAgentService.TAG, "getToken, entered.");
        }
        String extractAuthTokenFromResponse = extractAuthTokenFromResponse(getConnection(str, str2, str3, str4));
        if (Configuration.LOG_ENABLED) {
            Log.i(ImAgentService.TAG, "getToken, exit with [" + extractAuthTokenFromResponse + "]");
        }
        return extractAuthTokenFromResponse;
    }
}
