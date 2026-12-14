package com.android.server;

import android.util.Log;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;

/* loaded from: classes.dex */
class ViewServer implements Runnable {
    private static final String COMMAND_PROTOCOL_VERSION = "PROTOCOL";
    private static final String COMMAND_SERVER_VERSION = "SERVER";
    private static final String COMMAND_WINDOW_MANAGER_LIST = "LIST";
    private static final String LOG_TAG = "ViewServer";
    private static final String VALUE_PROTOCOL_VERSION = "2";
    private static final String VALUE_SERVER_VERSION = "2";
    public static final int VIEW_SERVER_DEFAULT_PORT = 4939;
    private final int mPort;
    private ServerSocket mServer;
    private Thread mThread;
    private final WindowManagerService mWindowManager;

    ViewServer(WindowManagerService windowManager) {
        this(windowManager, VIEW_SERVER_DEFAULT_PORT);
    }

    ViewServer(WindowManagerService windowManager, int port) {
        this.mWindowManager = windowManager;
        this.mPort = port;
    }

    boolean start() throws IOException {
        if (this.mThread != null) {
            return false;
        }
        this.mServer = new ServerSocket(this.mPort, 1, InetAddress.getLocalHost());
        this.mThread = new Thread(this, "Remote View Server [port=" + this.mPort + "]");
        this.mThread.start();
        return true;
    }

    boolean stop() {
        if (this.mThread != null) {
            this.mThread.interrupt();
            this.mThread = null;
            try {
                this.mServer.close();
                this.mServer = null;
                return true;
            } catch (IOException e) {
                Log.w(LOG_TAG, "Could not close the view server");
            }
        }
        return false;
    }

    boolean isRunning() {
        return this.mThread != null && this.mThread.isAlive();
    }

    @Override // java.lang.Runnable
    public void run() {
        Socket client;
        BufferedReader in;
        String command;
        String parameters;
        boolean result;
        ServerSocket server = this.mServer;
        while (Thread.currentThread() == this.mThread) {
            Socket client2 = null;
            try {
                try {
                    client = server.accept();
                    in = null;
                } catch (Exception e) {
                    Log.w(LOG_TAG, "Connection error: ", e);
                    if (0 != 0) {
                        try {
                            client2.close();
                        } catch (IOException e2) {
                            e2.printStackTrace();
                        }
                    }
                }
                try {
                    BufferedReader in2 = new BufferedReader(new InputStreamReader(client.getInputStream()), 1024);
                    try {
                        String request = in2.readLine();
                        int index = request.indexOf(32);
                        if (index == -1) {
                            command = request;
                            parameters = "";
                        } else {
                            command = request.substring(0, index);
                            parameters = request.substring(index + 1);
                        }
                        if (COMMAND_PROTOCOL_VERSION.equalsIgnoreCase(command)) {
                            result = writeValue(client, "2");
                        } else if (COMMAND_SERVER_VERSION.equalsIgnoreCase(command)) {
                            result = writeValue(client, "2");
                        } else if (COMMAND_WINDOW_MANAGER_LIST.equalsIgnoreCase(command)) {
                            result = this.mWindowManager.viewServerListWindows(client);
                        } else {
                            result = this.mWindowManager.viewServerWindowCommand(client, command, parameters);
                        }
                        if (!result) {
                            Log.w(LOG_TAG, "An error occured with the command: " + command);
                        }
                        if (in2 != null) {
                            in2.close();
                        }
                        if (client != null) {
                            try {
                                client.close();
                            } catch (IOException e3) {
                                e3.printStackTrace();
                            }
                        }
                    } catch (Throwable th) {
                        th = th;
                        in = in2;
                        if (in != null) {
                            in.close();
                        }
                        throw th;
                    }
                } catch (Throwable th2) {
                    th = th2;
                }
            } catch (Throwable th3) {
                if (0 != 0) {
                    try {
                        client2.close();
                    } catch (IOException e4) {
                        e4.printStackTrace();
                    }
                }
                throw th3;
            }
        }
    }

    private static boolean writeValue(Socket client, String value) {
        BufferedWriter out = null;
        try {
            OutputStream clientStream = client.getOutputStream();
            BufferedWriter out2 = new BufferedWriter(new OutputStreamWriter(clientStream), 8192);
            try {
                out2.write(value);
                out2.write("\n");
                out2.flush();
                if (out2 == null) {
                    return true;
                }
                try {
                    out2.close();
                    return true;
                } catch (IOException e) {
                    return false;
                }
            } catch (Exception e2) {
                out = out2;
                if (out == null) {
                    return false;
                }
                try {
                    out.close();
                    return false;
                } catch (IOException e3) {
                    return false;
                }
            } catch (Throwable th) {
                th = th;
                out = out2;
                if (out != null) {
                    try {
                        out.close();
                    } catch (IOException e4) {
                    }
                }
                throw th;
            }
        } catch (Exception e5) {
        } catch (Throwable th2) {
            th = th2;
        }
    }
}
