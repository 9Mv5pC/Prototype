package com.prototype.browser.browser.tabs

import com.prototype.browser.data.db.TabDao
import com.prototype.browser.data.db.TabEntity
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeTabDao : TabDao {
    private val items = LinkedHashMap<String, TabEntity>()
    private val flow = MutableStateFlow<List<TabEntity>>(emptyList())

    override fun observeTabs(): Flow<List<TabEntity>> = flow
    override suspend fun getTabs(): List<TabEntity> = items.values.sortedBy { it.position }
    override suspend fun getTab(tabId: String): TabEntity? = items[tabId]
    override suspend fun getSelectedTab(): TabEntity? = items.values.firstOrNull { it.isSelected }
    override suspend fun upsertTab(tab: TabEntity) {
        items[tab.tabId] = tab
        flow.value = getTabs()
    }
    override suspend fun updateTabs(tabs: List<TabEntity>) {
        tabs.forEach { items[it.tabId] = it }
        flow.value = getTabs()
    }
    override suspend fun selectTab(tabId: String) {
        items.keys.toList().forEach { id ->
            items[id]?.let { items[id] = it.copy(isSelected = id == tabId) }
        }
        flow.value = getTabs()
    }
    override suspend fun deleteTab(tabId: String) {
        items.remove(tabId)
        flow.value = getTabs()
    }
    override suspend fun deleteAll() {
        items.clear()
        flow.value = emptyList()
    }
}

class TabRepositoryTest {

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun restoreCreatesDefaultTabWhenEmptyAndPreservesAcrossRestores() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val dao = FakeTabDao()
        val repo1 = TabRepository(dao, dispatcher)
        repo1.restoreIfNeeded()
        assertEquals(1, repo1.normalTabs.value.size)

        val created = repo1.createTab(url = "https://example.org", title = "Example")

        val repo2 = TabRepository(dao, dispatcher)
        repo2.restoreIfNeeded()
        assertEquals(2, repo2.normalTabs.value.size)
        assertEquals(created.tabId, repo2.selectedNormalTabId.value)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun incognitoTabsAreIsolatedFromNormalDaoAndSupportUndo() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val dao = FakeTabDao()
        val repo = TabRepository(dao, dispatcher)
        repo.restoreIfNeeded()

        val inc = repo.createTab(url = "https://private.example", incognito = true)
        assertTrue(repo.isIncognitoMode.value)
        assertEquals(1, repo.incognitoTabs.value.size)
        assertEquals(1, dao.getTabs().size) // Only normal tab persisted

        var allIncClosed = false
        repo.closeTab(inc.tabId) { allIncClosed = true }
        assertTrue(allIncClosed)
        assertFalse(repo.isIncognitoMode.value)
        assertTrue(repo.incognitoTabs.value.isEmpty())

        repo.undoLastClose()
        assertEquals(1, repo.incognitoTabs.value.size)
        assertNotNull(repo.activeTab())
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun closingChildTabReturnsFocusToParentTab() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val dao = FakeTabDao()
        val repo = TabRepository(dao, dispatcher)
        repo.restoreIfNeeded()
        val parent = repo.normalTabs.value.first()
        repo.createTab(url = "https://other.org")
        val child = repo.createTab(url = "https://child.org", parentTabId = parent.tabId)
        assertEquals(child.tabId, repo.selectedNormalTabId.value)

        repo.closeTab(child.tabId)
        assertEquals(parent.tabId, repo.selectedNormalTabId.value)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun reorderDuplicateAndCloseOthersWorkWithUndo() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val dao = FakeTabDao()
        val repo = TabRepository(dao, dispatcher)
        repo.restoreIfNeeded()
        val t1 = repo.normalTabs.value.first()
        val t2 = repo.createTab(url = "https://two.org", title = "Two")
        val dup = repo.duplicateTab(t2.tabId)
        assertNotNull(dup)
        assertEquals(3, repo.normalTabs.value.size)

        repo.reorderTabs(incognito = false, fromIndex = 0, toIndex = 2)
        assertEquals(t1.tabId, repo.normalTabs.value[2].tabId)

        repo.closeOtherTabs(keepTabId = t2.tabId, incognito = false)
        assertEquals(1, repo.normalTabs.value.size)
        assertEquals(t2.tabId, repo.normalTabs.value.first().tabId)

        repo.undoLastClose()
        assertEquals(3, repo.normalTabs.value.size)

        repo.closeAllTabs(incognito = false)
        assertEquals(0, repo.normalTabs.value.size)
    }
}
