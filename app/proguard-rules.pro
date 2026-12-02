# Konuş Bakalım - ProGuard kuralları
# Vosk (ses tanıma) JNA kullanır
-keep class com.sun.jna.* { *; }
-keepclassmembers class * extends com.sun.jna.* { public *; }
-keep class org.vosk.** { *; }
