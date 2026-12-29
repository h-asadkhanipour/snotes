package app.snotes

import org.junit.Assert.assertEquals
import org.junit.Test

class TodoExportTest {
    @Test
    fun boxesShowDoneAndOpenItems() {
        val items = listOf(TodoItem("milk", false), TodoItem("eggs", true))
        assertEquals("☐ milk\n☑ eggs", todoExportText(items))
    }

    @Test
    fun blankItemsAreDropped() {
        val items = listOf(TodoItem("  ", true), TodoItem("bread", false), TodoItem("", false))
        assertEquals("☐ bread", todoExportText(items))
    }

    @Test
    fun newlinesInsideAnItemBecomeSpaces() {
        assertEquals("☑ a b", todoExportText(listOf(TodoItem("a\nb", true))))
    }

    @Test
    fun legacyNoteExportsItsTitleAsFirstItem() {
        assertEquals("☐ Buy\n☑ eggs", todoExportText(parseTodo("Buy", "[x] eggs")))
    }

    @Test
    fun persianItemsKeepTheirText() {
        assertEquals("☐ شیر", todoExportText(listOf(TodoItem("شیر", false))))
    }

    @Test
    fun emptyListGivesEmptyText() {
        assertEquals("", todoExportText(emptyList()))
    }
}
