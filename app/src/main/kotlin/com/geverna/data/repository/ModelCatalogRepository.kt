package com.geverna.data.repository

import com.geverna.data.catalog.CatalogEntry

interface ModelCatalogRepository {
    suspend fun getVisibleEntries(): List<CatalogEntry>

    suspend fun getCachedVisibleEntries(): List<CatalogEntry> = getVisibleEntries()
}
