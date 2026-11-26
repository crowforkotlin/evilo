package crow.evilo.feature.reader

internal actual fun browserSupportsReaderWakeLock(): Boolean =
    js("!!(self.isSecureContext && navigator.wakeLock && navigator.wakeLock.request)")

/** Pending acquisitions release themselves if the reader exits before the Promise resolves. */
internal actual fun browserAcquireReaderWakeLock(onFailure: () -> Unit): () -> Unit {
    val dispose: dynamic = js("""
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
    return { dispose() }
}
