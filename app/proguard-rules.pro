# Keep default rules; app has no reflection-based serialization.

# ZXing core is pure Java for Android; ignore optional desktop/AWT references if R8 reports them.
-dontwarn java.awt.**
