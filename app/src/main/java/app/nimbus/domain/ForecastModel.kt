package app.nimbus.domain

/** Which weather model Open-Meteo uses for the forecast, chosen in Settings. */
enum class ForecastModel(val label: String, val detail: String, val apiId: String?) {
    Best("Best match", "Open-Meteo picks the best model for your location", null),
    Ecmwf("ECMWF", "European centre, global, 10 days", "ecmwf_ifs025"),
    Gfs("NOAA GFS", "US global model, 10 days", "gfs_seamless"),
    Icon("DWD ICON", "German weather service, Europe focus, about 7 days", "icon_seamless"),
    MeteoFrance("Météo-France", "France and Europe, about 4 days, no rain chance", "meteofrance_seamless"),
    Ukmo("UK Met Office", "UK and Europe, about 7 days", "ukmo_seamless"),
    Gem("Canada GEM", "Environment Canada, global, 10 days", "gem_seamless"),
}
