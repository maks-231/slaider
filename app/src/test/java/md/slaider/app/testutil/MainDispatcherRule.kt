package md.slaider.app.testutil

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import kotlinx.coroutines.Dispatchers

// UnconfinedTestDispatcher, not StandardTestDispatcher: this dispatcher is set
// independently of whatever scheduler runTest{} creates for the test body, so
// a StandardTestDispatcher here would queue viewModelScope.launch{} work on a
// *different* scheduler than the one advanceUntilIdle() in the test body
// drives — the launched coroutine would simply never run. Unconfined runs
// launched coroutines eagerly/inline up to their first real suspension point
// instead, sidestepping that scheduler-identity mismatch entirely.
@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(
    val dispatcher: TestDispatcher = UnconfinedTestDispatcher(),
) : TestWatcher() {
    override fun starting(description: Description) {
        Dispatchers.setMain(dispatcher)
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}
