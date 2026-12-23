package com.example

import com.example.auto.AutoDashboardScreen
import com.example.auto.voice.AutoVoiceCommand
import com.example.auto.voice.AutoVoiceCommandParser
import com.example.data.radio.RadioStation
import com.example.data.tv.TvChannel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoVoiceCommandParserTest {

    private val stations = listOf(
        RadioStation("r1", "Kral FM", "Ulusal", "TR", "Arabesk", "https://example.com/kral"),
        RadioStation("r2", "Süper FM", "Ulusal", "TR", "Pop", "https://example.com/super"),
        RadioStation("r3", "Power Türk", "Ulusal", "TR", "Pop", "https://example.com/powerturk")
    )

    private val tvChannels = listOf(
        TvChannel("t1", "Show TV", "Ulusal", "https://example.com/show.m3u8"),
        TvChannel("t2", "TRT Haber", "Haber", "https://example.com/trthaber.m3u8"),
        TvChannel("t3", "NTV", "Haber", "https://example.com/ntv.m3u8")
    )

    @Test
    fun matchesRadioStationsAndPhoneticTvNames() {
        val kral = AutoVoiceCommandParser.parse("Kral FM aç", stations, tvChannels)
        assertEquals(AutoVoiceCommand.PlayRadioStation(stations[0]), kral)

        val superFm = AutoVoiceCommandParser.parse("süper efem çal", stations, tvChannels)
        assertEquals(AutoVoiceCommand.PlayRadioStation(stations[1]), superFm)

        val showTv = AutoVoiceCommandParser.parse("Show TV aç", stations, tvChannels)
        assertEquals(AutoVoiceCommand.OpenTvChannel(tvChannels[0]), showTv)

        val phoneticShow = AutoVoiceCommandParser.parse("şov tv", stations, tvChannels)
        assertEquals(AutoVoiceCommand.OpenTvChannel(tvChannels[0]), phoneticShow)
    }

    @Test
    fun parsesYoutubeMusicAndYoutubeSearches() {
        val ytMusic = AutoVoiceCommandParser.parse("YouTube Müzik'ten Tarkan çal", stations, tvChannels)
        assertEquals(AutoVoiceCommand.SearchYouTubeMusic("tarkan"), ytMusic)

        val ytMusicBefore = AutoVoiceCommandParser.parse("Tarkan YouTube Müzik'ten çal", stations, tvChannels)
        assertEquals(AutoVoiceCommand.SearchYouTubeMusic("tarkan"), ytMusicBefore)

        val ytMusicDinle = AutoVoiceCommandParser.parse("youtube müzikten sezen aksu dinle", stations, tvChannels)
        assertEquals(AutoVoiceCommand.SearchYouTubeMusic("sezen aksu"), ytMusicDinle)

        val ytMusicOpen = AutoVoiceCommandParser.parse("youtube müzik aç", stations, tvChannels)
        assertEquals(AutoVoiceCommand.OpenYouTubeMusic, ytMusicOpen)

        val ytSearch = AutoVoiceCommandParser.parse("YouTube'da komik videolar aç", stations, tvChannels)
        assertEquals(AutoVoiceCommand.SearchYouTube("komik videolar"), ytSearch)
    }

    @Test
    fun parsesCockpitEmergencyAndMediaControls() {
        assertEquals(
            AutoVoiceCommand.OpenEmergency,
            AutoVoiceCommandParser.parse("acil durum", stations, tvChannels)
        )
        assertEquals(
            AutoVoiceCommand.OpenEmergency,
            AutoVoiceCommandParser.parse("112", stations, tvChannels)
        )
        assertEquals(
            AutoVoiceCommand.SetSpeedLimit(120),
            AutoVoiceCommandParser.parse("hız limiti 120 yap", stations, tvChannels)
        )
        assertEquals(
            AutoVoiceCommand.SetSpeedLimit(0),
            AutoVoiceCommandParser.parse("limit kapat", stations, tvChannels)
        )
        assertEquals(
            AutoVoiceCommand.StepRadio(1),
            AutoVoiceCommandParser.parse("sonraki radyo", stations, tvChannels)
        )
        assertEquals(
            AutoVoiceCommand.ToggleNightMode(true),
            AutoVoiceCommandParser.parse("gece modu aç", stations, tvChannels)
        )
        assertEquals(
            AutoVoiceCommand.StartTrip,
            AutoVoiceCommandParser.parse("sürüşü başlat", stations, tvChannels)
        )
        assertEquals(
            AutoVoiceCommand.OpenScreen(AutoDashboardScreen.TAB_WEATHER),
            AutoVoiceCommandParser.parse("hava durumu", stations, tvChannels)
        )
        assertEquals(
            AutoVoiceCommand.NavigateTo("kadikoy"),
            AutoVoiceCommandParser.parse("Kadıköy'e git", stations, tvChannels)
        )
        assertEquals(
            AutoVoiceCommand.NavigateTo("kadikoy"),
            AutoVoiceCommandParser.parse("Kadıköye git", stations, tvChannels)
        )
        assertEquals(
            AutoVoiceCommand.NavigateTo("sabiha gokcen"),
            AutoVoiceCommandParser.parse("Sabiha Gökçen'e rota çiz", stations, tvChannels)
        )
        assertEquals(
            AutoVoiceCommand.NavigateHome,
            AutoVoiceCommandParser.parse("eve git", stations, tvChannels)
        )
        assertEquals(
            AutoVoiceCommand.CancelNavigation,
            AutoVoiceCommandParser.parse("navigasyonu iptal et", stations, tvChannels)
        )
        assertEquals(
            AutoVoiceCommand.ToggleTrafficLayer(true),
            AutoVoiceCommandParser.parse("trafiği aç", stations, tvChannels)
        )
        assertEquals(
            AutoVoiceCommand.ToggleTrafficLayer(false),
            AutoVoiceCommandParser.parse("trafik kapat", stations, tvChannels)
        )
        val unknown = AutoVoiceCommandParser.parse("bugün pazartesi", stations, tvChannels)
        assertTrue(unknown is AutoVoiceCommand.Unknown)
    }
}
