package com.ngrok;

/** Android loads the SDK from the APK's native library directory. */
final class Runtime {
    static void load() {
        System.loadLibrary("ngrok_java");
    }

    static Logger getLogger() {
        return new Logger();
    }

    static native void init(Logger logger);

    static final class Logger {
        public String getLevel() {
            return "ERROR";
        }

        public void log(String level, String target, String message) {
            // Keep SDK diagnostics, endpoint URLs and credentials out of Logcat.
        }
    }
}
