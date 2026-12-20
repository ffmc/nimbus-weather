package app.nimbus.domain

/** Colour scales for temperature, as (°C, ARGB) stops. */
enum class TempPalette(val label: String, val stops: List<Pair<Double, Long>>) {
    Current(
        "Current",
        listOf(-15.0 to 0xFF8E7CF0, -5.0 to 0xFF5A8DF0, 5.0 to 0xFF4FB6E8, 13.0 to 0xFF5DCBA5, 20.0 to 0xFFC9D157, 26.0 to 0xFFF5B240, 33.0 to 0xFFF2763C, 40.0 to 0xFFE0443A),
    ),
    Classic(
        "Classic",
        listOf(-15.0 to 0xFF6C8CFF, 0.0 to 0xFF4FA3F7, 10.0 to 0xFF4CC9B0, 18.0 to 0xFF8BD06A, 24.0 to 0xFFF4D03F, 31.0 to 0xFFF08A3C, 40.0 to 0xFFE04040),
    ),
    CoolToWarm(
        "Cool to warm",
        listOf(-15.0 to 0xFF5B7CF0, 0.0 to 0xFF7FB2F0, 12.0 to 0xFFBFD9EA, 20.0 to 0xFFF1E3BD, 28.0 to 0xFFF4B66A, 40.0 to 0xFFE8704A),
    ),
    Sunset(
        "Sunset",
        listOf(-15.0 to 0xFF5B4BD6, 0.0 to 0xFF8F5BD8, 10.0 to 0xFFD764B0, 18.0 to 0xFFF0738A, 26.0 to 0xFFF59A5B, 34.0 to 0xFFF7C24F, 40.0 to 0xFFFBE06A),
    ),
    Pastel(
        "Soft pastel",
        listOf(-15.0 to 0xFFA99BF0, 0.0 to 0xFF8FB4F2, 10.0 to 0xFF8DD3E0, 18.0 to 0xFFA8DDB5, 24.0 to 0xFFE6E08F, 30.0 to 0xFFF2C28A, 40.0 to 0xFFEE9A92),
    ),
    OceanToEmber(
        "Ocean to ember",
        listOf(-15.0 to 0xFF3B6FE0, 0.0 to 0xFF2FA4D9, 10.0 to 0xFF2FC4B2, 18.0 to 0xFF7BD88F, 24.0 to 0xFFE8D44D, 30.0 to 0xFFF29A3A, 36.0 to 0xFFE8553A, 40.0 to 0xFFB8302E),
    ),
}
