package app.snotes

import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout

/** Up to 16 digits split into four boxes of at most 4 digits. */
fun splitIntoBoxes(digits: String): List<String> {
    val d = cardDigits(digits)
    return List(4) { i -> d.drop(i * 4).take(4) }
}

/**
 * Puts [text] (typed overflow or a paste) into box [index] and the boxes after it.
 * The boxes before [index] stay as they are. Later boxes are overwritten.
 */
fun spreadFrom(boxes: List<String>, index: Int, text: String): List<String> {
    val chunks = cardDigits(text).take((4 - index) * 4).chunked(4)
    return List(4) { i ->
        if (i < index) boxes.getOrElse(i) { "" } else chunks.getOrElse(i - index) { "" }
    }
}

/**
 * Four boxes for a card number, always left to right, English digits. A full box moves the
 * focus on, backspace in an empty box goes back, and a pasted number spreads over the boxes.
 */
class CardBoxes(private val ui: Ui, initial: String) {

    private val boxes = ArrayList<EditText>()
    private var busy = false

    /** Called after every change made by the user or by [digits]. */
    var onChanged: () -> Unit = {}

    val view: LinearLayout = ui.row().apply { layoutDirection = View.LAYOUT_DIRECTION_LTR }

    var digits: String
        get() = boxes.joinToString("") { cardDigits(it.text.toString()) }
        set(value) {
            busy = true
            splitIntoBoxes(value).forEachIndexed { i, t -> boxes[i].setText(t) }
            busy = false
            onChanged()
        }

    init {
        val start = splitIntoBoxes(initial)
        for (i in 0 until 4) {
            val box = ui.field(start[i], "0000", ltr = true, numeric = true)
            box.gravity = Gravity.CENTER
            box.textAlignment = View.TEXT_ALIGNMENT_CENTER
            box.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
                override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    if (!busy && s != null) changed(i, s.toString())
                }
            })
            box.setOnKeyListener { _, keyCode, event ->
                if (keyCode == KeyEvent.KEYCODE_DEL && event.action == KeyEvent.ACTION_DOWN &&
                    box.text.isEmpty() && i > 0
                ) {
                    val prev = boxes[i - 1]
                    prev.requestFocus()
                    prev.setText(prev.text.toString().dropLast(1))
                    prev.setSelection(prev.text.length)
                    true
                } else {
                    false
                }
            }
            boxes.add(box)
            view.addView(box, ui.lp(width = 0, weight = 1f, end = if (i < 3) 8 else 0))
        }
    }

    private fun focus(i: Int) {
        val box = boxes[i]
        box.requestFocus()
        box.setSelection(box.text.length)
    }

    private fun changed(index: Int, text: String) {
        val clean = cardDigits(text)
        if (text == clean && clean.length <= 4) {
            if (clean.length == 4 && index < 3) focus(index + 1)
            onChanged()
            return
        }
        val spread = spreadFrom(boxes.map { it.text.toString() }, index, clean)
        busy = true
        spread.forEachIndexed { i, t -> boxes[i].setText(t) }
        busy = false
        val last = (index + (clean.length - 1) / 4).coerceIn(0, 3)
        val target = if (clean.length % 4 == 0 && last < 3 && clean.isNotEmpty()) last + 1 else last
        focus(target)
        onChanged()
    }
}
