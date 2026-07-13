# Vosk faengt seine Modell-/Recognizer-Klassen ueber JNI + Reflection ab;
# R8 darf diese in der Release-Minifizierung nicht umbenennen/entfernen.
-keep class org.vosk.** { *; }

# JNA greift per JNI direkt auf Feld-IDs von com.sun.jna.Pointer zu
# (Native.initIDs). R8 darf dessen Felder/Klassen nicht umbenennen oder
# entfernen, sonst crasht der native Aufruf beim App-Start mit
# "Can't obtain peer field ID for class com.sun.jna.Pointer".
-keep class com.sun.jna.** { *; }
-keepclassmembers class com.sun.jna.** { *; }
-dontwarn com.sun.jna.**
