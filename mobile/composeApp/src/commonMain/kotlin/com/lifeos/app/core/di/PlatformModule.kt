package com.lifeos.app.core.di

import org.koin.core.module.Module

/**
 * Platform-only Koin bindings: the Ktor HTTP client engine, the DataStore
 * factory and the [com.lifeos.app.core.storage.SecretCipher], which require
 * platform-specific construction (Android needs a Context and its Keystore;
 * iOS resolves its own sandbox paths). Everything else is
 * shared and lives in [networkModule] / [storageModule].
 *
 * Actual implementations live in androidMain and iosMain.
 */
expect fun platformModule(): Module
