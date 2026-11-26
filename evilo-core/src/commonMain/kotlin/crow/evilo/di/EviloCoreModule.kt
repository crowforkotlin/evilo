package crow.evilo.di

import androidx.datastore.core.DataStore
import crow.evilo.appearance.AppearanceSettingsStore
import crow.evilo.feature.reader.ReaderSettingsStore
import crow.evilo.search.SearchHistoryStore
import crow.evilo.app.AppPluginController
import crow.evilo.app.PluginSessionFactory
import crow.evilo.feature.browse.PluginHomeStore
import crow.evilo.feature.reader.MediaBrowserController
import crow.evilo.feature.reader.MediaSourceSession
import crow.evilo.model.MediaKind
import crow.evilo.network.ktor.BoundedHttpTransport
import crow.evilo.network.ktor.createEviloHttpClient
import crow.evilo.plugin.api.HostDescriptor
import crow.evilo.plugin.catalog.PluginCatalogRepository
import crow.evilo.storage.EviloPreferences
import crow.evilo.storage.EviloPreferencesRepository
import crow.evilo.storage.MemoryPluginManifestCache
import crow.evilo.storage.PluginCatalogStore
import crow.evilo.storage.PluginManifestCache
import crow.wasmline.loader.WasmlineTrustedKeys
import kotlinx.coroutines.CoroutineScope
import org.koin.dsl.module

fun eviloCoreModule(
    host: HostDescriptor,
    trustedKeys: WasmlineTrustedKeys,
    preferences: DataStore<EviloPreferences>,
    catalogs: PluginCatalogStore,
    appScope: CoroutineScope,
    debugDiagnostics: Boolean = false,
    manifests: PluginManifestCache = MemoryPluginManifestCache(),
) = module {
    single { host }
    single { trustedKeys }
    single<DataStore<EviloPreferences>> { preferences }
    single<PluginCatalogStore> { catalogs }
    single<PluginManifestCache> { manifests }
    single { EviloPreferencesRepository(get()) }
    single { AppearanceSettingsStore(get<EviloPreferencesRepository>(), appScope) }
    single { ReaderSettingsStore(get<EviloPreferencesRepository>(), appScope) }
    single { crow.evilo.feature.reader.ImageSettingsStore(get<EviloPreferencesRepository>(), appScope) }
    single { crow.evilo.feature.reader.ReaderExperienceStore(get<EviloPreferencesRepository>(), appScope) }
    single { crow.evilo.feature.reader.CatalogDisplaySettingsStore(get<EviloPreferencesRepository>(), appScope) }
    single { SearchHistoryStore(get<EviloPreferencesRepository>(), appScope) }
    single { createEviloHttpClient() }
    single { BoundedHttpTransport(get()) }
    single { PluginCatalogRepository(get(), get(), get(), get(), officialKeys = get()) }
    single { PluginSessionFactory(get(), get(), get(), get(), get()) }
    single { AppPluginController(get(), get<PluginSessionFactory>(), appScope, debugDiagnostics) }
    single { PluginHomeStore(get(), get(), appScope) }
    factory { (session: MediaSourceSession, kind: MediaKind) -> MediaBrowserController(session, kind, appScope) }
}
