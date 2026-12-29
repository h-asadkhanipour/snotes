package app.snotes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TodoListTest {

    @Test
    fun legacyTitleBecomesFirstItem() {
        val items = parseTodo("Buy milk", "eggs\nbread")
        assertEquals(
            listOf(TodoItem("Buy milk", false), TodoItem("eggs", false), TodoItem("bread", false)),
            items,
        )
    }

    @Test
    fun fixedTitleIsNotAnItem() {
        assertEquals(listOf(TodoItem("eggs", false)), parseTodo(TODO_TITLE, "eggs"))
        assertEquals(listOf(TodoItem("eggs", false)), parseTodo("Untitled draft", "eggs"))
        assertEquals(listOf(TodoItem("eggs", false)), parseTodo("   ", "eggs"))
    }

    @Test
    fun checkedStateIsRead() {
        val items = parseTodo(TODO_TITLE, "[ ] one\n[x] two\n[X] three\nfour")
        assertEquals(
            listOf(
                TodoItem("one", false),
                TodoItem("two", true),
                TodoItem("three", true),
                TodoItem("four", false),
            ),
            items,
        )
    }

    @Test
    fun roundTrip() {
        val items = listOf(TodoItem("one", false), TodoItem("two", true))
        val body = todoBody(items)
        assertEquals("[ ] one\n[x] two", body)
        assertEquals(items, parseTodo(TODO_TITLE, body))
    }

    @Test
    fun blankLinesAndEmptyMarkersAreSkipped() {
        assertEquals(
            listOf(TodoItem("a", false), TodoItem("b", true)),
            parseTodo(TODO_TITLE, "\n[ ] a\n\n   \n[ ]\n[x]\n[x] b\n"),
        )
        assertEquals("[ ] a", todoBody(listOf(TodoItem("  ", false), TodoItem("a", false))))
        assertEquals("", todoBody(emptyList()))
    }

    @Test
    fun newlinesInsideAnItemBecomeSpaces() {
        assertEquals("[ ] one two", todoBody(listOf(TodoItem("one\ntwo", false))))
    }

    @Test
    fun persianTextSurvives() {
        val items = listOf(TodoItem("خرید نان", true), TodoItem("زنگ زدن به علی", false))
        assertEquals(items, parseTodo(TODO_TITLE, todoBody(items)))
    }

    @Test
    fun categoryNames() {
        for (n in listOf("todo", "To-Do", " TODOS ", "tasks", "کار", "کارها", "لیست کارها")) {
            assertTrue(n, isTodoCategory(n))
        }
        assertFalse(isTodoCategory("کارت"))
        assertFalse(isTodoCategory("cards"))
        assertFalse(isTodoCategory(""))
    }
}
