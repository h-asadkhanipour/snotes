package app.snotes

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Test

class CurrencyTest {

    @Test
    fun tomanStoredValues() {
        assertEquals(BigDecimal("10000"), Currency.RIAL.fromToman(BigDecimal("1000")))
        assertEquals(BigDecimal("1000"), Currency.RIAL.toToman(BigDecimal("10000")))
        assertEquals(BigDecimal("1000"), Currency.TOMAN.fromToman(BigDecimal("1000")))
    }

    @Test
    fun rialStoredValues() {
        assertEquals(BigDecimal("1000"), Currency.TOMAN.fromRial(BigDecimal("10000")))
        assertEquals(BigDecimal("10000"), Currency.TOMAN.toRial(BigDecimal("1000")))
        assertEquals(BigDecimal("0.5"), Currency.TOMAN.fromRial(BigDecimal("5")))
        assertEquals(BigDecimal("5"), Currency.TOMAN.toRial(BigDecimal("0.5")))
    }

    @Test
    fun textThatIsNotANumberIsUnchanged() {
        assertEquals("abc", Currency.RIAL.fromTomanText("abc"))
        assertEquals("1250", Currency.RIAL.fromTomanText("125"))
    }

    @Test
    fun unknownSavedKeyMeansToman() {
        assertEquals(Currency.TOMAN, Currency.fromKey(null))
        assertEquals(Currency.RIAL, Currency.fromKey("rial"))
    }
}
