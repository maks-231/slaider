package md.slaider.app.ui.auth

import app.cash.turbine.test
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import md.slaider.app.data.auth.AuthRepository
import md.slaider.app.data.cart.CartRepository
import md.slaider.app.testutil.MainDispatcherRule
import md.slaider.app.ui.strings.UiError
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.junit.Rule
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class RegisterViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val authRepository = mockk<AuthRepository>()
    private val cartRepository = mockk<CartRepository>(relaxed = true)

    private fun viewModel() = RegisterViewModel(authRepository, cartRepository)

    private fun conflict(body: String): HttpException {
        val responseBody = body.toResponseBody("application/json".toMediaType())
        return HttpException(Response.error<Any>(409, responseBody))
    }

    private fun fillValidForm(viewModel: RegisterViewModel) {
        viewModel.onNameChange("Ion")
        viewModel.onEmailChange("ion@example.com")
        viewModel.onPhoneChange("+37360000000")
        viewModel.onPasswordChange("hunter22")
        viewModel.onConfirmPasswordChange("hunter22")
        viewModel.onAgreedToTermsChange(true)
    }

    @Test
    fun canSubmit_requiresAllFieldsPasswordsMatchingAndAgreement() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = viewModel()
        viewModel.canSubmit.test {
            assertFalse(awaitItem())
            fillValidForm(viewModel)
            assertTrue(awaitItem())
        }
    }

    @Test
    fun canSubmit_isFalseWhenPasswordsDoNotMatch() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = viewModel()
        fillValidForm(viewModel)
        viewModel.canSubmit.test {
            assertTrue(awaitItem())
            viewModel.onConfirmPasswordChange("different")
            assertFalse(awaitItem())
        }
    }

    @Test
    fun canSubmit_isFalseWhenNotAgreedToTerms() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = viewModel()
        fillValidForm(viewModel)
        viewModel.canSubmit.test {
            assertTrue(awaitItem())
            viewModel.onAgreedToTermsChange(false)
            assertFalse(awaitItem())
        }
    }

    @Test
    fun passwordMismatch_isFalseWhileConfirmFieldIsEmpty() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = viewModel()
        viewModel.onPasswordChange("hunter22")

        viewModel.passwordMismatch.test {
            assertFalse(awaitItem())
        }
    }

    @Test
    fun passwordMismatch_becomesTrueOnceConfirmDiffersFromPassword() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = viewModel()
        viewModel.onPasswordChange("hunter22")

        viewModel.passwordMismatch.test {
            assertFalse(awaitItem())
            viewModel.onConfirmPasswordChange("different")
            assertTrue(awaitItem())
        }
    }

    @Test
    fun passwordMismatch_isFalseWhenConfirmMatchesPassword() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = viewModel()
        viewModel.onPasswordChange("hunter22")

        viewModel.passwordMismatch.test {
            assertFalse(awaitItem())
            viewModel.onConfirmPasswordChange("hunter22")
            expectNoEvents()
        }
    }

    @Test
    fun register_onSuccess_emitsRegisterSucceeded() = runTest(mainDispatcherRule.dispatcher) {
        coEvery { authRepository.register(any(), any(), any(), any()) } returns Result.success(Unit)
        val viewModel = viewModel()

        viewModel.registerSucceeded.test {
            viewModel.register()
            advanceUntilIdle()
            awaitItem()
        }
    }

    @Test
    fun register_on409WithPhoneInBody_setsPhoneTakenErrorAndConflictField() = runTest(mainDispatcherRule.dispatcher) {
        coEvery { authRepository.register(any(), any(), any(), any()) } returns
            Result.failure(conflict("""{"detail":"Phone already registered"}"""))
        val viewModel = viewModel()

        viewModel.register()
        advanceUntilIdle()

        assertEquals(UiError.PHONE_TAKEN, viewModel.errorMessage.value)
        assertEquals(RegisterConflictField.PHONE, viewModel.conflictField.value)
    }

    @Test
    fun register_on409WithEmailInBody_setsEmailTakenErrorAndConflictField() = runTest(mainDispatcherRule.dispatcher) {
        coEvery { authRepository.register(any(), any(), any(), any()) } returns
            Result.failure(conflict("""{"detail":"Email already registered"}"""))
        val viewModel = viewModel()

        viewModel.register()
        advanceUntilIdle()

        assertEquals(UiError.EMAIL_TAKEN, viewModel.errorMessage.value)
        assertEquals(RegisterConflictField.EMAIL, viewModel.conflictField.value)
    }

    @Test
    fun register_on409WithUnrecognizedBody_setsGenericConflictErrorWithNoField() = runTest(mainDispatcherRule.dispatcher) {
        coEvery { authRepository.register(any(), any(), any(), any()) } returns
            Result.failure(conflict("""{"detail":"Something else"}"""))
        val viewModel = viewModel()

        viewModel.register()
        advanceUntilIdle()

        assertEquals(UiError.EMAIL_OR_PHONE_TAKEN, viewModel.errorMessage.value)
        assertNull(viewModel.conflictField.value)
    }

    @Test
    fun register_onNon409Failure_setsGenericRegisterFailedError() = runTest(mainDispatcherRule.dispatcher) {
        coEvery { authRepository.register(any(), any(), any(), any()) } returns
            Result.failure(RuntimeException("network down"))
        val viewModel = viewModel()

        viewModel.register()
        advanceUntilIdle()

        assertEquals(UiError.REGISTER_FAILED, viewModel.errorMessage.value)
        assertNull(viewModel.conflictField.value)
    }

    @Test
    fun onEmailChange_clearsPreviousConflictField() = runTest(mainDispatcherRule.dispatcher) {
        coEvery { authRepository.register(any(), any(), any(), any()) } returns
            Result.failure(conflict("""{"detail":"Email already registered"}"""))
        val viewModel = viewModel()
        viewModel.register()
        advanceUntilIdle()
        assertEquals(RegisterConflictField.EMAIL, viewModel.conflictField.value)

        viewModel.onEmailChange("other@example.com")

        assertNull(viewModel.conflictField.value)
        assertNull(viewModel.errorMessage.value)
    }
}
