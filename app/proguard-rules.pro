# Otimização A1 — regras do R8 (release)
# Regra geral: nada de reflexão fora das libs; manter o que é referenciado por NOME
# (manifest meta-data, Room/Firestore, JS da WebView Luzia).

# Stack traces legíveis nos relatórios de crash
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Referenciado por nome no AndroidManifest (meta-data do Cast)
-keep class com.romeu.meuappiptv.CastOptionsProvider { *; }

# Firestore desserializa por REFLEXÃO (nomes de campo/ construtor): todo o
# pacote data (entidades Room + modelos Firestore) precisa manter nomes.
-keep class com.romeu.meuappiptv.data.** { *; }

# Media3/ExoPlayer, OkHttp 5 e Firebase já trazem regras de consumo — só ruído:
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.checkerframework.**
-dontwarn androidx.media3.**
-dontwarn com.google.errorprone.annotations.**
-dontwarn org.jetbrains.annotations.**
-dontwarn javax.annotation.**

# LiteRT/TFLite carrega ops por nome
-keep class org.tensorflow.lite.** { *; }
-dontwarn org.tensorflow.**