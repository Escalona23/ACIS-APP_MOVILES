package com.example.acis.data.remote

import com.example.acis.config.AppConfig
import com.example.acis.data.Clima
import com.example.acis.data.DiaAgenda
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class OpenMeteoResponse(
    val current_weather: CurrentWeather? = null
)

data class CurrentWeather(
    val temperature: Double = 0.0,
    val windspeed: Double = 0.0,
    val weathercode: Int = 0
)

data class OpenMeteoDailyResponse(
    val daily: DailyForecast? = null
)

data class DailyForecast(
    val time: List<String> = emptyList(),
    val weathercode: List<Int> = emptyList(),
    val windspeed_10m_max: List<Double> = emptyList()
)

interface OpenMeteoApiService {
    @GET("v1/forecast")
    suspend fun obtenerClima(
        @Query("latitude") lat: Double = AppConfig.DEFAULT_LATITUDE,
        @Query("longitude") lon: Double = AppConfig.DEFAULT_LONGITUDE,
        @Query("current_weather") currentWeather: Boolean = true
    ): OpenMeteoResponse

    @GET("v1/forecast")
    suspend fun obtenerPronosticoSemanal(
        @Query("latitude") lat: Double = AppConfig.DEFAULT_LATITUDE,
        @Query("longitude") lon: Double = AppConfig.DEFAULT_LONGITUDE,
        @Query("daily") daily: String = "weathercode,windspeed_10m_max",
        @Query("timezone") timezone: String = "auto"
    ): OpenMeteoDailyResponse
}

object OpenMeteoClient {
    private val api: OpenMeteoApiService by lazy {
        Retrofit.Builder()
            .baseUrl("https://api.open-meteo.com/")
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(OpenMeteoApiService::class.java)
    }

    suspend fun consultarClimaActual(): Clima {
        return try {
            val resp = api.obtenerClima()
            val code = resp.current_weather?.weathercode ?: 0
            val wind = resp.current_weather?.windspeed ?: 0.0
            when {
                wind > 30.0 -> Clima.VIENTO_FUERTE
                code in listOf(51, 53, 55, 61, 63, 65, 80, 81, 82, 95, 96, 99) -> Clima.LLUVIA
                else -> Clima.DESPEJADO
            }
        } catch (e: Exception) {
            Clima.DESPEJADO
        }
    }

    suspend fun obtenerDiasHabilesReales(): List<DiaAgenda> {
        return try {
            val resp = api.obtenerPronosticoSemanal()
            val times = resp.daily?.time ?: emptyList()
            val codes = resp.daily?.weathercode ?: emptyList()
            val winds = resp.daily?.windspeed_10m_max ?: emptyList()

            val sdfInput = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            val sdfOutput = SimpleDateFormat("EEE dd/MM", Locale.getDefault())

            val lista = mutableListOf<DiaAgenda>()
            for (i in times.indices) {
                val dateStr = times[i]
                val date = sdfInput.parse(dateStr) ?: continue
                
                val cal = Calendar.getInstance().apply { time = date }
                val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
                if (dayOfWeek == Calendar.SATURDAY || dayOfWeek == Calendar.SUNDAY) {
                    continue
                }

                val etiquetaFormateada = sdfOutput.format(date).replaceFirstChar { it.uppercase() }
                val code = if (i < codes.size) codes[i] else 0
                val wind = if (i < winds.size) winds[i] else 0.0

                val clima = when {
                    wind > 30.0 -> Clima.VIENTO_FUERTE
                    code in listOf(51, 53, 55, 61, 63, 65, 80, 81, 82, 95, 96, 99) -> Clima.LLUVIA
                    else -> Clima.DESPEJADO
                }
                lista.add(DiaAgenda(etiquetaFormateada, clima))
                if (lista.size >= 5) break // 5 business days (a working week)
            }
            if (lista.isEmpty()) generarDiasFallback() else lista
        } catch (e: Exception) {
            generarDiasFallback()
        }
    }

    private fun generarDiasFallback(): List<DiaAgenda> {
        val cal = Calendar.getInstance()
        val sdf = SimpleDateFormat("EEE dd/MM", Locale.getDefault())
        val lista = mutableListOf<DiaAgenda>()
        while (lista.size < 5) {
            val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
            if (dayOfWeek != Calendar.SATURDAY && dayOfWeek != Calendar.SUNDAY) {
                val formatted = sdf.format(cal.time).replaceFirstChar { it.uppercase() }
                lista.add(DiaAgenda(formatted, Clima.DESPEJADO))
            }
            cal.add(Calendar.DATE, 1)
        }
        return lista
    }
}
