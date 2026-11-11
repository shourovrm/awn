package app.awn.quran

import androidx.compose.runtime.MutableState
import app.awn.quran.core.data.WordRoot
import app.awn.quran.tabs.AwnTab

/** Where Back from the page words leads: [quranPage] on the Quran screen, over [tab]. */
internal data class PageWordsReturn(val quranPage: Int, val tab: AwnTab)

/**
 * Opens the Learn tab at the words or the root page of a Quran page, and brings the user back to
 * that page from there.
 */
internal class PageWordsNavigation(
    private val tabs: TabNavigation,
    private val currentTab: AwnTab,
    private val requestPageWords: (Int) -> Unit,
    private val requestRootPage: (WordRoot) -> Unit,
    // The state itself, not its value: Back may come through an instance built before the page
    // words were shown, and must still see where they were opened from.
    private val returnTo: MutableState<PageWordsReturn?>,
) {
    /**
     * Closes everything above the tabs and shows the Learn tab at the words of [page], the page of
     * the Quran screen that asked. [leavePageWords] brings the user back to that page.
     */
    fun showPageWords(page: Int) {
        returnTo.value = PageWordsReturn(quranPage = page, tab = currentTab)
        requestPageWords(page)
        tabs.showTab(AwnTab.Learn)
    }

    /**
     * Closes everything above the tabs and shows the Learn tab at the root page of [root], opened
     * from the Quran page [quranPage]. Back from it returns to that page, as from the page words.
     */
    fun showRootPage(root: WordRoot, quranPage: Int) {
        returnTo.value = PageWordsReturn(quranPage = quranPage, tab = currentTab)
        requestRootPage(root)
        tabs.showTab(AwnTab.Learn)
    }

    /** Back from the page words: the tab selected before, then the Quran page they came from. */
    fun leavePageWords() {
        val destination = returnTo.value
        returnTo.value = null
        if (destination != null) {
            tabs.selectTab(destination.tab)
            tabs.openQuran(destination.quranPage, null)
        }
    }
}
