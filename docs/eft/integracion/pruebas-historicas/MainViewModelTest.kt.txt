package com.example.medicindecloroenlnea

import com.example.medicindecloroenlnea.navigation.AppRoutes
import com.example.medicindecloroenlnea.navigation.NavigationEvent
import com.example.medicindecloroenlnea.ui.viewmodels.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {
    @Test
    fun emiteEventosDeNavegacionEnOrdenYConSusOpciones() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val viewModel = MainViewModel()
            val events = mutableListOf<NavigationEvent>()
            val observer = launch(dispatcher) { viewModel.navigationEvents.take(4).toList(events) }

            viewModel.navigateTo(AppRoutes.Perfil)
            viewModel.navigateTo(AppRoutes.Puntos, AppRoutes.Login, inclusive = true, singleTop = true)
            viewModel.navigateBack()
            viewModel.navigateUp()
            observer.join()

            assertEquals(
                listOf(
                    NavigationEvent.NavigateTo(AppRoutes.Perfil),
                    NavigationEvent.NavigateTo(AppRoutes.Puntos, AppRoutes.Login, true, true),
                    NavigationEvent.PopBackStack,
                    NavigationEvent.NavigateUp
                ),
                events
            )
        } finally {
            Dispatchers.resetMain()
        }
    }
}
