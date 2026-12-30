package app.daylight

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class UpdateKeyTest {
    @Test fun encryptAndReadLocalCredential() {
        val sample=UUID.randomUUID().toString()
        val encrypted=UpdateKey.seal(sample)
        assertFalse(encrypted.contains(sample))
        assertEquals(sample,UpdateKey.open(encrypted))
        assertNotEquals(encrypted,UpdateKey.seal(sample))
    }
}
