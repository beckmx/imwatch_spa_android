import ctypes, platform, sys
print("machine:", platform.machine(), "| python:", sys.version.split()[0])
libs = [
 "/System/Library/Frameworks/QTKit.framework/Versions/A/QTKit",
 "/System/Library/Frameworks/ForceFeedback.framework/Versions/A/ForceFeedback",
 "/System/Library/Frameworks/AVFoundation.framework/Versions/A/AVFoundation",
 "/System/Library/Frameworks/CoreMedia.framework/Versions/A/CoreMedia",
 "/System/Library/Frameworks/CoreVideo.framework/Versions/A/CoreVideo",
 "/System/Library/Frameworks/AudioUnit.framework/Versions/A/AudioUnit",
 "/System/Library/Frameworks/CoreAudio.framework/Versions/A/CoreAudio",
 "/System/Library/Frameworks/IOKit.framework/Versions/A/IOKit",
 "/System/Library/Frameworks/Cocoa.framework/Versions/A/Cocoa",
 "/System/Library/Frameworks/AppKit.framework/Versions/C/AppKit",
 "/System/Library/Frameworks/ApplicationServices.framework/Versions/A/ApplicationServices",
 "/System/Library/Frameworks/Foundation.framework/Versions/C/Foundation",
 "/System/Library/Frameworks/CoreFoundation.framework/Versions/A/CoreFoundation",
 "/System/Library/Frameworks/Carbon.framework/Versions/A/Carbon",
 "/System/Library/Frameworks/OpenGL.framework/Versions/A/OpenGL",
 "/usr/lib/libobjc.A.dylib",
 "/usr/lib/libc++.1.dylib",
 "/usr/lib/libSystem.B.dylib",
]
for l in libs:
    try:
        ctypes.CDLL(l)
        print("OK  ", l)
    except OSError as e:
        print("FAIL", l, "->", str(e)[:200])
