package app.snotes

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Test

class NumberWordsTest {
    private fun toman(s: String) = NumberWords.totalInWords(BigDecimal(s), true)

    @Test
    fun zero() = assertEquals("صفر تومان", toman("0"))

    @Test
    fun fifteen() = assertEquals("پانزده تومان", toman("15"))

    @Test
    fun hundred() = assertEquals("صد تومان", toman("100"))

    @Test
    fun thousandAndOne() = assertEquals("هزار و یک تومان", toman("1001"))

    @Test
    fun millions() = assertEquals("دو میلیون و پانصد هزار تومان", toman("2500000"))

    @Test
    fun billion() = assertEquals("یک میلیارد تومان", toman("1000000000"))

    @Test
    fun fraction() = assertEquals("دوازده تومان و پنج ریال", toman("12.5"))

    @Test
    fun rial() = assertEquals("هزار ریال", NumberWords.totalInWords(BigDecimal("1000"), false))

    @Test
    fun tensAndHundreds() = assertEquals("صد و بیست و سه", NumberWords.words(java.math.BigInteger.valueOf(123)))
}
