@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package crow.evilo.feature.reader

import kotlin.js.JsAny
import kotlin.js.js

internal actual fun browserSupportsReaderWakeLock(): Boolean =
    js("!!(self.isSecureContext && navigator.wakeLock && navigator.wakeLock.request)")

private fun acquireWakeLock(onFailure: () -> Unit): JsAny = js("""
    (function(onFailure) {
        var active = true;
        var sentinel = null;
        var pending = false;
        function acquire() {
            if (!active || pending || sentinel || document.visibilityState !== 'visible') return;
            pending = true;
            navigator.wakeLock.request('screen').then(function(lock) {
                pending = false;
                if (!active) { lock.release().catch(onFailure); return; }
                sentinel = lock;
                lock.addEventListener('release', function() { if (sentinel === lock) sentinel = null; });
            }).catch(function() { pending = false; if (active) onFailure(); });
        }
        document.addEventListener('visibilitychange', acquire);
        acquire();
        return function() {
            active = false;
            document.removeEventListener('visibilitychange', acquire);
            var lock = sentinel;
            sentinel = null;
            if (lock) lock.release().catch(onFailure);
        };
    })(onFailure)
""")
private fun releaseWakeLock(dispose: JsAny): Unit = js("dispose()")

internal actual fun browserAcquireReaderWakeLock(onFailure: () -> Unit): () -> Unit {
    val dispose = acquireWakeLock(onFailure)
    return { releaseWakeLock(dispose) }
}
