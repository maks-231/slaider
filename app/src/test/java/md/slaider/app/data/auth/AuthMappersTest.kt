package md.slaider.app.data.auth

import md.slaider.app.data.remote.dto.UserDto
import org.junit.Assert.assertEquals
import org.junit.Test

class AuthMappersTest {

    @Test
    fun userDto_toDomain_copiesAllFields() {
        val dto = UserDto(id = "u1", name = "Ion", email = "ion@example.com", phone = "+37360000000")
        val domain = dto.toDomain()
        assertEquals("u1", domain.id)
        assertEquals("Ion", domain.name)
        assertEquals("ion@example.com", domain.email)
        assertEquals("+37360000000", domain.phone)
    }
}
