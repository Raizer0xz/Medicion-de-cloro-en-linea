package com.example.medicindecloroenlnea

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.medicindecloroenlnea.navigation.AppRoutes
import com.example.medicindecloroenlnea.navigation.NavigationEvent
import com.example.medicindecloroenlnea.ui.viewmodels.MainViewModel
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainViewModelInstrumentedTest {
    @Test
    fun emiteRutaYOpcionesDeNavegacion() = runBlocking {
        val model = MainViewModel()
        val event = async(start = CoroutineStart.UNDISPATCHED) {
            withTimeout(10_000) { model.navigationEvents.first() }
        }
        model.navigateTo(AppRoutes.Puntos, AppRoutes.Login, inclusive = true, singleTop = true)
        assertEquals(NavigationEvent.NavigateTo(AppRoutes.Puntos, AppRoutes.Login, true, true), event.await())
    }

    @Test
    fun emiteRetrocesoYSubida() = runBlocking {
        val model = MainViewModel()
        val back = async(start = CoroutineStart.UNDISPATCHED) {
            withTimeout(10_000) { model.navigationEvents.first() }
        }
        model.navigateBack()
        assertEquals(NavigationEvent.PopBackStack, back.await())
        val up = async(start = CoroutineStart.UNDISPATCHED) {
            withTimeout(10_000) { model.navigationEvents.first() }
        }
        model.navigateUp()
        assertEquals(NavigationEvent.NavigateUp, up.await())
        assertEquals("detalle_page/42", AppRoutes.Detalle("42").buildRoute())
    }
}
