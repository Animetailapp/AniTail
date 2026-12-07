package com.anitail.desktop.storage

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import com.anitail.desktop.security.DesktopSecureStore
import com.anitail.desktop.security.DesktopPaths
import com.anitail.desktop.security.SecureSecretsStore
import com.anitail.desktop.security.SensitiveKeys
import com.anitail.desktop.ui.screen.library.AlbumFilter
import com.anitail.desktop.ui.screen.library.AlbumSortType
import com.anitail.desktop.ui.screen.library.ArtistFilter
import com.anitail.desktop.ui.screen.library.ArtistSortType
import com.anitail.desktop.ui.screen.library.GridItemSize
import com.anitail.desktop.ui.screen.library.LibraryFilter
import com.anitail.desktop.ui.screen.library.LibraryViewType
import com.anitail.desktop.ui.screen.library.MixSortType
import com.anitail.desktop.ui.screen.library.PlaylistSortType
import com.anitail.desktop.ui.screen.library.SongFilter
import com.anitail.desktop.ui.screen.library.SongSortType
import com.anitail.desktop.i18n.SYSTEM_DEFAULT
import com.anitail.innertube.utils.sanitizeCookieString

/**
 * Desktop preferences storage system.
 * Provides persistent settings storage using JSON file.
 * Mirrors Android's DataStore/SharedPreferences functionality.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DesktopPreferences private constructor(
    private val filePath: Path = defaultPreferencesPath(),
    private val secureStore: SecureSecretsStore = DesktopSecureStore.instance,
) {
    private val saveScope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    private val saveLock = Any()
    private var saveJob: Job? = null
    private var sensitiveValuesLoaded = false
    private val dirtySensitiveKeys = mutableSetOf<String>()
    // === Appearance Settings ===
    private val _darkMode = MutableStateFlow(DarkModePreference.AUTO)
    val darkMode: StateFlow<DarkModePreference> = _darkMode.asStateFlow()

    private val _pureBlack = MutableStateFlow(false)
    val pureBlack: StateFlow<Boolean> = _pureBlack.asStateFlow()

    private val _dynamicColor = MutableStateFlow(true)
    val dynamicColor: StateFlow<Boolean> = _dynamicColor.asStateFlow()

    private val _playerBackgroundStyle = MutableStateFlow(PlayerBackgroundStyle.DEFAULT)
    val playerBackgroundStyle: StateFlow<PlayerBackgroundStyle> = _playerBackgroundStyle.asStateFlow()

    private val _playerButtonsStyle = MutableStateFlow(PlayerButtonsStyle.DEFAULT)
    val playerButtonsStyle: StateFlow<PlayerButtonsStyle> = _playerButtonsStyle.asStateFlow()

    private val _sliderStyle = MutableStateFlow(SliderStyle.DEFAULT)
    val sliderStyle: StateFlow<SliderStyle> = _sliderStyle.asStateFlow()

    private val _densityScale = MutableStateFlow(1.0f)
    val densityScale: StateFlow<Float> = _densityScale.asStateFlow()

    private val _customDensityValue = MutableStateFlow(0.85f)
    val customDensityValue: StateFlow<Float> = _customDensityValue.asStateFlow()

    private val _defaultOpenTab = MutableStateFlow(NavigationTabPreference.HOME)
    val defaultOpenTab: StateFlow<NavigationTabPreference> = _defaultOpenTab.asStateFlow()

    private val _defaultLibChip = MutableStateFlow(LibraryFilter.LIBRARY)
    val defaultLibChip: StateFlow<LibraryFilter> = _defaultLibChip.asStateFlow()

    private val _slimNavBar = MutableStateFlow(false)
    val slimNavBar: StateFlow<Boolean> = _slimNavBar.asStateFlow()

    private val _swipeToSong = MutableStateFlow(false)
    val swipeToSong: StateFlow<Boolean> = _swipeToSong.asStateFlow()

    private val _swipeThumbnail = MutableStateFlow(true)
    val swipeThumbnail: StateFlow<Boolean> = _swipeThumbnail.asStateFlow()

    private val _swipeSensitivity = MutableStateFlow(0.73f)
    val swipeSensitivity: StateFlow<Float> = _swipeSensitivity.asStateFlow()

    private val _lyricsTextPosition = MutableStateFlow(LyricsPositionPreference.CENTER)
    val lyricsTextPosition: StateFlow<LyricsPositionPreference> = _lyricsTextPosition.asStateFlow()

    private val _lyricsClick = MutableStateFlow(true)
    val lyricsClick: StateFlow<Boolean> = _lyricsClick.asStateFlow()

    private val _lyricsScroll = MutableStateFlow(true)
    val lyricsScroll: StateFlow<Boolean> = _lyricsScroll.asStateFlow()

    private val _lyricsFontSize = MutableStateFlow(20f)
    val lyricsFontSize: StateFlow<Float> = _lyricsFontSize.asStateFlow()

    private val _lyricsCustomFontPath = MutableStateFlow("")
    val lyricsCustomFontPath: StateFlow<String> = _lyricsCustomFontPath.asStateFlow()

    private val _lyricsSmoothScroll = MutableStateFlow(true)
    val lyricsSmoothScroll: StateFlow<Boolean> = _lyricsSmoothScroll.asStateFlow()

    private val _lyricsAnimationStyle = MutableStateFlow(LyricsAnimationStylePreference.APPLE)
    val lyricsAnimationStyle: StateFlow<LyricsAnimationStylePreference> = _lyricsAnimationStyle.asStateFlow()

    // === Player Settings ===
    private val _audioQuality = MutableStateFlow(AudioQuality.AUTO)
    val audioQuality: StateFlow<AudioQuality> = _audioQuality.asStateFlow()

    private val _normalizeAudio = MutableStateFlow(true)
    val normalizeAudio: StateFlow<Boolean> = _normalizeAudio.asStateFlow()

    private val _skipSilence = MutableStateFlow(false)
    val skipSilence: StateFlow<Boolean> = _skipSilence.asStateFlow()

    private val _crossfadeDuration = MutableStateFlow(0) // in seconds, 0 = disabled
    val crossfadeDuration: StateFlow<Int> = _crossfadeDuration.asStateFlow()

    private val _historyDuration = MutableStateFlow(30f) // seconds
    val historyDuration: StateFlow<Float> = _historyDuration.asStateFlow()

    private val _persistentQueue = MutableStateFlow(true)
    val persistentQueue: StateFlow<Boolean> = _persistentQueue.asStateFlow()

    private val _audioOffload = MutableStateFlow(false)
    val audioOffload: StateFlow<Boolean> = _audioOffload.asStateFlow()

    private val _autoLoadMore = MutableStateFlow(true)
    val autoLoadMore: StateFlow<Boolean> = _autoLoadMore.asStateFlow()

    private val _similarContentEnabled = MutableStateFlow(true)
    val similarContentEnabled: StateFlow<Boolean> = _similarContentEnabled.asStateFlow()

    private val _autoSkipNextOnError = MutableStateFlow(false)
    val autoSkipNextOnError: StateFlow<Boolean> = _autoSkipNextOnError.asStateFlow()

    private val _stopMusicOnTaskClear = MutableStateFlow(false)
    val stopMusicOnTaskClear: StateFlow<Boolean> = _stopMusicOnTaskClear.asStateFlow()

    private val _autoDownloadOnLike = MutableStateFlow(false)
    val autoDownloadOnLike: StateFlow<Boolean> = _autoDownloadOnLike.asStateFlow()

    private val _autoDownloadLyrics = MutableStateFlow(false)
    val autoDownloadLyrics: StateFlow<Boolean> = _autoDownloadLyrics.asStateFlow()

    private val _enableCast = MutableStateFlow(false)
    val enableCast: StateFlow<Boolean> = _enableCast.asStateFlow()

    private val _notificationButtonType = MutableStateFlow(NotificationButtonTypePreference.CLOSE)
    val notificationButtonType: StateFlow<NotificationButtonTypePreference> = _notificationButtonType.asStateFlow()

    private val _autoStartRadio = MutableStateFlow(true)
    val autoStartRadio: StateFlow<Boolean> = _autoStartRadio.asStateFlow()

    private val _queueEditLocked = MutableStateFlow(true)
    val queueEditLocked: StateFlow<Boolean> = _queueEditLocked.asStateFlow()

    // === Content Settings ===
    private val _contentLanguage = MutableStateFlow("es")
    val contentLanguage: StateFlow<String> = _contentLanguage.asStateFlow()

    private val _contentCountry = MutableStateFlow("ES")
    val contentCountry: StateFlow<String> = _contentCountry.asStateFlow()

    private val _appLanguage = MutableStateFlow(SYSTEM_DEFAULT)
    val appLanguage: StateFlow<String> = _appLanguage.asStateFlow()

    private val _hideExplicit = MutableStateFlow(false)
    val hideExplicit: StateFlow<Boolean> = _hideExplicit.asStateFlow()

    private val _quickPicks = MutableStateFlow(QuickPicks.QUICK_PICKS)
    val quickPicks: StateFlow<QuickPicks> = _quickPicks.asStateFlow()

    private val _topLength = MutableStateFlow("50")
    val topLength: StateFlow<String> = _topLength.asStateFlow()

    private val _proxyEnabled = MutableStateFlow(false)
    val proxyEnabled: StateFlow<Boolean> = _proxyEnabled.asStateFlow()

    private val _proxyType = MutableStateFlow(ProxyTypePreference.HTTP)
    val proxyType: StateFlow<ProxyTypePreference> = _proxyType.asStateFlow()

    private val _proxyUrl = MutableStateFlow("host:port")
    val proxyUrl: StateFlow<String> = _proxyUrl.asStateFlow()

    private val _proxyUsername = MutableStateFlow("")
    val proxyUsername: StateFlow<String> = _proxyUsername.asStateFlow()

    private val _proxyPassword = MutableStateFlow("")
    val proxyPassword: StateFlow<String> = _proxyPassword.asStateFlow()

    private val _enableBetterLyrics = MutableStateFlow(true)
    val enableBetterLyrics: StateFlow<Boolean> = _enableBetterLyrics.asStateFlow()

    private val _enableSimpMusic = MutableStateFlow(true)
    val enableSimpMusic: StateFlow<Boolean> = _enableSimpMusic.asStateFlow()

    private val _enableLrcLib = MutableStateFlow(true)
    val enableLrcLib: StateFlow<Boolean> = _enableLrcLib.asStateFlow()

    private val _enableKuGou = MutableStateFlow(true)
    val enableKuGou: StateFlow<Boolean> = _enableKuGou.asStateFlow()

    private val _preferredLyricsProvider = MutableStateFlow(PreferredLyricsProvider.BETTER_LYRICS)
    val preferredLyricsProvider: StateFlow<PreferredLyricsProvider> = _preferredLyricsProvider.asStateFlow()

    private val _lyricsGlowEffect = MutableStateFlow(false)
    val lyricsGlowEffect: StateFlow<Boolean> = _lyricsGlowEffect.asStateFlow()

    private val _lyricsRomanizeJapanese = MutableStateFlow(true)
    val lyricsRomanizeJapanese: StateFlow<Boolean> = _lyricsRomanizeJapanese.asStateFlow()

    private val _lyricsRomanizeKorean = MutableStateFlow(true)
    val lyricsRomanizeKorean: StateFlow<Boolean> = _lyricsRomanizeKorean.asStateFlow()

    private val _lyricsRomanizeRussian = MutableStateFlow(true)
    val lyricsRomanizeRussian: StateFlow<Boolean> = _lyricsRomanizeRussian.asStateFlow()

    private val _lyricsRomanizeUkrainian = MutableStateFlow(true)
    val lyricsRomanizeUkrainian: StateFlow<Boolean> = _lyricsRomanizeUkrainian.asStateFlow()

    private val _lyricsRomanizeSerbian = MutableStateFlow(true)
    val lyricsRomanizeSerbian: StateFlow<Boolean> = _lyricsRomanizeSerbian.asStateFlow()

    private val _lyricsRomanizeBulgarian = MutableStateFlow(true)
    val lyricsRomanizeBulgarian: StateFlow<Boolean> = _lyricsRomanizeBulgarian.asStateFlow()

    private val _lyricsRomanizeBelarusian = MutableStateFlow(true)
    val lyricsRomanizeBelarusian: StateFlow<Boolean> = _lyricsRomanizeBelarusian.asStateFlow()

    private val _lyricsRomanizeKyrgyz = MutableStateFlow(true)
    val lyricsRomanizeKyrgyz: StateFlow<Boolean> = _lyricsRomanizeKyrgyz.asStateFlow()

    private val _lyricsRomanizeCyrillicByLine = MutableStateFlow(false)
    val lyricsRomanizeCyrillicByLine: StateFlow<Boolean> = _lyricsRomanizeCyrillicByLine.asStateFlow()

    // === Library Settings ===
    private val _libraryFilter = MutableStateFlow(LibraryFilter.LIBRARY)
    val libraryFilter: StateFlow<LibraryFilter> = _libraryFilter.asStateFlow()

    private val _mixViewType = MutableStateFlow(LibraryViewType.GRID)
    val mixViewType: StateFlow<LibraryViewType> = _mixViewType.asStateFlow()

    private val _playlistViewType = MutableStateFlow(LibraryViewType.GRID)
    val playlistViewType: StateFlow<LibraryViewType> = _playlistViewType.asStateFlow()

    private val _albumViewType = MutableStateFlow(LibraryViewType.GRID)
    val albumViewType: StateFlow<LibraryViewType> = _albumViewType.asStateFlow()

    private val _artistViewType = MutableStateFlow(LibraryViewType.GRID)
    val artistViewType: StateFlow<LibraryViewType> = _artistViewType.asStateFlow()

    private val _gridItemSize = MutableStateFlow(GridItemSize.BIG)
    val gridItemSize: StateFlow<GridItemSize> = _gridItemSize.asStateFlow()

    private val _mixSortType = MutableStateFlow(MixSortType.CREATE_DATE)
    val mixSortType: StateFlow<MixSortType> = _mixSortType.asStateFlow()

    private val _mixSortDescending = MutableStateFlow(true)
    val mixSortDescending: StateFlow<Boolean> = _mixSortDescending.asStateFlow()

    private val _playlistSortType = MutableStateFlow(PlaylistSortType.CREATE_DATE)
    val playlistSortType: StateFlow<PlaylistSortType> = _playlistSortType.asStateFlow()

    private val _playlistSortDescending = MutableStateFlow(true)
    val playlistSortDescending: StateFlow<Boolean> = _playlistSortDescending.asStateFlow()

    private val _albumSortType = MutableStateFlow(AlbumSortType.CREATE_DATE)
    val albumSortType: StateFlow<AlbumSortType> = _albumSortType.asStateFlow()

    private val _albumSortDescending = MutableStateFlow(true)
    val albumSortDescending: StateFlow<Boolean> = _albumSortDescending.asStateFlow()

    private val _artistSortType = MutableStateFlow(ArtistSortType.CREATE_DATE)
    val artistSortType: StateFlow<ArtistSortType> = _artistSortType.asStateFlow()

    private val _artistSortDescending = MutableStateFlow(true)
    val artistSortDescending: StateFlow<Boolean> = _artistSortDescending.asStateFlow()

    private val _songSortType = MutableStateFlow(SongSortType.CREATE_DATE)
    val songSortType: StateFlow<SongSortType> = _songSortType.asStateFlow()

    private val _songSortDescending = MutableStateFlow(true)
    val songSortDescending: StateFlow<Boolean> = _songSortDescending.asStateFlow()

    private val _songFilter = MutableStateFlow(SongFilter.LIKED)
    val songFilter: StateFlow<SongFilter> = _songFilter.asStateFlow()

    private val _albumFilter = MutableStateFlow(AlbumFilter.LIKED)
    val albumFilter: StateFlow<AlbumFilter> = _albumFilter.asStateFlow()

    private val _artistFilter = MutableStateFlow(ArtistFilter.LIBRARY)
    val artistFilter: StateFlow<ArtistFilter> = _artistFilter.asStateFlow()

    private val _showLikedPlaylist = MutableStateFlow(true)
    val showLikedPlaylist: StateFlow<Boolean> = _showLikedPlaylist.asStateFlow()

    private val _showDownloadedPlaylist = MutableStateFlow(true)
    val showDownloadedPlaylist: StateFlow<Boolean> = _showDownloadedPlaylist.asStateFlow()

    private val _showTopPlaylist = MutableStateFlow(true)
    val showTopPlaylist: StateFlow<Boolean> = _showTopPlaylist.asStateFlow()

    private val _showCachedPlaylist = MutableStateFlow(true)
    val showCachedPlaylist: StateFlow<Boolean> = _showCachedPlaylist.asStateFlow()

    // === Account Settings ===
    private val _useLoginForBrowse = MutableStateFlow(true)
    val useLoginForBrowse: StateFlow<Boolean> = _useLoginForBrowse.asStateFlow()

    private val _ytmSync = MutableStateFlow(true)
    val ytmSync: StateFlow<Boolean> = _ytmSync.asStateFlow()

    private val _discordToken = MutableStateFlow("")
    val discordToken: StateFlow<String> = _discordToken.asStateFlow()

    private val _discordRefreshToken = MutableStateFlow("")
    val discordRefreshToken: StateFlow<String> = _discordRefreshToken.asStateFlow()

    private val _discordTokenExpiryEpochMillis = MutableStateFlow(0L)
    val discordTokenExpiryEpochMillis: StateFlow<Long> = _discordTokenExpiryEpochMillis.asStateFlow()

    private val _discordName = MutableStateFlow("")
    val discordName: StateFlow<String> = _discordName.asStateFlow()

    private val _discordUsername = MutableStateFlow("")
    val discordUsername: StateFlow<String> = _discordUsername.asStateFlow()

    private val _discordAvatarUrl = MutableStateFlow("")
    val discordAvatarUrl: StateFlow<String> = _discordAvatarUrl.asStateFlow()

    private val _discordInfoDismissed = MutableStateFlow(false)
    val discordInfoDismissed: StateFlow<Boolean> = _discordInfoDismissed.asStateFlow()

    private val _enableDiscordRPC = MutableStateFlow(true)
    val enableDiscordRPC: StateFlow<Boolean> = _enableDiscordRPC.asStateFlow()

    private val _discordLastSyncEpochMillis = MutableStateFlow(0L)
    val discordLastSyncEpochMillis: StateFlow<Long> = _discordLastSyncEpochMillis.asStateFlow()

    private val _discordLastErrorMessage = MutableStateFlow("")
    val discordLastErrorMessage: StateFlow<String> = _discordLastErrorMessage.asStateFlow()

    private val _discordAdvancedMode = MutableStateFlow(false)
    val discordAdvancedMode: StateFlow<Boolean> = _discordAdvancedMode.asStateFlow()

    private val _discordUserStatus = MutableStateFlow("online")
    val discordUserStatus: StateFlow<String> = _discordUserStatus.asStateFlow()

    private val _discordActivityType = MutableStateFlow(2)
    val discordActivityType: StateFlow<Int> = _discordActivityType.asStateFlow()

    private val _discordActivityName = MutableStateFlow("")
    val discordActivityName: StateFlow<String> = _discordActivityName.asStateFlow()

    private val _discordDetailsTemplate = MutableStateFlow("{song.name}")
    val discordDetailsTemplate: StateFlow<String> = _discordDetailsTemplate.asStateFlow()

    private val _discordStateTemplate = MutableStateFlow("{artist.name}")
    val discordStateTemplate: StateFlow<String> = _discordStateTemplate.asStateFlow()

    private val _discordButton1Enabled = MutableStateFlow(true)
    val discordButton1Enabled: StateFlow<Boolean> = _discordButton1Enabled.asStateFlow()

    private val _discordButton1Label = MutableStateFlow("Listen on YouTube Music")
    val discordButton1Label: StateFlow<String> = _discordButton1Label.asStateFlow()

    private val _discordButton1Url = MutableStateFlow("https://music.youtube.com/watch?v={song.id}")
    val discordButton1Url: StateFlow<String> = _discordButton1Url.asStateFlow()

    private val _discordButton2Enabled = MutableStateFlow(true)
    val discordButton2Enabled: StateFlow<Boolean> = _discordButton2Enabled.asStateFlow()

    private val _discordButton2Label = MutableStateFlow("Join our discord")
    val discordButton2Label: StateFlow<String> = _discordButton2Label.asStateFlow()

    private val _discordButton2Url = MutableStateFlow("https://discord.gg/H8x3yNbc67")
    val discordButton2Url: StateFlow<String> = _discordButton2Url.asStateFlow()

    private val _spotifyAccessToken = MutableStateFlow("")
    val spotifyAccessToken: StateFlow<String> = _spotifyAccessToken.asStateFlow()

    private val _spotifyRefreshToken = MutableStateFlow("")
    val spotifyRefreshToken: StateFlow<String> = _spotifyRefreshToken.asStateFlow()

    private val _spotifyUserName = MutableStateFlow("")
    val spotifyUserName: StateFlow<String> = _spotifyUserName.asStateFlow()

    private val _spotifyTokenExpiryEpochMillis = MutableStateFlow(0L)
    val spotifyTokenExpiryEpochMillis: StateFlow<Long> = _spotifyTokenExpiryEpochMillis.asStateFlow()

    private val _preferredAvatarSource = MutableStateFlow(AvatarSourcePreference.YOUTUBE)
    val preferredAvatarSource: StateFlow<AvatarSourcePreference> = _preferredAvatarSource.asStateFlow()

    private val _lastFmEnabled = MutableStateFlow(false)
    val lastFmEnabled: StateFlow<Boolean> = _lastFmEnabled.asStateFlow()

    private val _lastFmUsername = MutableStateFlow("")
    val lastFmUsername: StateFlow<String> = _lastFmUsername.asStateFlow()

    private val _lastFmSessionKey = MutableStateFlow("")
    val lastFmSessionKey: StateFlow<String> = _lastFmSessionKey.asStateFlow()

    private val _lastFmScrobbleEnabled = MutableStateFlow(true)
    val lastFmScrobbleEnabled: StateFlow<Boolean> = _lastFmScrobbleEnabled.asStateFlow()

    private val _lastFmLoveTracks = MutableStateFlow(false)
    val lastFmLoveTracks: StateFlow<Boolean> = _lastFmLoveTracks.asStateFlow()

    private val _lastFmShowAvatar = MutableStateFlow(false)
    val lastFmShowAvatar: StateFlow<Boolean> = _lastFmShowAvatar.asStateFlow()

    // === Privacy Settings ===
    private val _pauseListenHistory = MutableStateFlow(false)
    val pauseListenHistory: StateFlow<Boolean> = _pauseListenHistory.asStateFlow()

    private val _pauseSearchHistory = MutableStateFlow(false)
    val pauseSearchHistory: StateFlow<Boolean> = _pauseSearchHistory.asStateFlow()

    private val _disableScreenshot = MutableStateFlow(false)
    val disableScreenshot: StateFlow<Boolean> = _disableScreenshot.asStateFlow()

    // === Storage Settings ===
    private val _maxImageCacheSizeMB = MutableStateFlow(512)
    val maxImageCacheSizeMB: StateFlow<Int> = _maxImageCacheSizeMB.asStateFlow()

    private val _maxSongCacheSizeMB = MutableStateFlow(1024)
    val maxSongCacheSizeMB: StateFlow<Int> = _maxSongCacheSizeMB.asStateFlow()

    private val _maxDownloadSizeMB = MutableStateFlow(-1)
    val maxDownloadSizeMB: StateFlow<Int> = _maxDownloadSizeMB.asStateFlow()

    private val _downloadAsMp3 = MutableStateFlow(true)
    val downloadAsMp3: StateFlow<Boolean> = _downloadAsMp3.asStateFlow()

    // === Backup Settings ===
    private val _enableBackupUpload = MutableStateFlow(true)
    val enableBackupUpload: StateFlow<Boolean> = _enableBackupUpload.asStateFlow()

    private val _autoBackupEnabled = MutableStateFlow(false)
    val autoBackupEnabled: StateFlow<Boolean> = _autoBackupEnabled.asStateFlow()

    private val _autoBackupFrequencyHours = MutableStateFlow(BackupFrequency.DAILY.hours)
    val autoBackupFrequencyHours: StateFlow<Int> = _autoBackupFrequencyHours.asStateFlow()

    private val _autoBackupKeepCount = MutableStateFlow(5)
    val autoBackupKeepCount: StateFlow<Int> = _autoBackupKeepCount.asStateFlow()

    private val _autoBackupUseCustomLocation = MutableStateFlow(false)
    val autoBackupUseCustomLocation: StateFlow<Boolean> = _autoBackupUseCustomLocation.asStateFlow()

    private val _autoBackupCustomLocation = MutableStateFlow("")
    val autoBackupCustomLocation: StateFlow<String> = _autoBackupCustomLocation.asStateFlow()

    // === Update Settings ===
    private val _autoUpdateEnabled = MutableStateFlow(true)
    val autoUpdateEnabled: StateFlow<Boolean> = _autoUpdateEnabled.asStateFlow()

    private val _autoUpdateCheckFrequency = MutableStateFlow(UpdateCheckFrequency.DAILY)
    val autoUpdateCheckFrequency: StateFlow<UpdateCheckFrequency> = _autoUpdateCheckFrequency.asStateFlow()

    private val _lastUpdateCheckTimeMs = MutableStateFlow(-1L)
    val lastUpdateCheckTimeMs: StateFlow<Long> = _lastUpdateCheckTimeMs.asStateFlow()

    private val _latestVersionName = MutableStateFlow("")
    val latestVersionName: StateFlow<String> = _latestVersionName.asStateFlow()

    private val _latestVersionDownloadUrl = MutableStateFlow("")
    val latestVersionDownloadUrl: StateFlow<String> = _latestVersionDownloadUrl.asStateFlow()

    private val _latestVersionReleaseNotes = MutableStateFlow("")
    val latestVersionReleaseNotes: StateFlow<String> = _latestVersionReleaseNotes.asStateFlow()

    private val _latestVersionReleasePageUrl = MutableStateFlow("")
    val latestVersionReleasePageUrl: StateFlow<String> = _latestVersionReleasePageUrl.asStateFlow()

    // === Lyrics Settings ===
    private val _showLyrics = MutableStateFlow(true)
    val showLyrics: StateFlow<Boolean> = _showLyrics.asStateFlow()

    private val _romanizeLyrics = MutableStateFlow(false)
    val romanizeLyrics: StateFlow<Boolean> = _romanizeLyrics.asStateFlow()

    private val _youtubeCookie = MutableStateFlow<String?>(null)
    val youtubeCookie: StateFlow<String?> = _youtubeCookie.asStateFlow()

    @Volatile
    private var migratedSensitiveValues = false

    // === Setters ===

    private fun <T> updatePref(flow: MutableStateFlow<T>, value: T) {
        if (flow.value == value) return
        flow.value = value
        scheduleSave()
    }

    fun setDarkMode(value: DarkModePreference) = updatePref(_darkMode, value)

    fun setPureBlack(value: Boolean) = updatePref(_pureBlack, value)

    fun setDynamicColor(value: Boolean) = updatePref(_dynamicColor, value)

    fun setPlayerBackgroundStyle(value: PlayerBackgroundStyle) = updatePref(_playerBackgroundStyle, value)

    fun setPlayerButtonsStyle(value: PlayerButtonsStyle) = updatePref(_playerButtonsStyle, value)

    fun setSliderStyle(value: SliderStyle) = updatePref(_sliderStyle, value)

    fun setDensityScale(value: Float) = updatePref(_densityScale, value.coerceIn(0.5f, 1.2f))

    fun setCustomDensityValue(value: Float) = updatePref(_customDensityValue, value.coerceIn(0.5f, 1.2f))

    fun setDefaultOpenTab(value: NavigationTabPreference) = updatePref(_defaultOpenTab, value)

    fun setDefaultLibChip(value: LibraryFilter) = updatePref(_defaultLibChip, value)

    fun setSlimNavBar(value: Boolean) = updatePref(_slimNavBar, value)

    fun setSwipeToSong(value: Boolean) = updatePref(_swipeToSong, value)

    fun setSwipeThumbnail(value: Boolean) = updatePref(_swipeThumbnail, value)

    fun setSwipeSensitivity(value: Float) = updatePref(_swipeSensitivity, value.coerceIn(0f, 1f))

    fun setLyricsTextPosition(value: LyricsPositionPreference) = updatePref(_lyricsTextPosition, value)

    fun setLyricsClick(value: Boolean) = updatePref(_lyricsClick, value)

    fun setLyricsScroll(value: Boolean) = updatePref(_lyricsScroll, value)

    fun setLyricsFontSize(value: Float) = updatePref(_lyricsFontSize, value.coerceIn(12f, 36f))

    fun setLyricsCustomFontPath(value: String) = updatePref(_lyricsCustomFontPath, value)

    fun setLyricsSmoothScroll(value: Boolean) = updatePref(_lyricsSmoothScroll, value)

    fun setLyricsAnimationStyle(value: LyricsAnimationStylePreference) = updatePref(_lyricsAnimationStyle, value)

    fun setAudioQuality(value: AudioQuality) = updatePref(_audioQuality, value)

    fun setNormalizeAudio(value: Boolean) = updatePref(_normalizeAudio, value)

    fun setSkipSilence(value: Boolean) = updatePref(_skipSilence, value)

    fun setCrossfadeDuration(value: Int) = updatePref(_crossfadeDuration, value.coerceIn(0, 12))

    fun setHistoryDuration(value: Float) = updatePref(_historyDuration, value.coerceIn(0f, 120f))

    fun setPersistentQueue(value: Boolean) = updatePref(_persistentQueue, value)

    fun setAudioOffload(value: Boolean) = updatePref(_audioOffload, value)

    fun setAutoLoadMore(value: Boolean) = updatePref(_autoLoadMore, value)

    fun setSimilarContentEnabled(value: Boolean) = updatePref(_similarContentEnabled, value)

    fun setAutoSkipNextOnError(value: Boolean) = updatePref(_autoSkipNextOnError, value)

    fun setStopMusicOnTaskClear(value: Boolean) = updatePref(_stopMusicOnTaskClear, value)

    fun setAutoDownloadOnLike(value: Boolean) = updatePref(_autoDownloadOnLike, value)

    fun setAutoDownloadLyrics(value: Boolean) = updatePref(_autoDownloadLyrics, value)

    fun setEnableCast(value: Boolean) = updatePref(_enableCast, value)

    fun setNotificationButtonType(value: NotificationButtonTypePreference) = updatePref(_notificationButtonType, value)

    fun setAutoStartRadio(value: Boolean) = updatePref(_autoStartRadio, value)

    fun setQueueEditLocked(value: Boolean) = updatePref(_queueEditLocked, value)

    fun setContentLanguage(value: String) = updatePref(_contentLanguage, value)

    fun setContentCountry(value: String) = updatePref(_contentCountry, value)

    fun setAppLanguage(value: String) = updatePref(_appLanguage, value)

    fun setHideExplicit(value: Boolean) = updatePref(_hideExplicit, value)

    fun setQuickPicks(value: QuickPicks) = updatePref(_quickPicks, value)

    fun setTopLength(value: String) = updatePref(_topLength, value)

    fun setProxyEnabled(value: Boolean) = updatePref(_proxyEnabled, value)

    fun setProxyType(value: ProxyTypePreference) = updatePref(_proxyType, value)

    fun setProxyUrl(value: String) = updatePref(_proxyUrl, value)

    fun setProxyUsername(value: String) = updatePref(_proxyUsername, value)

    fun setProxyPassword(value: String) {
        if (_proxyPassword.value == value) return
        _proxyPassword.value = value
        persistSensitiveValueAsync(SensitiveKeys.PROXY_PASSWORD) { _proxyPassword.value }
        scheduleSave()
    }

    fun setEnableBetterLyrics(value: Boolean) = updatePref(_enableBetterLyrics, value)

    fun setEnableSimpMusic(value: Boolean) = updatePref(_enableSimpMusic, value)

    fun setEnableLrcLib(value: Boolean) = updatePref(_enableLrcLib, value)

    fun setEnableKuGou(value: Boolean) = updatePref(_enableKuGou, value)

    fun setPreferredLyricsProvider(value: PreferredLyricsProvider) = updatePref(_preferredLyricsProvider, value)

    fun setLyricsGlowEffect(value: Boolean) = updatePref(_lyricsGlowEffect, value)

    fun setLyricsRomanizeJapanese(value: Boolean) = updatePref(_lyricsRomanizeJapanese, value)

    fun setLyricsRomanizeKorean(value: Boolean) = updatePref(_lyricsRomanizeKorean, value)

    fun setLyricsRomanizeRussian(value: Boolean) = updatePref(_lyricsRomanizeRussian, value)

    fun setLyricsRomanizeUkrainian(value: Boolean) = updatePref(_lyricsRomanizeUkrainian, value)

    fun setLyricsRomanizeSerbian(value: Boolean) = updatePref(_lyricsRomanizeSerbian, value)

    fun setLyricsRomanizeBulgarian(value: Boolean) = updatePref(_lyricsRomanizeBulgarian, value)

    fun setLyricsRomanizeBelarusian(value: Boolean) = updatePref(_lyricsRomanizeBelarusian, value)

    fun setLyricsRomanizeKyrgyz(value: Boolean) = updatePref(_lyricsRomanizeKyrgyz, value)

    fun setLyricsRomanizeCyrillicByLine(value: Boolean) = updatePref(_lyricsRomanizeCyrillicByLine, value)

    fun setLibraryFilter(value: LibraryFilter) = updatePref(_libraryFilter, value)

    fun setMixViewType(value: LibraryViewType) = updatePref(_mixViewType, value)

    fun setPlaylistViewType(value: LibraryViewType) = updatePref(_playlistViewType, value)

    fun setAlbumViewType(value: LibraryViewType) = updatePref(_albumViewType, value)

    fun setArtistViewType(value: LibraryViewType) = updatePref(_artistViewType, value)

    fun setGridItemSize(value: GridItemSize) = updatePref(_gridItemSize, value)

    fun setMixSortType(value: MixSortType) = updatePref(_mixSortType, value)

    fun setMixSortDescending(value: Boolean) = updatePref(_mixSortDescending, value)

    fun setPlaylistSortType(value: PlaylistSortType) = updatePref(_playlistSortType, value)

    fun setPlaylistSortDescending(value: Boolean) = updatePref(_playlistSortDescending, value)

    fun setAlbumSortType(value: AlbumSortType) = updatePref(_albumSortType, value)

    fun setAlbumSortDescending(value: Boolean) = updatePref(_albumSortDescending, value)

    fun setArtistSortType(value: ArtistSortType) = updatePref(_artistSortType, value)

    fun setArtistSortDescending(value: Boolean) = updatePref(_artistSortDescending, value)

    fun setSongSortType(value: SongSortType) = updatePref(_songSortType, value)

    fun setSongSortDescending(value: Boolean) = updatePref(_songSortDescending, value)

    fun setSongFilter(value: SongFilter) = updatePref(_songFilter, value)

    fun setAlbumFilter(value: AlbumFilter) = updatePref(_albumFilter, value)

    fun setArtistFilter(value: ArtistFilter) = updatePref(_artistFilter, value)

    fun setShowLikedPlaylist(value: Boolean) = updatePref(_showLikedPlaylist, value)

    fun setShowDownloadedPlaylist(value: Boolean) = updatePref(_showDownloadedPlaylist, value)

    fun setShowTopPlaylist(value: Boolean) = updatePref(_showTopPlaylist, value)

    fun setShowCachedPlaylist(value: Boolean) = updatePref(_showCachedPlaylist, value)

    fun setUseLoginForBrowse(value: Boolean) = updatePref(_useLoginForBrowse, value)

    fun setYtmSync(value: Boolean) = updatePref(_ytmSync, value)

    fun setDiscordToken(value: String) {
        if (_discordToken.value == value) return
        _discordToken.value = value
        persistSensitiveValueAsync(SensitiveKeys.DISCORD_TOKEN) { _discordToken.value }
        scheduleSave()
    }

    fun setDiscordRefreshToken(value: String) {
        if (_discordRefreshToken.value == value) return
        _discordRefreshToken.value = value
        persistSensitiveValueAsync(SensitiveKeys.DISCORD_REFRESH_TOKEN) { _discordRefreshToken.value }
        scheduleSave()
    }

    fun setDiscordTokenExpiryEpochMillis(value: Long) = updatePref(_discordTokenExpiryEpochMillis, value)

    fun clearDiscordSession() {
        setDiscordToken("")
        setDiscordRefreshToken("")
        setDiscordTokenExpiryEpochMillis(0L)
        setDiscordName("")
        setDiscordUsername("")
        setDiscordAvatarUrl("")
    }

    fun setDiscordName(value: String) = updatePref(_discordName, value)

    fun setDiscordUsername(value: String) = updatePref(_discordUsername, value)

    fun setDiscordAvatarUrl(value: String) = updatePref(_discordAvatarUrl, value)

    fun setPreferredAvatarSource(value: AvatarSourcePreference) = updatePref(_preferredAvatarSource, value)

    fun setDiscordInfoDismissed(value: Boolean) = updatePref(_discordInfoDismissed, value)

    fun setDiscordAdvancedMode(value: Boolean) = updatePref(_discordAdvancedMode, value)

    fun setDiscordUserStatus(value: String) = updatePref(_discordUserStatus, value)

    fun setDiscordActivityType(value: Int) = updatePref(_discordActivityType, value)

    fun setDiscordActivityName(value: String) = updatePref(_discordActivityName, value)

    fun setDiscordDetailsTemplate(value: String) = updatePref(_discordDetailsTemplate, value)

    fun setDiscordStateTemplate(value: String) = updatePref(_discordStateTemplate, value)

    fun setDiscordButton1Enabled(value: Boolean) = updatePref(_discordButton1Enabled, value)

    fun setDiscordButton1Label(value: String) = updatePref(_discordButton1Label, value)

    fun setDiscordButton1Url(value: String) = updatePref(_discordButton1Url, value)

    fun setDiscordButton2Enabled(value: Boolean) = updatePref(_discordButton2Enabled, value)

    fun setDiscordButton2Label(value: String) = updatePref(_discordButton2Label, value)

    fun setDiscordButton2Url(value: String) = updatePref(_discordButton2Url, value)

    fun setEnableDiscordRPC(value: Boolean) = updatePref(_enableDiscordRPC, value)

    fun setDiscordLastSyncEpochMillis(value: Long) = updatePref(_discordLastSyncEpochMillis, value)

    fun setDiscordLastErrorMessage(value: String) = updatePref(_discordLastErrorMessage, value)

    fun setSpotifyAccessToken(value: String) {
        if (_spotifyAccessToken.value == value) return
        _spotifyAccessToken.value = value
        persistSensitiveValueAsync(SensitiveKeys.SPOTIFY_ACCESS_TOKEN) { _spotifyAccessToken.value }
        scheduleSave()
    }

    fun setSpotifyRefreshToken(value: String) {
        if (_spotifyRefreshToken.value == value) return
        _spotifyRefreshToken.value = value
        persistSensitiveValueAsync(SensitiveKeys.SPOTIFY_REFRESH_TOKEN) { _spotifyRefreshToken.value }
        scheduleSave()
    }

    fun setSpotifyUserName(value: String) = updatePref(_spotifyUserName, value)

    fun setSpotifyTokenExpiryEpochMillis(value: Long) = updatePref(_spotifyTokenExpiryEpochMillis, value)

    fun setLastFmEnabled(value: Boolean) = updatePref(_lastFmEnabled, value)

    fun setLastFmUsername(value: String) = updatePref(_lastFmUsername, value)

    fun setLastFmSessionKey(value: String) {
        if (_lastFmSessionKey.value == value) return
        _lastFmSessionKey.value = value
        persistSensitiveValueAsync(SensitiveKeys.LASTFM_SESSION_KEY) { _lastFmSessionKey.value }
        scheduleSave()
    }

    fun setLastFmScrobbleEnabled(value: Boolean) = updatePref(_lastFmScrobbleEnabled, value)

    fun setLastFmLoveTracks(value: Boolean) = updatePref(_lastFmLoveTracks, value)

    fun setLastFmShowAvatar(value: Boolean) = updatePref(_lastFmShowAvatar, value)

    fun setPauseListenHistory(value: Boolean) = updatePref(_pauseListenHistory, value)

    fun setPauseSearchHistory(value: Boolean) = updatePref(_pauseSearchHistory, value)

    fun setDisableScreenshot(value: Boolean) = updatePref(_disableScreenshot, value)

    fun setMaxImageCacheSizeMB(value: Int) = updatePref(_maxImageCacheSizeMB, value.coerceIn(128, 8192))

    fun setMaxSongCacheSizeMB(value: Int) =
        updatePref(_maxSongCacheSizeMB, if (value == -1) -1 else value.coerceIn(128, 8192))

    fun setMaxDownloadSizeMB(value: Int) =
        updatePref(_maxDownloadSizeMB, if (value == -1) -1 else value.coerceIn(128, 8192))

    fun setDownloadAsMp3(value: Boolean) = updatePref(_downloadAsMp3, value)

    fun setEnableBackupUpload(value: Boolean) = updatePref(_enableBackupUpload, value)

    fun setAutoBackupEnabled(value: Boolean) = updatePref(_autoBackupEnabled, value)

    fun setAutoBackupFrequencyHours(value: Int) =
        updatePref(_autoBackupFrequencyHours, BackupFrequency.fromHours(value).hours)

    fun setAutoBackupKeepCount(value: Int) = updatePref(_autoBackupKeepCount, value.coerceIn(1, 20))

    fun setAutoBackupUseCustomLocation(value: Boolean) = updatePref(_autoBackupUseCustomLocation, value)

    fun setAutoBackupCustomLocation(value: String) = updatePref(_autoBackupCustomLocation, value.trim())

    fun setAutoUpdateEnabled(value: Boolean) = updatePref(_autoUpdateEnabled, value)

    fun setAutoUpdateCheckFrequency(value: UpdateCheckFrequency) = updatePref(_autoUpdateCheckFrequency, value)

    fun setUpdateLastCheckTime(value: Long) = updatePref(_lastUpdateCheckTimeMs, value.coerceAtLeast(-1L))

    fun setLatestUpdateInfo(
        versionName: String,
        downloadUrl: String,
        releaseNotes: String = "",
        releasePageUrl: String = "",
    ) {
        val trimmedVersion = versionName.trim()
        val trimmedUrl = downloadUrl.trim()
        val trimmedPage = releasePageUrl.trim()
        if (_latestVersionName.value == trimmedVersion &&
            _latestVersionDownloadUrl.value == trimmedUrl &&
            _latestVersionReleaseNotes.value == releaseNotes &&
            _latestVersionReleasePageUrl.value == trimmedPage
        ) {
            return
        }
        _latestVersionName.value = trimmedVersion
        _latestVersionDownloadUrl.value = trimmedUrl
        _latestVersionReleaseNotes.value = releaseNotes
        _latestVersionReleasePageUrl.value = trimmedPage
        scheduleSave()
    }

    fun updateLatestReleaseCheck(
        checkTimeMs: Long,
        versionName: String?,
        downloadUrl: String?,
        releaseNotes: String? = null,
        releasePageUrl: String? = null,
    ) {
        val clampedTime = checkTimeMs.coerceAtLeast(-1L)
        val trimmedVersion = versionName.orEmpty().trim()
        val trimmedUrl = downloadUrl.orEmpty().trim()
        val safeNotes = releaseNotes.orEmpty()
        val trimmedPage = releasePageUrl.orEmpty().trim()
        if (_lastUpdateCheckTimeMs.value == clampedTime &&
            _latestVersionName.value == trimmedVersion &&
            _latestVersionDownloadUrl.value == trimmedUrl &&
            _latestVersionReleaseNotes.value == safeNotes &&
            _latestVersionReleasePageUrl.value == trimmedPage
        ) {
            return
        }
        _lastUpdateCheckTimeMs.value = clampedTime
        _latestVersionName.value = trimmedVersion
        _latestVersionDownloadUrl.value = trimmedUrl
        _latestVersionReleaseNotes.value = safeNotes
        _latestVersionReleasePageUrl.value = trimmedPage
        scheduleSave()
    }

    fun setShowLyrics(value: Boolean) = updatePref(_showLyrics, value)

    fun setRomanizeLyrics(value: Boolean) = updatePref(_romanizeLyrics, value)

    fun setYoutubeCookie(value: String?) {
        val sanitized = sanitizeCookieString(value)
        if (_youtubeCookie.value == sanitized) return
        _youtubeCookie.value = sanitized
        persistSensitiveValueAsync(SensitiveKeys.YOUTUBE_COOKIE) { _youtubeCookie.value }
        scheduleSave()
    }

    fun clearSensitiveData() {
        _proxyPassword.value = ""
        _discordToken.value = ""
        _discordRefreshToken.value = ""
        _discordTokenExpiryEpochMillis.value = 0L
        _spotifyAccessToken.value = ""
        _spotifyRefreshToken.value = ""
        _spotifyTokenExpiryEpochMillis.value = 0L
        _lastFmSessionKey.value = ""
        _youtubeCookie.value = null

        synchronized(saveLock) {
            dirtySensitiveKeys.clear()
            sensitiveValuesLoaded = true
        }
        clearSensitiveStoreEntries()
        flush()
    }

    fun resetToDefaults(clearSensitive: Boolean = false) {
        if (clearSensitive) {
            clearSensitiveData()
        }
        runCatching {
            ensureParent()
            Files.writeString(filePath, "{}", StandardCharsets.UTF_8)
        }
        load()
        flush()
    }

    // === Persistence ===

    fun load() {
        migratedSensitiveValues = false
        val json = runCatching {
            if (Files.exists(filePath)) {
                val raw = Files.readString(filePath, StandardCharsets.UTF_8)
                if (raw.isBlank()) JSONObject() else JSONObject(raw)
            } else {
                JSONObject()
            }
        }.onFailure { err ->
            println("[DesktopPreferences] Failed to read preferences file: ${err.message}")
        }.getOrElse {
            JSONObject()
        }

        val sensitiveLoadedOk = runCatching {
            _proxyPassword.value = readSensitiveValue(
                json = json,
                legacyJsonKey = "proxyPassword",
                secureKey = SensitiveKeys.PROXY_PASSWORD,
            )
            _discordToken.value = readSensitiveValue(
                json = json,
                legacyJsonKey = "discordToken",
                secureKey = SensitiveKeys.DISCORD_TOKEN,
            )
            _discordRefreshToken.value = readSensitiveValue(
                json = json,
                legacyJsonKey = "discordRefreshToken",
                secureKey = SensitiveKeys.DISCORD_REFRESH_TOKEN,
            )
            _spotifyAccessToken.value = readSensitiveValue(
                json = json,
                legacyJsonKey = "spotify_access_token",
                secureKey = SensitiveKeys.SPOTIFY_ACCESS_TOKEN,
            )
            _spotifyRefreshToken.value = readSensitiveValue(
                json = json,
                legacyJsonKey = "spotify_refresh_token",
                secureKey = SensitiveKeys.SPOTIFY_REFRESH_TOKEN,
            )
            _lastFmSessionKey.value = readSensitiveValue(
                json = json,
                legacyJsonKey = "lastFmSessionKey",
                secureKey = SensitiveKeys.LASTFM_SESSION_KEY,
            )
            val rawYoutubeCookie = readNullableSensitiveValue(
                json = json,
                legacyJsonKey = "youtubeCookie",
                secureKey = SensitiveKeys.YOUTUBE_COOKIE,
            )
            val cleanYoutubeCookie = sanitizeCookieString(rawYoutubeCookie)
            _youtubeCookie.value = cleanYoutubeCookie
            if (rawYoutubeCookie != null && rawYoutubeCookie != cleanYoutubeCookie) {
                persistSensitiveValue(SensitiveKeys.YOUTUBE_COOKIE, cleanYoutubeCookie)
            }
        }.onFailure { err ->
            println("[DesktopPreferences] Failed to load sensitive values: ${err.message}")
        }.isSuccess

        synchronized(saveLock) {
            sensitiveValuesLoaded = sensitiveLoadedOk
            if (sensitiveLoadedOk) {
                dirtySensitiveKeys.clear()
            }
        }

        runCatching {

            _darkMode.value = DarkModePreference.fromString(json.optString("darkMode", "auto"))
            _pureBlack.value = json.optBoolean("pureBlack", false)
            _dynamicColor.value = json.optBoolean("dynamicColor", true)
            _playerBackgroundStyle.value = PlayerBackgroundStyle.fromString(
                json.optString("playerBackgroundStyle", "default")
            )
            _playerButtonsStyle.value = PlayerButtonsStyle.fromString(
                json.optString("playerButtonsStyle", "default")
            )
            _sliderStyle.value = SliderStyle.fromString(json.optString("sliderStyle", "default"))
            _densityScale.value = json.optDouble("density_scale_factor", 1.0).toFloat().coerceIn(0.5f, 1.2f)
            _customDensityValue.value = json.optDouble("custom_density_scale_value", 0.85).toFloat().coerceIn(0.5f, 1.2f)
            _defaultOpenTab.value = NavigationTabPreference.fromString(json.optString("defaultOpenTab", "home"))
            _defaultLibChip.value = json.optString("chipSortType", "library")
                .let { value -> runCatching { LibraryFilter.valueOf(value.uppercase()) }.getOrDefault(LibraryFilter.LIBRARY) }
            _slimNavBar.value = json.optBoolean("slimNavBar", false)
            _swipeToSong.value = json.optBoolean("SwipeToSong", false)
            _swipeThumbnail.value = json.optBoolean("swipeThumbnail", true)
            _swipeSensitivity.value = json.optDouble("swipeSensitivity", 0.73).toFloat().coerceIn(0f, 1f)
            _lyricsTextPosition.value = LyricsPositionPreference.fromString(
                json.optString("lyricsTextPosition", "center")
            )
            _lyricsClick.value = json.optBoolean("lyricsClick", true)
            _lyricsScroll.value = json.optBoolean("lyricsScrollKey", json.optBoolean("lyricsScroll", true))
            _lyricsFontSize.value = json.optDouble("lyricsFontSize", 20.0).toFloat().coerceIn(12f, 36f)
            _lyricsCustomFontPath.value =
                json.optString("lyricsCustomFontPath", "").takeIf { it != "null" } ?: ""
            _lyricsSmoothScroll.value = json.optBoolean("lyricsSmoothScroll", true)
            _lyricsAnimationStyle.value = LyricsAnimationStylePreference.fromString(
                json.optString("lyricsAnimationStyle", "apple")
            )

            _audioQuality.value = AudioQuality.fromString(json.optString("audioQuality", "auto"))
            _normalizeAudio.value = json.optBoolean("normalizeAudio", true)
            _skipSilence.value = json.optBoolean("skipSilence", false)
            _crossfadeDuration.value = json.optInt("crossfadeDuration", 0)
            _historyDuration.value = json.optDouble("historyDuration", 30.0).toFloat()
            _persistentQueue.value = json.optBoolean("persistentQueue", true)
            _audioOffload.value = json.optBoolean("audioOffload", false)
            _autoLoadMore.value = json.optBoolean("autoLoadMore", true)
            _similarContentEnabled.value = json.optBoolean("similarContent", true)
            _autoSkipNextOnError.value = json.optBoolean("autoSkipNextOnError", false)
            _stopMusicOnTaskClear.value = json.optBoolean("stopMusicOnTaskClear", false)
            _autoDownloadOnLike.value = json.optBoolean("autoDownloadOnLike", false)
            _autoDownloadLyrics.value = json.optBoolean("autoDownloadLyrics", false)
            _enableCast.value = json.optBoolean("enableCast", false)
            _notificationButtonType.value = NotificationButtonTypePreference.fromString(
                json.optString("notificationButtonType", "close")
            )
            _autoStartRadio.value = json.optBoolean("autoStartRadio", true)
            _queueEditLocked.value = json.optBoolean("queueEditLocked", true)

            _contentLanguage.value = json.optString("contentLanguage", "es")
            _contentCountry.value = json.optString("contentCountry", "ES")
            _appLanguage.value = json.optString("appLanguage", SYSTEM_DEFAULT)
            _hideExplicit.value = json.optBoolean("hideExplicit", false)
            _quickPicks.value = QuickPicks.fromString(json.optString("quickPicks", "quick_picks"))
            _topLength.value = json.optString("topSize", "50")
            _proxyEnabled.value = json.optBoolean("proxyEnabled", false)
            _proxyType.value = ProxyTypePreference.fromString(json.optString("proxyType", "http"))
            _proxyUrl.value = json.optString("proxyUrl", "host:port")
            _proxyUsername.value = json.optString("proxyUsername", "")
            _enableBetterLyrics.value = json.optBoolean("enableBetterLyrics", true)
            _enableSimpMusic.value = json.optBoolean("enableSimpMusic", true)
            _enableLrcLib.value = json.optBoolean("enableLrclib", true)
            _enableKuGou.value = json.optBoolean("enableKugou", true)
            _preferredLyricsProvider.value = PreferredLyricsProvider.fromString(
                json.optString("lyricsProvider", "better_lyrics")
            )
            _lyricsGlowEffect.value = json.optBoolean("lyricsGlowEffect", false)
            _lyricsRomanizeJapanese.value = json.optBoolean("lyricsRomanizeJapanese", true)
            _lyricsRomanizeKorean.value = json.optBoolean("lyricsRomanizeKorean", true)
            _lyricsRomanizeRussian.value = json.optBoolean("lyricsRomanizeRussian", true)
            _lyricsRomanizeUkrainian.value = json.optBoolean("lyricsRomanizeUkrainian", true)
            _lyricsRomanizeSerbian.value = json.optBoolean("lyricsRomanizeSerbian", true)
            _lyricsRomanizeBulgarian.value = json.optBoolean("lyricsRomanizeBulgarian", true)
            _lyricsRomanizeBelarusian.value = json.optBoolean("lyricsRomanizeBelarusian", true)
            _lyricsRomanizeKyrgyz.value = json.optBoolean("lyricsRomanizeKyrgyz", true)
            _lyricsRomanizeCyrillicByLine.value = json.optBoolean("lyricsRomanizeCyrillicByLine", false)
            _useLoginForBrowse.value = json.optBoolean("useLoginForBrowse", true)
            _ytmSync.value = json.optBoolean("ytmSync", true)
            _discordTokenExpiryEpochMillis.value = json.optLong("discordTokenExpiryEpochMillis", 0L)
            _discordName.value = json.optString("discordName", "")
            _discordUsername.value = json.optString("discordUsername", "")
            _discordAvatarUrl.value =
                json.optString("discordAvatarUrl", "").takeIf { it != "null" } ?: ""
            _discordInfoDismissed.value = json.optBoolean("discordInfoDismissed", false)
            _enableDiscordRPC.value = json.optBoolean("discordRPCEnable", true)
            _discordAdvancedMode.value = json.optBoolean("discordAdvancedMode", false)
            _discordUserStatus.value = json.optString("discordUserStatus", "online").ifBlank { "online" }
            _discordActivityType.value = json.optInt("discordActivityType", 2)
            _discordActivityName.value = json.optString("discordActivityName", "")
            _discordDetailsTemplate.value = json.optString("discordDetailsTemplate", "{song.name}")
            _discordStateTemplate.value = json.optString("discordStateTemplate", "{artist.name}")
            _discordButton1Enabled.value = json.optBoolean("discordButton1Enabled", true)
            _discordButton1Label.value = json.optString("discordButton1Label", "Listen on YouTube Music")
            _discordButton1Url.value = json.optString("discordButton1Url", "https://music.youtube.com/watch?v={song.id}")
            _discordButton2Enabled.value = json.optBoolean("discordButton2Enabled", true)
            _discordButton2Label.value = json.optString("discordButton2Label", "Join our discord")
            _discordButton2Url.value = json.optString("discordButton2Url", "https://discord.gg/H8x3yNbc67")
            _discordLastSyncEpochMillis.value = json.optLong("discordLastSyncEpochMillis", 0L)
            _discordLastErrorMessage.value =
                json.optString("discordLastErrorMessage", "").takeIf { it != "null" } ?: ""
            _spotifyUserName.value = json.optString("spotifyUserName", "")
            _spotifyTokenExpiryEpochMillis.value = json.optLong("spotifyTokenExpiryEpochMillis", 0L)
            _preferredAvatarSource.value = AvatarSourcePreference.fromString(
                json.optString("preferredAvatarSource", "youtube")
            )
            _lastFmEnabled.value = json.optBoolean("lastFmEnabled", false)
            _lastFmUsername.value = json.optString("lastFmUsername", "").takeIf { it != "null" } ?: ""
            _lastFmScrobbleEnabled.value = json.optBoolean("lastFmScrobbleEnabled", true)
            _lastFmLoveTracks.value = json.optBoolean("lastFmLoveTracks", false)
            _lastFmShowAvatar.value = json.optBoolean("lastFmShowAvatar", false)

            _libraryFilter.value = json.optString("libraryFilter", "library")
                .let { value -> runCatching { LibraryFilter.valueOf(value.uppercase()) }.getOrDefault(LibraryFilter.LIBRARY) }
            _mixViewType.value = json.optString("mixViewType", "grid")
                .let { value -> runCatching { LibraryViewType.valueOf(value.uppercase()) }.getOrDefault(LibraryViewType.GRID) }
            _playlistViewType.value = json.optString("playlistViewType", "grid")
                .let { value -> runCatching { LibraryViewType.valueOf(value.uppercase()) }.getOrDefault(LibraryViewType.GRID) }
            _albumViewType.value = json.optString("albumViewType", "grid")
                .let { value -> runCatching { LibraryViewType.valueOf(value.uppercase()) }.getOrDefault(LibraryViewType.GRID) }
            _artistViewType.value = json.optString("artistViewType", "grid")
                .let { value -> runCatching { LibraryViewType.valueOf(value.uppercase()) }.getOrDefault(LibraryViewType.GRID) }
            _gridItemSize.value = json.optString("gridItemSize", "big")
                .let { value -> runCatching { GridItemSize.valueOf(value.uppercase()) }.getOrDefault(GridItemSize.BIG) }

            _mixSortType.value = json.optString("mixSortType", "create_date")
                .let { value -> runCatching { MixSortType.valueOf(value.uppercase()) }.getOrDefault(MixSortType.CREATE_DATE) }
            _mixSortDescending.value = json.optBoolean("mixSortDescending", true)
            _playlistSortType.value = json.optString("playlistSortType", "create_date")
                .let { value -> runCatching { PlaylistSortType.valueOf(value.uppercase()) }.getOrDefault(PlaylistSortType.CREATE_DATE) }
            _playlistSortDescending.value = json.optBoolean("playlistSortDescending", true)
            _albumSortType.value = json.optString("albumSortType", "create_date")
                .let { value -> runCatching { AlbumSortType.valueOf(value.uppercase()) }.getOrDefault(AlbumSortType.CREATE_DATE) }
            _albumSortDescending.value = json.optBoolean("albumSortDescending", true)
            _artistSortType.value = json.optString("artistSortType", "create_date")
                .let { value -> runCatching { ArtistSortType.valueOf(value.uppercase()) }.getOrDefault(ArtistSortType.CREATE_DATE) }
            _artistSortDescending.value = json.optBoolean("artistSortDescending", true)
            _songSortType.value = json.optString("songSortType", "create_date")
                .let { value -> runCatching { SongSortType.valueOf(value.uppercase()) }.getOrDefault(SongSortType.CREATE_DATE) }
            _songSortDescending.value = json.optBoolean("songSortDescending", true)
            _songFilter.value = json.optString("songFilter", "liked")
                .let { value -> runCatching { SongFilter.valueOf(value.uppercase()) }.getOrDefault(SongFilter.LIKED) }
            _albumFilter.value = json.optString("albumFilter", "liked")
                .let { value -> runCatching { AlbumFilter.valueOf(value.uppercase()) }.getOrDefault(AlbumFilter.LIKED) }
            _artistFilter.value = json.optString("artistFilter", "library")
                .let { value -> runCatching { ArtistFilter.valueOf(value.uppercase()) }.getOrDefault(ArtistFilter.LIBRARY) }

            _showLikedPlaylist.value = json.optBoolean("showLikedPlaylist", true)
            _showDownloadedPlaylist.value = json.optBoolean("showDownloadedPlaylist", true)
            _showTopPlaylist.value = json.optBoolean("showTopPlaylist", true)
            _showCachedPlaylist.value = json.optBoolean("showCachedPlaylist", true)

            _pauseListenHistory.value = json.optBoolean("pauseListenHistory", false)
            _pauseSearchHistory.value = json.optBoolean("pauseSearchHistory", false)
            _disableScreenshot.value = json.optBoolean("disableScreenshot", false)

            _maxImageCacheSizeMB.value = json.optInt("maxImageCacheSizeMB", 512).coerceIn(128, 8192)
            _maxSongCacheSizeMB.value = json.optInt("maxSongCacheSizeMB", 1024).let {
                if (it == -1) -1 else it.coerceIn(128, 8192)
            }
            _maxDownloadSizeMB.value = if (json.has("maxDownloadSize")) {
                json.optInt("maxDownloadSize", -1).let { value ->
                    if (value == -1) -1 else value.coerceIn(128, 8192)
                }
            } else {
                json.optInt("maxDownloadSizeMB", -1).let { value ->
                    if (value == -1) -1 else value.coerceIn(128, 8192)
                }
            }
            _downloadAsMp3.value = json.optBoolean("downloadAsMp3", true)
            _enableBackupUpload.value = json.optBoolean("enableBackupUpload", true)
            _autoBackupEnabled.value = json.optBoolean("autoBackupEnabled", false)
            _autoBackupFrequencyHours.value = BackupFrequency.fromHours(
                json.optInt("autoBackupFrequency", BackupFrequency.DAILY.hours),
            ).hours
            _autoBackupKeepCount.value = json.optInt("autoBackupKeepCount", 5).coerceIn(1, 20)
            _autoBackupUseCustomLocation.value = json.optBoolean("autoBackupUseCustomLocation", false)
            _autoBackupCustomLocation.value = json.optString("autoBackupCustomLocation", "")
            _autoUpdateEnabled.value = json.optBoolean("autoUpdateEnabled", true)
            _autoUpdateCheckFrequency.value = UpdateCheckFrequency.fromString(
                json.optString("autoUpdateCheckFrequency", UpdateCheckFrequency.DAILY.name),
            )
            _lastUpdateCheckTimeMs.value = json.optLong("lastUpdateCheckTimeMs", -1L)
            _latestVersionName.value = json.optString("latestVersionName", "")
            _latestVersionDownloadUrl.value = json.optString("latestVersionDownloadUrl", "")
            _latestVersionReleaseNotes.value = json.optString("latestVersionReleaseNotes", "")
            _latestVersionReleasePageUrl.value = json.optString("latestVersionReleasePageUrl", "")

            _showLyrics.value = json.optBoolean("showLyrics", true)
            _romanizeLyrics.value = json.optBoolean("romanizeLyrics", false)
            if (migratedSensitiveValues) {
                migratedSensitiveValues = false
                scheduleSave()
            }
        }.onFailure { err ->
            println("[DesktopPreferences] Failed to parse preferences: ${err.message}")
        }
    }

    private fun readSensitiveValue(
        json: JSONObject,
        legacyJsonKey: String,
        secureKey: String,
    ): String {
        val fromStore = secureStore.get(secureKey).orEmpty()
        if (fromStore.isNotBlank()) {
            return fromStore
        }
        val legacy = json.optString(legacyJsonKey, "").takeIf { it.isNotBlank() && it != "null" }.orEmpty()
        if (legacy.isNotBlank()) {
            secureStore.put(secureKey, legacy)
            migratedSensitiveValues = true
        }
        return legacy
    }

    private fun readNullableSensitiveValue(
        json: JSONObject,
        legacyJsonKey: String,
        secureKey: String,
    ): String? {
        val fromStore = secureStore.get(secureKey)?.takeIf { it.isNotBlank() }
        if (fromStore != null) {
            return fromStore
        }
        val legacy = json.optString(legacyJsonKey, "").takeIf { it.isNotBlank() && it != "null" }
        if (legacy != null) {
            secureStore.put(secureKey, legacy)
            migratedSensitiveValues = true
        }
        return legacy
    }

    private fun persistSensitiveValue(secureKey: String, value: String?) {
        val safeValue = value.orEmpty()
        if (safeValue.isEmpty()) {
            secureStore.remove(secureKey)
        } else {
            secureStore.put(secureKey, safeValue)
        }
    }

    private fun persistSensitiveValueAsync(secureKey: String, valueProvider: () -> String?) {
        synchronized(saveLock) {
            dirtySensitiveKeys.add(secureKey)
        }
        saveScope.launch {
            synchronized(saveLock) {
                runCatching {
                    persistSensitiveValue(secureKey, valueProvider())
                }.onSuccess {
                    dirtySensitiveKeys.remove(secureKey)
                }.onFailure { err ->
                    println("[DesktopPreferences] Failed to persist sensitive key=$secureKey: ${err.message}")
                }
            }
        }
    }

    private fun syncAllSensitiveValuesLocked() {
        val valuesByKey = listOf(
            SensitiveKeys.PROXY_PASSWORD to _proxyPassword.value,
            SensitiveKeys.DISCORD_TOKEN to _discordToken.value,
            SensitiveKeys.DISCORD_REFRESH_TOKEN to _discordRefreshToken.value,
            SensitiveKeys.SPOTIFY_ACCESS_TOKEN to _spotifyAccessToken.value,
            SensitiveKeys.SPOTIFY_REFRESH_TOKEN to _spotifyRefreshToken.value,
            SensitiveKeys.LASTFM_SESSION_KEY to _lastFmSessionKey.value,
            SensitiveKeys.YOUTUBE_COOKIE to _youtubeCookie.value,
        )
        for ((key, value) in valuesByKey) {
            if (!sensitiveValuesLoaded && key !in dirtySensitiveKeys) continue
            persistSensitiveValue(key, value)
            dirtySensitiveKeys.remove(key)
        }
    }

    private fun scheduleSave() {
        synchronized(saveLock) {
            saveJob?.cancel()
            saveJob = saveScope.launch {
                delay(250L)
                save(throwOnError = false)
            }
        }
    }

    fun flush() {
        synchronized(saveLock) {
            saveJob?.cancel()
            saveJob = null
            syncAllSensitiveValuesLocked()
            save(throwOnError = true)
        }
    }

    private fun clearSensitiveStoreEntries() {
        secureStore.remove(SensitiveKeys.PROXY_PASSWORD)
        secureStore.remove(SensitiveKeys.DISCORD_TOKEN)
        secureStore.remove(SensitiveKeys.DISCORD_REFRESH_TOKEN)
        secureStore.remove(SensitiveKeys.SPOTIFY_ACCESS_TOKEN)
        secureStore.remove(SensitiveKeys.SPOTIFY_REFRESH_TOKEN)
        secureStore.remove(SensitiveKeys.LASTFM_SESSION_KEY)
        secureStore.remove(SensitiveKeys.YOUTUBE_COOKIE)
    }

    private fun save(throwOnError: Boolean = false) {
        synchronized(saveLock) {
            val result = runCatching {
                ensureParent()
                val json = JSONObject().apply {
                put("darkMode", _darkMode.value.name.lowercase())
                put("pureBlack", _pureBlack.value)
                put("dynamicColor", _dynamicColor.value)
                put("playerBackgroundStyle", _playerBackgroundStyle.value.name.lowercase())
                put("playerButtonsStyle", _playerButtonsStyle.value.name.lowercase())
                put("sliderStyle", _sliderStyle.value.name.lowercase())
                put("density_scale_factor", _densityScale.value)
                put("custom_density_scale_value", _customDensityValue.value)
                put("defaultOpenTab", _defaultOpenTab.value.name.lowercase())
                put("chipSortType", _defaultLibChip.value.name.lowercase())
                put("slimNavBar", _slimNavBar.value)
                put("SwipeToSong", _swipeToSong.value)
                put("swipeThumbnail", _swipeThumbnail.value)
                put("swipeSensitivity", _swipeSensitivity.value)
                put("lyricsTextPosition", _lyricsTextPosition.value.name.lowercase())
                put("lyricsClick", _lyricsClick.value)
                put("lyricsScrollKey", _lyricsScroll.value)
                put("lyricsFontSize", _lyricsFontSize.value)
                put("lyricsCustomFontPath", _lyricsCustomFontPath.value)
                put("lyricsSmoothScroll", _lyricsSmoothScroll.value)
                put("lyricsAnimationStyle", _lyricsAnimationStyle.value.name.lowercase())

                put("audioQuality", _audioQuality.value.name.lowercase())
                put("normalizeAudio", _normalizeAudio.value)
                put("skipSilence", _skipSilence.value)
                put("crossfadeDuration", _crossfadeDuration.value)
                put("historyDuration", _historyDuration.value)
                put("persistentQueue", _persistentQueue.value)
                put("audioOffload", _audioOffload.value)
                put("autoLoadMore", _autoLoadMore.value)
                put("similarContent", _similarContentEnabled.value)
                put("autoSkipNextOnError", _autoSkipNextOnError.value)
                put("stopMusicOnTaskClear", _stopMusicOnTaskClear.value)
                put("autoDownloadOnLike", _autoDownloadOnLike.value)
                put("autoDownloadLyrics", _autoDownloadLyrics.value)
                put("enableCast", _enableCast.value)
                put("notificationButtonType", _notificationButtonType.value.name.lowercase())
                put("autoStartRadio", _autoStartRadio.value)
                put("queueEditLocked", _queueEditLocked.value)

                put("contentLanguage", _contentLanguage.value)
                put("contentCountry", _contentCountry.value)
                put("appLanguage", _appLanguage.value)
                put("hideExplicit", _hideExplicit.value)
                put("quickPicks", _quickPicks.value.name.lowercase())
                put("topSize", _topLength.value)
                put("proxyEnabled", _proxyEnabled.value)
                put("proxyType", _proxyType.value.name.lowercase())
                put("proxyUrl", _proxyUrl.value)
                put("proxyUsername", _proxyUsername.value)
                put("enableBetterLyrics", _enableBetterLyrics.value)
                put("enableSimpMusic", _enableSimpMusic.value)
                put("enableLrclib", _enableLrcLib.value)
                put("enableKugou", _enableKuGou.value)
                put("lyricsProvider", _preferredLyricsProvider.value.name.lowercase())
                put("lyricsGlowEffect", _lyricsGlowEffect.value)
                put("lyricsRomanizeJapanese", _lyricsRomanizeJapanese.value)
                put("lyricsRomanizeKorean", _lyricsRomanizeKorean.value)
                put("lyricsRomanizeRussian", _lyricsRomanizeRussian.value)
                put("lyricsRomanizeUkrainian", _lyricsRomanizeUkrainian.value)
                put("lyricsRomanizeSerbian", _lyricsRomanizeSerbian.value)
                put("lyricsRomanizeBulgarian", _lyricsRomanizeBulgarian.value)
                put("lyricsRomanizeBelarusian", _lyricsRomanizeBelarusian.value)
                put("lyricsRomanizeKyrgyz", _lyricsRomanizeKyrgyz.value)
                put("lyricsRomanizeCyrillicByLine", _lyricsRomanizeCyrillicByLine.value)
                put("useLoginForBrowse", _useLoginForBrowse.value)
                put("ytmSync", _ytmSync.value)
                put("discordName", _discordName.value)
                put("discordUsername", _discordUsername.value)
                put("discordAvatarUrl", _discordAvatarUrl.value)
                put("discordTokenExpiryEpochMillis", _discordTokenExpiryEpochMillis.value)
                put("discordInfoDismissed", _discordInfoDismissed.value)
                put("discordRPCEnable", _enableDiscordRPC.value)
                put("discordAdvancedMode", _discordAdvancedMode.value)
                put("discordUserStatus", _discordUserStatus.value)
                put("discordActivityType", _discordActivityType.value)
                put("discordActivityName", _discordActivityName.value)
                put("discordDetailsTemplate", _discordDetailsTemplate.value)
                put("discordStateTemplate", _discordStateTemplate.value)
                put("discordButton1Enabled", _discordButton1Enabled.value)
                put("discordButton1Label", _discordButton1Label.value)
                put("discordButton1Url", _discordButton1Url.value)
                put("discordButton2Enabled", _discordButton2Enabled.value)
                put("discordButton2Label", _discordButton2Label.value)
                put("discordButton2Url", _discordButton2Url.value)
                put("discordLastSyncEpochMillis", _discordLastSyncEpochMillis.value)
                put("discordLastErrorMessage", _discordLastErrorMessage.value)
                put("spotifyUserName", _spotifyUserName.value)
                put("spotifyTokenExpiryEpochMillis", _spotifyTokenExpiryEpochMillis.value)
                put("preferredAvatarSource", _preferredAvatarSource.value.name.lowercase())
                put("lastFmEnabled", _lastFmEnabled.value)
                put("lastFmUsername", _lastFmUsername.value)
                put("lastFmScrobbleEnabled", _lastFmScrobbleEnabled.value)
                put("lastFmLoveTracks", _lastFmLoveTracks.value)
                put("lastFmShowAvatar", _lastFmShowAvatar.value)

                put("libraryFilter", _libraryFilter.value.name.lowercase())
                put("mixViewType", _mixViewType.value.name.lowercase())
                put("playlistViewType", _playlistViewType.value.name.lowercase())
                put("albumViewType", _albumViewType.value.name.lowercase())
                put("artistViewType", _artistViewType.value.name.lowercase())
                put("gridItemSize", _gridItemSize.value.name.lowercase())
                put("mixSortType", _mixSortType.value.name.lowercase())
                put("mixSortDescending", _mixSortDescending.value)
                put("playlistSortType", _playlistSortType.value.name.lowercase())
                put("playlistSortDescending", _playlistSortDescending.value)
                put("albumSortType", _albumSortType.value.name.lowercase())
                put("albumSortDescending", _albumSortDescending.value)
                put("artistSortType", _artistSortType.value.name.lowercase())
                put("artistSortDescending", _artistSortDescending.value)
                put("songSortType", _songSortType.value.name.lowercase())
                put("songSortDescending", _songSortDescending.value)
                put("songFilter", _songFilter.value.name.lowercase())
                put("albumFilter", _albumFilter.value.name.lowercase())
                put("artistFilter", _artistFilter.value.name.lowercase())
                put("showLikedPlaylist", _showLikedPlaylist.value)
                put("showDownloadedPlaylist", _showDownloadedPlaylist.value)
                put("showTopPlaylist", _showTopPlaylist.value)
                put("showCachedPlaylist", _showCachedPlaylist.value)

                put("pauseListenHistory", _pauseListenHistory.value)
                put("pauseSearchHistory", _pauseSearchHistory.value)
                put("disableScreenshot", _disableScreenshot.value)

                put("maxImageCacheSizeMB", _maxImageCacheSizeMB.value)
                put("maxSongCacheSizeMB", _maxSongCacheSizeMB.value)
                put("maxDownloadSize", _maxDownloadSizeMB.value)
                put("downloadAsMp3", _downloadAsMp3.value)
                put("enableBackupUpload", _enableBackupUpload.value)
                put("autoBackupEnabled", _autoBackupEnabled.value)
                put("autoBackupFrequency", _autoBackupFrequencyHours.value)
                put("autoBackupKeepCount", _autoBackupKeepCount.value)
                put("autoBackupUseCustomLocation", _autoBackupUseCustomLocation.value)
                put("autoBackupCustomLocation", _autoBackupCustomLocation.value)
                put("autoUpdateEnabled", _autoUpdateEnabled.value)
                put("autoUpdateCheckFrequency", _autoUpdateCheckFrequency.value.name)
                put("lastUpdateCheckTimeMs", _lastUpdateCheckTimeMs.value)
                put("latestVersionName", _latestVersionName.value)
                put("latestVersionDownloadUrl", _latestVersionDownloadUrl.value)
                put("latestVersionReleaseNotes", _latestVersionReleaseNotes.value)
                put("latestVersionReleasePageUrl", _latestVersionReleasePageUrl.value)

                put("showLyrics", _showLyrics.value)
                put("romanizeLyrics", _romanizeLyrics.value)
            }
                val tempFile = filePath.resolveSibling("${filePath.fileName}.tmp")
                Files.writeString(tempFile, json.toString(2), StandardCharsets.UTF_8)
                runCatching {
                    Files.move(tempFile, filePath, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
                }.getOrElse {
                    Files.move(tempFile, filePath, StandardCopyOption.REPLACE_EXISTING)
                }
            }
            if (throwOnError) {
                result.getOrThrow()
            } else {
                result.onFailure { err ->
                    println("[DesktopPreferences] Failed to save preferences: ${err.message}")
                }
            }
        }
    }

    private fun ensureParent() {
        filePath.parent?.let { parent ->
            if (!Files.exists(parent)) {
                Files.createDirectories(parent)
            }
        }
    }

    companion object {
        @Volatile
        private var INSTANCE: DesktopPreferences? = null

        fun getInstance(): DesktopPreferences {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: DesktopPreferences().also {
                    it.load()
                    INSTANCE = it
                }
            }
        }

        internal fun createForTest(filePath: Path, secureStore: SecureSecretsStore): DesktopPreferences {
            return DesktopPreferences(filePath = filePath, secureStore = secureStore).also {
                it.load()
            }
        }

        private fun defaultPreferencesPath(): Path {
            return DesktopPaths.preferencesFile()
        }
    }
}

enum class DarkModePreference {
    ON,
    OFF,
    AUTO,
    TIME_BASED;

    companion object {
        fun fromString(value: String): DarkModePreference = when (value.lowercase()) {
            "on", "dark" -> ON
            "off", "light" -> OFF
            "time_based", "timebased", "time" -> TIME_BASED
            "auto", "system" -> AUTO
            else -> AUTO
        }
    }
}

enum class QuickPicks {
    QUICK_PICKS,
    LAST_LISTEN;

    companion object {
        fun fromString(value: String): QuickPicks = when (value.lowercase()) {
            "last_listen", "last_listened", "last" -> LAST_LISTEN
            else -> QUICK_PICKS
        }
    }
}

enum class BackupFrequency(val hours: Int) {
    ONE_HOUR(1),
    THREE_HOURS(3),
    SIX_HOURS(6),
    DAILY(24),
    WEEKLY(24 * 7);

    companion object {
        fun fromHours(hours: Int): BackupFrequency = when (hours) {
            1 -> ONE_HOUR
            3 -> THREE_HOURS
            6 -> SIX_HOURS
            24 -> DAILY
            24 * 7 -> WEEKLY
            else -> DAILY
        }
    }

    fun displayName(): String = when (this) {
        ONE_HOUR -> "1 hour"
        THREE_HOURS -> "3 hours"
        SIX_HOURS -> "6 hours"
        DAILY -> "Daily"
        WEEKLY -> "Weekly"
    }
}

enum class UpdateCheckFrequency {
    DAILY,
    WEEKLY,
    MONTHLY,
    NEVER;

    fun toMillis(): Long = when (this) {
        DAILY -> 24L * 60L * 60L * 1000L
        WEEKLY -> 7L * 24L * 60L * 60L * 1000L
        MONTHLY -> 30L * 24L * 60L * 60L * 1000L
        NEVER -> Long.MAX_VALUE
    }

    companion object {
        fun fromString(value: String): UpdateCheckFrequency {
            return entries.find { it.name.equals(value, ignoreCase = true) } ?: DAILY
        }
    }
}

enum class ProxyTypePreference {
    HTTP,
    SOCKS;

    companion object {
        fun fromString(value: String): ProxyTypePreference = when (value.lowercase()) {
            "socks" -> SOCKS
            else -> HTTP
        }
    }
}

enum class PreferredLyricsProvider {
    LRCLIB,
    KUGOU,
    BETTER_LYRICS,
    SIMPMUSIC;

    companion object {
        fun fromString(value: String): PreferredLyricsProvider = when (value.lowercase()) {
            "lrclib" -> LRCLIB
            "kugou" -> KUGOU
            "simpmusic" -> SIMPMUSIC
            "better_lyrics", "betterlyrics", "better" -> BETTER_LYRICS
            else -> BETTER_LYRICS
        }
    }
}

enum class AvatarSourcePreference {
    YOUTUBE,
    DISCORD;

    companion object {
        fun fromString(value: String): AvatarSourcePreference = when (value.lowercase()) {
            "discord" -> DISCORD
            else -> YOUTUBE
        }
    }
}

enum class NavigationTabPreference {
    HOME,
    EXPLORE,
    LIBRARY;

    companion object {
        fun fromString(value: String): NavigationTabPreference = when (value.lowercase()) {
            "explore" -> EXPLORE
            "library" -> LIBRARY
            else -> HOME
        }
    }
}

enum class LyricsPositionPreference {
    LEFT,
    CENTER,
    RIGHT;

    companion object {
        fun fromString(value: String): LyricsPositionPreference = when (value.lowercase()) {
            "left" -> LEFT
            "right" -> RIGHT
            else -> CENTER
        }
    }
}

enum class LyricsAnimationStylePreference {
    NONE,
    FADE,
    GLOW,
    SLIDE,
    KARAOKE,
    APPLE;

    companion object {
        fun fromString(value: String): LyricsAnimationStylePreference = when (value.lowercase()) {
            "none" -> NONE
            "fade" -> FADE
            "glow" -> GLOW
            "slide" -> SLIDE
            "karaoke" -> KARAOKE
            else -> APPLE
        }
    }

    val labelKey: String
        get() = when (this) {
            NONE -> "lyrics_animation_none"
            FADE -> "lyrics_animation_fade"
            GLOW -> "lyrics_animation_glow"
            SLIDE -> "lyrics_animation_slide"
            KARAOKE -> "lyrics_animation_karaoke"
            APPLE -> "lyrics_animation_apple"
        }
}

enum class AudioQuality {
    LOW,
    MEDIUM,
    HIGH,
    AUTO;

    companion object {
        fun fromString(value: String): AudioQuality = when (value.lowercase()) {
            "low" -> LOW
            "medium" -> MEDIUM
            "high" -> HIGH
            else -> AUTO
        }
    }

    val labelKey: String
        get() = when (this) {
            LOW -> "audio_quality_low"
            MEDIUM -> "audio_quality_medium"
            HIGH -> "audio_quality_high"
            AUTO -> "audio_quality_auto"
        }
}

enum class NotificationButtonTypePreference {
    CLOSE,
    LIKE;

    companion object {
        fun fromString(value: String): NotificationButtonTypePreference = when (value.lowercase()) {
            "like" -> LIKE
            else -> CLOSE
        }
    }
}

enum class PlayerBackgroundStyle {
    DEFAULT,
    GRADIENT,
    BLUR,
    LIQUID;

    companion object {
        fun fromString(value: String): PlayerBackgroundStyle = when (value.lowercase()) {
            "gradient" -> GRADIENT
            "blur" -> BLUR
            "liquid" -> LIQUID
            else -> DEFAULT
        }
    }

    val labelKey: String
        get() = when (this) {
            DEFAULT -> "follow_theme"
            GRADIENT -> "gradient"
            BLUR -> "player_background_blur"
            LIQUID -> "player_background_liquid"
        }
}

enum class PlayerButtonsStyle {
    DEFAULT,
    SECONDARY;

    companion object {
        fun fromString(value: String): PlayerButtonsStyle = when (value.lowercase()) {
            "secondary" -> SECONDARY
            else -> DEFAULT
        }
    }

    val labelKey: String
        get() = when (this) {
            DEFAULT -> "default_style"
            SECONDARY -> "secondary_color_style"
        }
}

enum class SliderStyle {
    DEFAULT,
    SQUIGGLY,
    SLIM;

    companion object {
        fun fromString(value: String): SliderStyle = when (value.lowercase()) {
            "squiggly" -> SQUIGGLY
            "slim" -> SLIM
            else -> DEFAULT
        }
    }

    val labelKey: String
        get() = when (this) {
            DEFAULT -> "default_"
            SQUIGGLY -> "squiggly"
            SLIM -> "slim"
        }
}
