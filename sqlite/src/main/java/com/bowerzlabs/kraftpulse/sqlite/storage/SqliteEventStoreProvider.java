//package com.bowerzlabs.kraftpulse.sqlite.storage;
//
//import com.bowerzlabs.kraftpulse.shared.config.StorageSettings;
//import com.bowerzlabs.kraftpulse.shared.store.EventStoreProvider;
//import com.bowerzlabs.kraftpulse.shared.store.KraftPulseEventStore;
//import com.fasterxml.jackson.databind.ObjectMapper;
//
///**
// * Discovers and creates SQLite-backed event stores for KraftPulse.
// *
// * <p>This provider supports SQLite storage settings and is intended
// * to be discovered through Java's {@link java.util.ServiceLoader}.</p>
// */
//public final class SqliteEventStoreProvider implements EventStoreProvider {
//
//    private ObjectMapper mapper = new ObjectMapper();
//
//    @Override
//    public boolean supports(StorageSettings settings) {
//        return settings instanceof StorageSettings.Sqlite;
//    }
//
//    @Override
//    public KraftPulseEventStore create(StorageSettings settings) {
//        if (!(settings instanceof StorageSettings.Sqlite sqliteSettings)) {
//            throw new IllegalArgumentException(
//                    "SqliteEventStoreProvider only supports SQLite storage"
//            );
//        }
//
//        return new SqliteEventStore(sqliteSettings, mapper);
//    }
//
//}

package com.bowerzlabs.kraftpulse.sqlite.storage;

import com.bowerzlabs.kraftpulse.shared.config.StorageSettings;
import com.bowerzlabs.kraftpulse.shared.store.EventStoreProvider;
import com.bowerzlabs.kraftpulse.shared.store.KraftPulseEventStore;
import com.bowerzlabs.kraftpulse.sqlite.datasource.SingleFileSqliteDataSource;
import com.bowerzlabs.kraftpulse.sqlite.migration.KraftPulseSqliteMigrator;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Discovers and creates SQLite-backed event stores for KraftPulse.
 *
 * <p>This provider supports SQLite storage settings and is intended
 * to be discovered through Java's {@link java.util.ServiceLoader}.</p>
 *
 * <p>Every store is migrated here, against its own file, so each KraftPulse instance
 * (default or per module) gets its schema regardless of who created it. Flyway is
 * idempotent, so a database that was already migrated elsewhere is left untouched.</p>
 */
public final class SqliteEventStoreProvider implements EventStoreProvider {

    private final ObjectMapper mapper = new ObjectMapper();

    @Override
    public boolean supports(StorageSettings settings) {
        return settings instanceof StorageSettings.Sqlite;
    }

    @Override
    public KraftPulseEventStore create(StorageSettings settings) {
        if (!(settings instanceof StorageSettings.Sqlite sqliteSettings)) {
            throw new IllegalArgumentException(
                    "SqliteEventStoreProvider only supports SQLite storage"
            );
        }

        KraftPulseSqliteMigrator.migrate(new SingleFileSqliteDataSource(sqliteSettings.filePath()));

        return new SqliteEventStore(sqliteSettings, mapper);
    }

}
