package md.slaider.app.ui.auth

import app.cash.turbine.test
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.mockk
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import md.slaider.app.data.auth.AuthRepository
import md.slaider.app.data.cart.CartItemEntity
import md.slaider.app.data.cart.CartRepository
import md.slaider.app.testutil.MainDispatcherRule
import md.slaider.app.ui.strings.UiError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LoginViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val authRepository = mockk<AuthRepository>()
    private val cartRepository = mockk<CartRepository>(relaxed = true)

    private fun viewModel() = LoginViewModel(authRepository, cartRepository)

    @Test
    fun canSubmit_isFalseUntilBothFieldsAreFilled() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = viewModel()

        // canSubmit is a WhileSubscribed-shared StateFlow — its upstream combine
        // only starts running once something actually collects it, so reading
        // .value without a live collector would just see the initial seed value
        // forever. turbine's test{} keeps a real collector attached throughout.
        viewModel.canSubmit.test {
            assertFalse(awaitItem())
            viewModel.onEmailChange("ion@example.com")
            // Still false, and combine()/stateIn() conflate equal consecutive
            // values just like any StateFlow — no new item to await here.
            expectNoEvents()
            viewModel.onPasswordChange("hunter22")
            assertTrue(awaitItem())
        }
    }

    @Test
    fun login_onSuccess_emitsLoginSucceededAndClearsError() = runTest(mainDispatcherRule.dispatcher) {
        coEvery { authRepository.login("ion@example.com", "hunter22") } returns Result.success(Unit)
        val viewModel = viewModel()
        viewModel.onEmailChange("ion@example.com")
        viewModel.onPasswordChange("hunter22")

        viewModel.loginSucceeded.test {
            viewModel.login()
            advanceUntilIdle()
            awaitItem()
        }
        assertNull(viewModel.errorMessage.value)
    }

    @Test
    fun login_onFailure_setsInvalidCredentialsError() = runTest(mainDispatcherRule.dispatcher) {
        coEvery { authRepository.login(any(), any()) } returns Result.failure(RuntimeException("401"))
        val viewModel = viewModel()
        viewModel.onEmailChange("ion@example.com")
        viewModel.onPasswordChange("wrong")

        viewModel.login()
        advanceUntilIdle()

        assertEquals(UiError.INVALID_CREDENTIALS, viewModel.errorMessage.value)
    }

    @Test
    fun login_snapshotsLocalCartBeforeCallingAuthRepositoryLogin() = runTest(mainDispatcherRule.dispatcher) {
        coEvery { authRepository.login(any(), any()) } returns Result.success(Unit)
        val viewModel = viewModel()

        viewModel.login()
        advanceUntilIdle()

        coVerifyOrder {
            cartRepository.snapshotLocalItems()
            authRepository.login(any(), any())
        }
    }

    @Test
    fun login_onSuccess_mergesSnapshottedCartIntoAccount() = runTest(mainDispatcherRule.dispatcher) {
        val snapshot = listOf(CartItemEntity("sku-1", 2))
        coEvery { cartRepository.snapshotLocalItems() } returns snapshot
        coEvery { authRepository.login(any(), any()) } returns Result.success(Unit)
        val viewModel = viewModel()

        viewModel.login()
        advanceUntilIdle()

        coVerify { cartRepository.mergeLocalIntoAccount(snapshot) }
    }

    @Test
    fun login_onFailure_doesNotMergeCart() = runTest(mainDispatcherRule.dispatcher) {
        coEvery { authRepository.login(any(), any()) } returns Result.failure(RuntimeException("401"))
        val viewModel = viewModel()

        viewModel.login()
        advanceUntilIdle()

        coVerify(exactly = 0) { cartRepository.mergeLocalIntoAccount(any()) }
    }

    @Test
    fun onEmailChange_clearsPreviousErrorMessage() = runTest(mainDispatcherRule.dispatcher) {
        coEvery { authRepository.login(any(), any()) } returns Result.failure(RuntimeException("401"))
        val viewModel = viewModel()
        viewModel.login()
        advanceUntilIdle()
        assertEquals(UiError.INVALID_CREDENTIALS, viewModel.errorMessage.value)

        viewModel.onEmailChange("new@example.com")

        assertNull(viewModel.errorMessage.value)
    }
}
