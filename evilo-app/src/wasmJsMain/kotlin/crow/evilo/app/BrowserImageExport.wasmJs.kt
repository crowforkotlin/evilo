@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
package crow.evilo.app

import kotlin.js.js

internal actual fun supportsImageFileShare(): Boolean = js("!!(navigator.share && navigator.canShare && typeof File !== 'undefined' && navigator.canShare({files:[new File(['x'],'image.png',{type:'image/png'})]}))")
internal actual fun startBrowserImageExport(base64: String, filename: String, mime: String, share: Boolean, completion: (Int) -> Unit): Unit = js("""
(function () {
    try {
        const binary = atob(base64), bytes = new Uint8Array(binary.length);
        for (let i = 0; i < binary.length; i++) bytes[i] = binary.charCodeAt(i);
        const file = new File([bytes], filename, {type: mime});
        if (share) {
            if (!navigator.share || !navigator.canShare || !navigator.canShare({files: [file]})) { completion(3); return; }
            if (navigator.userActivation && !navigator.userActivation.isActive) { completion(2); return; }
            navigator.share({files: [file]}).then(() => completion(0), e => completion(e.name === 'AbortError' ? 1 : 5));
        } else {
            const url = URL.createObjectURL(file), link = document.createElement('a');
            const urls = globalThis.__eviloImageExportUrls || (globalThis.__eviloImageExportUrls = new Set());
            urls.add(url); link.href = url; link.download = filename;
            document.body.appendChild(link); link.click(); link.remove();
            setTimeout(() => { URL.revokeObjectURL(url); urls.delete(url); }, 30000);
            completion(4);
        }
    } catch (_) { completion(5); }
})()
""")
internal actual fun cleanBrowserImageExports(): Unit = js("{ const urls = globalThis.__eviloImageExportUrls; if (urls) { urls.forEach(url => URL.revokeObjectURL(url)); urls.clear(); } }")
