-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-dontwarn java.lang.invoke.StringConcatFactory
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
}
