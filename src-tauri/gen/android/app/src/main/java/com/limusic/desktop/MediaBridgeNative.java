package com.limusic.desktop;

/**
 * The one Kotlin -> Rust entry point.
 *
 * Kept as a plain Java class with static native methods: `@JvmStatic external fun` inside a Kotlin
 * `object` is easy to get wrong (the generated method can end up as an instance method), and a
 * mismatch is an UnsatisfiedLinkError at the first notification tap. A Java static method has
 * exactly one JNI name.
 */
public final class MediaBridgeNative {
    private MediaBridgeNative() {}

    /** "play", "pause", "toggle", "next", "previous", "seek:<seconds>". */
    public static native void nativeCommand(String command);

    /** Caches the JVM and the MediaBridge class while a Java frame's class loader is current. */
    public static native void nativeInit();

    /** Android Back pressed: ask the SPA to close a modal / navigate. */
    public static native void nativeBack();

    /** A cookie header captured by LoginActivity; validated and stored by Rust. */
    public static native void nativeLoginCookie(String cookie);

    /** Report a sign-in failure to the SPA (e.g. the login activity could not start). */
    public static native void nativeLoginError(String message);
}
