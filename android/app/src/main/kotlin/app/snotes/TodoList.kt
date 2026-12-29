package app.snotes

import java.util.Locale

/** The fixed hidden title stored with every todo note. */
const val TODO_TITLE = "Todo list"

private const val TODO_DRAFT_TITLE = "Untitled draft"

private val TODO_CATEGORY_NAMES = setOf(
    "todo", "to-do", "todos", "tasks", "کار", "کارها", "لیست کارها",
)

private val TODO_LINE_RE = Regex("^\\[( |x|X)\\](?:\\s+(.*))?$")
private val NEWLINES_RE = Regex("[\\r\\n]+")

/** One line of a todo note. */
data class TodoItem(val text: String, val done: Boolean)

/** True for the category names that hold todo checklists. */
fun isTodoCategory(name: String): Boolean =
    name.trim().lowercase(Locale.ROOT) in TODO_CATEGORY_NAMES

/**
 * Reads a stored note as todo items. A real title (old notes) becomes the first unchecked item;
 * each non-blank body line is an item, with an optional leading `[ ] ` or `[x] `.
 */
fun parseTodo(title: String, body: String): List<TodoItem> {
    val items = ArrayList<TodoItem>()
    val t = title.trim()
    if (t.isNotEmpty() && t != TODO_TITLE && t != TODO_DRAFT_TITLE) {
        items.add(TodoItem(t, false))
    }
    for (raw in body.lines()) {
        val line = raw.trim()
        if (line.isEmpty()) continue
        val m = TODO_LINE_RE.matchEntire(line)
        if (m != null) {
            val text = m.groupValues[2].trim()
            if (text.isNotEmpty()) items.add(TodoItem(text, m.groupValues[1] != " "))
        } else {
            items.add(TodoItem(line, false))
        }
    }
    return items
}

/** Writes items as one `[ ] text` or `[x] text` line each; blank items are dropped. */
fun todoBody(items: List<TodoItem>): String = items.mapNotNull { item ->
    val text = item.text.replace(NEWLINES_RE, " ").trim()
    if (text.isEmpty()) null else (if (item.done) "[x] " else "[ ] ") + text
}.joinToString("\n")
=== FILE: android/app/src/test/kotlin/app/snotes/TodoListTest.kt ===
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
