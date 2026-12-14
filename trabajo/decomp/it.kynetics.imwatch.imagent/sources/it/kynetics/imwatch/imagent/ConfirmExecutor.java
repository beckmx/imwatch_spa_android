package it.kynetics.imwatch.imagent;

import android.content.Context;
import android.content.Intent;
import android.util.Log;
import it.imwatch.common.Configuration;
import it.kynetics.imwatch.imagent.json.ConfirmDeviceError;
import it.kynetics.imwatch.imagent.json.ConfirmDeviceRequest;
import it.kynetics.imwatch.imagent.json.ConfirmDeviceResponse;
import it.kynetics.imwatch.ssl.DummySSLSocketFactoryApache;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UnsupportedEncodingException;
import org.apache.http.HttpResponse;
import org.apache.http.client.ClientProtocolException;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.conn.scheme.Scheme;
import org.apache.http.entity.StringEntity;
import org.apache.http.impl.client.DefaultHttpClient;
import org.apache.http.message.BasicHeader;
import org.apache.http.params.HttpConnectionParams;

/* loaded from: classes.dex */
public class ConfirmExecutor implements Runnable {
    private String firmware;
    private String id;
    private Context mContext;

    public ConfirmExecutor(Context context, String str, String str2) {
        this.mContext = context;
        this.id = str;
        this.firmware = str2;
    }

    @Override // java.lang.Runnable
    public void run() {
        if (Configuration.LOG_ENABLED) {
            Log.i(ImAgentService.TAG, "Sending confirmation to  [https://www.imcloud.com/imenterprise/confirmdevice]...");
        }
        ConfirmDeviceRequest confirmDeviceRequest = new ConfirmDeviceRequest();
        confirmDeviceRequest.setId(this.id);
        confirmDeviceRequest.setFirmware(this.firmware);
        try {
            DefaultHttpClient defaultHttpClient = new DefaultHttpClient();
            defaultHttpClient.getConnectionManager().getSchemeRegistry().register(new Scheme("https", new DummySSLSocketFactoryApache(), 443));
            HttpConnectionParams.setConnectionTimeout(defaultHttpClient.getParams(), 10000);
            HttpConnectionParams.setSoTimeout(defaultHttpClient.getParams(), ImAgentService.READ_TIMEOUT);
            HttpPost httpPost = new HttpPost(ImAgentService.IMCLOUD_CONFIRM_DEVICE_URL);
            StringEntity stringEntity = new StringEntity(confirmDeviceRequest.toJSON());
            stringEntity.setContentEncoding(new BasicHeader("Content-Type", "application/json"));
            httpPost.setEntity(stringEntity);
            HttpResponse execute = defaultHttpClient.execute(httpPost);
            ConfirmDeviceResponse parse = ConfirmDeviceResponse.parse(execute != null ? new BufferedReader(new InputStreamReader(execute.getEntity().getContent())).readLine() : null);
            if (Configuration.LOG_ENABLED) {
                if (parse != null) {
                    ConfirmDeviceError error = parse.getError();
                    if (error == null) {
                        Log.i(ImAgentService.TAG, "Result of device confirmation [null]");
                    } else {
                        Log.i(ImAgentService.TAG, "Result of device confirmation [" + error + "] [" + error.getMessage() + "]");
                    }
                } else {
                    Log.i(ImAgentService.TAG, "Error confirming device, response is null");
                }
            }
        } catch (IllegalStateException e) {
            if (Configuration.LOG_ENABLED) {
                Log.e(ImAgentService.TAG, "Error confirming device", e);
            }
        } catch (UnsupportedEncodingException e2) {
            if (Configuration.LOG_ENABLED) {
                Log.e(ImAgentService.TAG, "Error confirming device", e2);
            }
        } catch (ClientProtocolException e3) {
            if (Configuration.LOG_ENABLED) {
                Log.e(ImAgentService.TAG, "Error confirming device", e3);
            }
        } catch (IOException e4) {
            if (Configuration.LOG_ENABLED) {
                Log.e(ImAgentService.TAG, "Error confirming device", e4);
            }
        } finally {
            Intent intent = new Intent();
            intent.setAction("it.kynetics.imwatch.ACTION_WAKE_UP_SETTINGS");
            intent.setPackage("it.kynetics.imwatch.imagent");
            this.mContext.sendBroadcast(intent);
        }
    }
}
