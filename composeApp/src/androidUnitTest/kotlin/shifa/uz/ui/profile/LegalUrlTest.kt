package shifa.uz.ui.profile

import com.google.common.truth.Truth.assertThat
import org.junit.Test

// UIT B36: legal pages open in the app's language, not the one the site guesses from the IP.
class LegalUrlTest {
    @Test
    fun `the language goes into the query, before the fragment`() {
        assertThat(legalUrl("https://shifa.uz/#privacy", "en")).isEqualTo("https://shifa.uz/?lang=en#privacy")
        assertThat(legalUrl("https://shifa.uz/terms", "de")).isEqualTo("https://shifa.uz/terms?lang=de")
    }

    @Test
    fun `an existing query keeps its parameters`() {
        assertThat(legalUrl("https://shifa.uz/?a=1#privacy", "uz")).isEqualTo("https://shifa.uz/?a=1&lang=uz#privacy")
    }

    @Test
    fun `a link that names a language or another site stays as it is`() {
        assertThat(legalUrl("https://shifa.uz/?lang=ru#privacy", "en")).isEqualTo("https://shifa.uz/?lang=ru#privacy")
        assertThat(legalUrl("https://example.com/#privacy", "en")).isEqualTo("https://example.com/#privacy")
        assertThat(legalUrl("https://notshifa.uz/", "en")).isEqualTo("https://notshifa.uz/")
    }
}
