package md.slaider.app.data.auth

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import md.slaider.app.data.remote.SlaiderApi
import md.slaider.app.data.remote.dto.LoginRequestDto
import md.slaider.app.data.remote.dto.ProfileUpdateRequestDto
import md.slaider.app.data.remote.dto.RegisterRequestDto
import md.slaider.app.data.remote.dto.TokenResponseDto
import md.slaider.app.data.remote.dto.UserDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthRepositoryTest {

    private val api = mockk<SlaiderApi>()
    private val tokenStore = mockk<TokenStore>(relaxed = true)

    private fun sampleUserDto() = UserDto(id = "u1", name = "Ion", email = "ion@example.com", phone = "+37360000000")

    // AuthRepository's init block restores any stored session on a hardcoded
    // real Dispatchers.IO coroutine, concurrently with whatever the test does
    // next. With storedToken == null (the common case for tests exercising
    // login()/register()/etc. directly) that background restore just (re)sets
    // currentUser to null — harmless on its own, but a real race against a
    // test's own subsequent assertions if it resolves after them. A brief
    // real-time wait here (runBlocking, not the calling test's runTest virtual
    // time) lets that trivial restore finish before the repository is handed
    // to the test.
    private fun repository(storedToken: String? = null): AuthRepository {
        every { tokenStore.tokenFlow } returns flowOf(storedToken)
        val repository = AuthRepository(api, tokenStore)
        runBlocking { delay(100) }
        return repository
    }

    @Test
    fun login_onSuccess_savesTokenAndSetsCurrentUser() = runTest {
        coEvery { api.login(LoginRequestDto("ion@example.com", "hunter22")) } returns
            TokenResponseDto("jwt-token", "bearer")
        coEvery { api.getMe() } returns sampleUserDto()
        val repository = repository()

        val result = repository.login("ion@example.com", "hunter22")

        assertTrue(result.isSuccess)
        coVerify { tokenStore.saveToken("jwt-token") }
        assertEquals("u1", repository.currentUser.value?.id)
    }

    @Test
    fun login_onFailure_returnsFailureAndLeavesCurrentUserNull() = runTest {
        coEvery { api.login(any()) } throws RuntimeException("invalid credentials")
        val repository = repository()

        val result = repository.login("ion@example.com", "wrong")

        assertTrue(result.isFailure)
        assertNull(repository.currentUser.value)
    }

    @Test
    fun register_onSuccess_savesTokenAndSetsCurrentUser() = runTest {
        coEvery { api.register(RegisterRequestDto("Ion", "ion@example.com", "+37360000000", "hunter22")) } returns
            TokenResponseDto("jwt-token", "bearer")
        coEvery { api.getMe() } returns sampleUserDto()
        val repository = repository()

        val result = repository.register("Ion", "ion@example.com", "+37360000000", "hunter22")

        assertTrue(result.isSuccess)
        coVerify { tokenStore.saveToken("jwt-token") }
        assertEquals("ion@example.com", repository.currentUser.value?.email)
    }

    @Test
    fun logout_clearsTokenAndCurrentUser() = runTest {
        val repository = repository()

        repository.logout()

        coVerify { tokenStore.clearToken() }
        assertNull(repository.currentUser.value)
    }

    @Test
    fun updateProfile_onSuccess_updatesCurrentUser() = runTest {
        coEvery { api.updateProfile(ProfileUpdateRequestDto("New Name", "+37369999999")) } returns
            sampleUserDto().copy(name = "New Name", phone = "+37369999999")
        val repository = repository()

        val result = repository.updateProfile("New Name", "+37369999999")

        assertTrue(result.isSuccess)
        assertEquals("New Name", repository.currentUser.value?.name)
    }

    @Test
    fun deactivateAccount_onSuccess_clearsTokenAndCurrentUser() = runTest {
        coEvery { api.deactivateAccount() } returns Unit
        val repository = repository()

        val result = repository.deactivateAccount()

        assertTrue(result.isSuccess)
        coVerify { tokenStore.clearToken() }
        assertNull(repository.currentUser.value)
    }

    @Test
    fun deactivateAccount_onApiFailure_doesNotClearTokenLocally() = runTest {
        coEvery { api.deactivateAccount() } throws RuntimeException("network down")
        val repository = repository()

        val result = repository.deactivateAccount()

        assertTrue(result.isFailure)
        coVerify(exactly = 0) { tokenStore.clearToken() }
    }

    @Test
    fun sessionRestoration_withNoStoredToken_leavesCurrentUserNull() = runBlocking {
        val repository = repository(storedToken = null)

        delay(300)

        assertNull(repository.currentUser.value)
    }

    @Test
    fun sessionRestoration_withValidStoredToken_restoresCurrentUser() = runBlocking {
        coEvery { api.getMe() } returns sampleUserDto()

        val repository = repository(storedToken = "stored-jwt")

        delay(300)

        assertEquals("u1", repository.currentUser.value?.id)
    }

    @Test
    fun sessionRestoration_withExpiredStoredToken_clearsTokenAndLeavesCurrentUserNull() = runBlocking {
        coEvery { api.getMe() } throws RuntimeException("401 Unauthorized")

        val repository = repository(storedToken = "stale-jwt")

        delay(300)

        coVerify { tokenStore.clearToken() }
        assertNull(repository.currentUser.value)
    }
}
