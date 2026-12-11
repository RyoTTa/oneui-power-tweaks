# Shizuku: newProcess is invoked through reflection.
-keepclassmembers class rikka.shizuku.Shizuku {
    private static ** newProcess(java.lang.String[], java.lang.String[], java.lang.String);
}
-keep class rikka.shizuku.ShizukuRemoteProcess { *; }
