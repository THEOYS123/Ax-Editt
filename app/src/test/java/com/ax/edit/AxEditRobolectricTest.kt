package com.ax.edit

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.ax.edit.data.CodeLanguage
import com.ax.edit.data.EditorTab
import com.ax.edit.data.FileSource
import com.ax.edit.data.PreferencesStore
import com.ax.edit.data.ProjectTemplates
import com.ax.edit.data.WorkspaceRepository
import com.ax.edit.ui.AppStartGate
import com.ax.edit.ui.AxViewModel
import com.example.R
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AxEditRobolectricTest {

    @Test
    fun appBrandingIsAxEdit() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Ax-Edit", context.getString(R.string.app_name))
        assertEquals("Welcome To Ax-Edit", context.getString(R.string.welcome_subtitle))
        assertEquals("THEOYS123", context.getString(R.string.developer_name))
    }

    @Test
    fun welcomeGateAndThemePersistence() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = PreferencesStore(context)

        val initial = store.settingsFlow.first()
        assertFalse(initial.hasSeenWelcome)
        assertTrue(initial.isDarkTheme)

        store.markWelcomeSeen()
        store.update { it.copy(isDarkTheme = false, appLanguage = "en") }

        val updated = store.settingsFlow.first()
        assertTrue(updated.hasSeenWelcome)
        assertFalse(updated.isDarkTheme)
        assertEquals("en", updated.appLanguage)

        // Resetting preferences must preserve has_seen_welcome
        store.resetPreferencesPreserveWelcome()
        val afterReset = store.settingsFlow.first()
        assertTrue(afterReset.hasSeenWelcome)
        assertTrue(afterReset.isDarkTheme)
    }

    @Test
    fun workspaceAtomicWriteTemplatesZipAndSearch() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = WorkspaceRepository(context)

        val file = repo.createNewInternalFile("hello.js", repo.scratchRoot, "const app = 'Ax-Edit';\n")
        assertTrue(file.exists())
        assertEquals("const app = 'Ax-Edit';\n", repo.readFileText(file.absolutePath, FileSource.INTERNAL).getOrThrow())

        val proj = repo.createProjectFromTemplate("TestWeb", ProjectTemplates.all.first { it.id == "html_css_js" })
        assertTrue(File(proj.rootPath, "index.html").exists())
        assertTrue(File(proj.rootPath, "style.css").exists())
        assertTrue(File(proj.rootPath, "script.js").exists())

        val matches = repo.searchInDirectory(File(proj.rootPath), "AX-EDIT", caseSensitive = false, wholeWord = false, useRegex = false)
        assertTrue(matches.isNotEmpty())

        val zip = repo.exportDirectoryToZip(File(proj.rootPath), "TestWeb.zip").getOrThrow()
        assertTrue(zip.exists() && zip.length() > 0)
    }

    @Test
    fun sessionTabsPersistSelectionAndManualLanguage() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = WorkspaceRepository(context)
        val tab = EditorTab(
            id = "tab-1",
            fileName = "index.html",
            content = "<h1>Ax-Edit</h1>",
            savedContent = "<h1>Ax-Edit</h1>",
            cursorIndex = 4,
            selectionEnd = 11,
            detectedLanguage = CodeLanguage.HTML,
            manualLanguage = CodeLanguage.XML,
        )
        repo.saveSessionTabs(listOf(tab), tab.id)
        val (restored, activeId) = repo.loadSessionTabs()
        assertEquals("tab-1", activeId)
        assertEquals(1, restored.size)
        assertEquals(4, restored.first().cursorIndex)
        assertEquals(11, restored.first().selectionEnd)
        assertEquals(CodeLanguage.XML, restored.first().manualLanguage)
        assertEquals(CodeLanguage.XML, restored.first().activeLanguage)
    }

    @Test
    fun welcomeShowsOnFreshLaunchEvenAfterPreviouslySeen() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val store = PreferencesStore(app)
        store.markWelcomeSeen()
        assertTrue(store.settingsFlow.first().hasSeenWelcome)

        val vm = AxViewModel(app)
        assertEquals(AppStartGate.ShowWelcome, vm.startGate.value)
        vm.onWelcomeFinished()
        assertEquals(AppStartGate.Ready, vm.startGate.value)
    }
}
