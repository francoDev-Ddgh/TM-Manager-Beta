# ─────────────────────────────────────────────
# Reglas conservadoras: solo lo indispensable
# para que Shizuku, AIDL y junrar no se rompan.
# Nada de -dontobfuscate ni -dontoptimize:
# dejamos que R8 shrink y optimice libremente,
# solo protegemos lo que usa reflection/Binder.
# ─────────────────────────────────────────────

# Shizuku: usa AIDL + Binder, necesita que las clases
# generadas y la API pública no se toquen
-keep class rikka.shizuku.** { *; }
-keep interface rikka.shizuku.** { *; }
-dontwarn rikka.shizuku.**

# Nuestro propio AIDL generado (ITmpFileService)
-keep class com.tmp.fileadmin.core.shizuku.ITmpFileService { *; }
-keep class com.tmp.fileadmin.core.shizuku.ITmpFileService$* { *; }

# junrar: parsea archivos RAR con reflection interna
# para ciertos headers, mejor no tocarlo
-keep class com.github.junrar.** { *; }
-dontwarn com.github.junrar.**

# Mantener nombres de clases Parcelable/AIDL en general
-keepclassmembers class * implements android.os.Parcelable {
    public static final android.os.Parcelable$Creator *;
}

# Compose: reglas estándar recomendadas por Google
-keep class androidx.compose.** { *; }
-dontwarn androidx.compose.**