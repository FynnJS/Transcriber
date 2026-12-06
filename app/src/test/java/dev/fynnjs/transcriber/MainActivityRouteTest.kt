package dev.fynnjs.transcriber

import dev.fynnjs.transcriber.domain.model.ModelState
import dev.fynnjs.transcriber.domain.model.SpeechModel
import dev.fynnjs.transcriber.domain.repository.ModelRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MainActivityRouteTest {

    @Test
    fun startsOnOnboardingWithoutAnyModel() {
        assertEquals(Routes.ONBOARDING, initialRoute(FakeModelRepository(ready = emptySet())))
    }

    @Test
    fun startsOnHistoryWithTheDefaultModel() {
        assertEquals(Routes.HISTORY, initialRoute(FakeModelRepository(ready = setOf(SpeechModel.SMALL))))
    }

    @Test
    fun startsOnHistoryWhenOnlyADifferentModelIsReady() {
        assertEquals(Routes.HISTORY, initialRoute(FakeModelRepository(ready = setOf(SpeechModel.BASE))))
    }

    @Test
    fun notificationExplainerRunsBeforeAnyContent() {
        assertEquals(Routes.NOTIFICATIONS, startDestination(Routes.ONBOARDING, notificationsNeeded = true))
        assertEquals(Routes.NOTIFICATIONS, startDestination(Routes.HISTORY, notificationsNeeded = true))
    }

    @Test
    fun contentStartsDirectlyOnceNotificationsAreSettled() {
        assertEquals(Routes.HISTORY, startDestination(Routes.HISTORY, notificationsNeeded = false))
        assertEquals(Routes.ONBOARDING, startDestination(Routes.ONBOARDING, notificationsNeeded = false))
    }

    @Test
    fun notificationExplainerOnlyNeedsAnAnswerOnAndroid13AndNewer() {
        assertTrue(notificationOnboardingNeeded(sdkInt = 33, permissionGranted = false, alreadyShown = false))
        assertFalse(notificationOnboardingNeeded(sdkInt = 33, permissionGranted = true, alreadyShown = false))
        assertFalse(notificationOnboardingNeeded(sdkInt = 33, permissionGranted = false, alreadyShown = true))
        assertFalse(notificationOnboardingNeeded(sdkInt = 32, permissionGranted = false, alreadyShown = false))
    }

    private class FakeModelRepository(private val ready: Set<SpeechModel>) : ModelRepository {

        private val modelStates = MutableStateFlow(
            SpeechModel.entries.associateWith { model ->
                if (model in ready) ModelState.Ready(File(model.fileName)) else ModelState.NotDownloaded
            },
        )

        override val states: StateFlow<Map<SpeechModel, ModelState>> = modelStates.asStateFlow()

        override fun state(model: SpeechModel): ModelState = modelStates.value.getValue(model)

        override fun isReady(model: SpeechModel): Boolean = model in ready

        override fun modelFile(model: SpeechModel): File = File(model.fileName)

        override suspend fun refresh() = Unit

        override fun download(model: SpeechModel) = Unit

        override fun delete(model: SpeechModel) = Unit
    }
}
