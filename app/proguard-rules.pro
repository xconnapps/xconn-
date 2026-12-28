# xconn Noor Quran TV v1.7 — R8 obfuscation/shrinking rules.
# Manifest components must keep their names; everything else is renamed.
-keep class com.xconn.noorqurantv.MainActivity { *; }
-keep class com.xconn.noorqurantv.PopupActivity { *; }
-keep class com.xconn.noorqurantv.OverlayService { *; }
-keep class com.xconn.noorqurantv.ApkProvider { *; }
-keep class com.xconn.noorqurantv.ReminderReceiver { *; }
-keep class com.xconn.noorqurantv.BootReceiver { *; }
# Custom views inflated/constructed by name in code paths.
-keep class com.xconn.noorqurantv.OrnamentView { *; }
-keep class com.xconn.noorqurantv.OrnateButton { *; }
-keep class com.xconn.noorqurantv.PopupBorderView { *; }
-keep class com.xconn.noorqurantv.R { *; }
-keep class com.xconn.noorqurantv.R$* { *; }

-keepattributes Exceptions,InnerClasses,EnclosingMethod
-dontwarn **
-allowaccessmodification
-overloadaggressively
-dontusemixedcaseclassnames
-verbose

# QR encoder must survive obfuscation untouched (v1.10.15).
-keep class com.google.zxing.** { *; }
-keep class com.xconn.noorqurantv.QrView { *; }
