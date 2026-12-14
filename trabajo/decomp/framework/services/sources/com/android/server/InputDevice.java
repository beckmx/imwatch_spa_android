package com.android.server;

import android.view.Display;
import android.view.MotionEvent;

/* loaded from: classes.dex */
public class InputDevice {
    static final int TRACKBALL_MOVEMENT_THRESHOLD = 6;
    final AbsoluteInfo absPressure;
    final AbsoluteInfo absSize;
    final AbsoluteInfo absX;
    final AbsoluteInfo absY;
    final int classes;
    final int id;
    final String name;
    long mDownTime = 0;
    int mMetaKeysState = 0;
    final MotionState mAbs = new MotionState(0, 0);
    final MotionState mRel = new MotionState(6, 6);

    static class MotionState {
        float xMoveScale;
        int xPrecision;
        float yMoveScale;
        int yPrecision;
        MotionEvent currentMove = null;
        boolean changed = false;
        boolean down = false;
        boolean lastDown = false;
        long downTime = 0;
        int x = 0;
        int y = 0;
        int pressure = 1;
        int size = 0;

        MotionState(int mx, int my) {
            this.xPrecision = mx;
            this.yPrecision = my;
            this.xMoveScale = mx != 0 ? 1.0f / mx : 1.0f;
            this.yMoveScale = my != 0 ? 1.0f / my : 1.0f;
        }

        MotionEvent generateMotion(InputDevice device, long curTime, boolean isAbs, Display display, int orientation, int metaState) {
            int action;
            if (!this.changed) {
                return null;
            }
            float scaledX = this.x;
            float scaledY = this.y;
            float scaledPressure = 1.0f;
            float scaledSize = 0.0f;
            int edgeFlags = 0;
            if (isAbs) {
                int w = display.getWidth() - 1;
                int h = display.getHeight() - 1;
                if (orientation == 1 || orientation == 3) {
                    w = h;
                    h = w;
                }
                if (device.absX != null) {
                    scaledX = ((scaledX - device.absX.minValue) / device.absX.range) * w;
                }
                if (device.absY != null) {
                    scaledY = ((scaledY - device.absY.minValue) / device.absY.range) * h;
                }
                if (device.absPressure != null) {
                    scaledPressure = (this.pressure - device.absPressure.minValue) / device.absPressure.range;
                }
                if (device.absSize != null) {
                    scaledSize = (this.size - device.absSize.minValue) / device.absSize.range;
                }
                switch (orientation) {
                    case 1:
                        float temp = scaledX;
                        scaledX = scaledY;
                        scaledY = w - temp;
                        break;
                    case 2:
                        scaledX = w - scaledX;
                        scaledY = h - scaledY;
                        break;
                    case 3:
                        float temp2 = scaledX;
                        scaledX = h - scaledY;
                        scaledY = temp2;
                        break;
                }
                if (scaledX == 0.0f) {
                    edgeFlags = 0 + 4;
                } else if (scaledX == display.getWidth() - 1.0f) {
                    edgeFlags = 0 + 8;
                }
                if (scaledY == 0.0f) {
                    edgeFlags++;
                } else if (scaledY == display.getHeight() - 1.0f) {
                    edgeFlags += 2;
                }
            } else {
                scaledX *= this.xMoveScale;
                scaledY *= this.yMoveScale;
                switch (orientation) {
                    case 1:
                        scaledX = scaledY;
                        scaledY = -scaledX;
                        break;
                    case 2:
                        scaledX = -scaledX;
                        scaledY = -scaledY;
                        break;
                    case 3:
                        scaledX = -scaledY;
                        scaledY = scaledX;
                        break;
                }
            }
            this.changed = false;
            if (this.down != this.lastDown) {
                this.lastDown = this.down;
                if (this.down) {
                    action = 0;
                    this.downTime = curTime;
                } else {
                    action = 1;
                }
                this.currentMove = null;
                if (!isAbs) {
                    this.y = 0;
                    this.x = 0;
                }
                return MotionEvent.obtain(this.downTime, curTime, action, scaledX, scaledY, scaledPressure, scaledSize, metaState, this.xPrecision, this.yPrecision, device.id, edgeFlags);
            }
            if (this.currentMove != null) {
                this.currentMove.addBatch(curTime, scaledX, scaledY, scaledPressure, scaledSize, metaState);
                return null;
            }
            MotionEvent me = MotionEvent.obtain(this.downTime, curTime, 2, scaledX, scaledY, scaledPressure, scaledSize, metaState, this.xPrecision, this.yPrecision, device.id, edgeFlags);
            this.currentMove = me;
            return me;
        }
    }

    static class AbsoluteInfo {
        int flat;
        int fuzz;
        int maxValue;
        int minValue;
        int range;

        AbsoluteInfo() {
        }
    }

    InputDevice(int _id, int _classes, String _name, AbsoluteInfo _absX, AbsoluteInfo _absY, AbsoluteInfo _absPressure, AbsoluteInfo _absSize) {
        this.id = _id;
        this.classes = _classes;
        this.name = _name;
        this.absX = _absX;
        this.absY = _absY;
        this.absPressure = _absPressure;
        this.absSize = _absSize;
    }
}
