@file:Suppress("DEPRECATION")

package com.anitail.music.playback

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.database.SQLException
import android.media.MediaMetadataRetriever
import android.media.audiofx.AudioEffect
import android.net.ConnectivityManager
import android.net.Uri
import android.os.Binder
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.toArgb
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import coil.imageLoader
import coil.request.ImageRequest
import androidx.core.app.NotificationCompat
import androidx.core.net.toUri
import androidx.datastore.preferences.core.edit
import androidx.media3.cast.CastPlayer
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Player.EVENT_POSITION_DISCONTINUITY
import androidx.media3.common.Player.EVENT_TIMELINE_CHANGED
import androidx.media3.common.Player.REPEAT_MODE_ALL
import androidx.media3.common.Player.REPEAT_MODE_OFF
import androidx.media3.common.Player.REPEAT_MODE_ONE
import androidx.media3.common.Player.STATE_IDLE
import androidx.media3.common.Player.STATE_READY
import androidx.media3.common.Timeline
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import com.anitail.innertube.models.YouTubeClient
import com.anitail.music.utils.cipher.CipherDeobfuscator
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.analytics.PlaybackStats
import androidx.media3.exoplayer.analytics.PlaybackStatsListener
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.SilenceSkippingAudioProcessor
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.ShuffleOrder.DefaultShuffleOrder
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.MediaStyleNotificationHelper
import com.anitail.innertube.YouTube
import com.anitail.innertube.models.SongItem
import com.anitail.innertube.models.WatchEndpoint
import com.anitail.music.MainActivity
import com.anitail.music.R
import com.anitail.music.constants.AudioNormalizationKey
import com.anitail.music.constants.AudioOffload
import com.anitail.music.constants.AudioQualityKey
import com.anitail.music.constants.MusicVideoPlaybackEnabledKey
import com.anitail.music.constants.AutoDownloadLyricsKey
import com.anitail.music.constants.AutoDownloadOnLikeKey
import com.anitail.music.constants.AutoLoadMoreKey
import com.anitail.music.constants.AutoSkipNextOnErrorKey
import com.anitail.music.constants.CrossfadeDurationKey
import android.content.BroadcastReceiver
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import com.anitail.music.constants.DiscordButton1EnabledKey
import com.anitail.music.constants.DiscordButton1LabelKey
import com.anitail.music.constants.DiscordButton1UrlKey
import com.anitail.music.constants.DiscordButton2EnabledKey
import com.anitail.music.constants.DiscordButton2LabelKey
import com.anitail.music.constants.DiscordButton2UrlKey
import com.anitail.music.constants.DiscordDetailsTemplateKey
import com.anitail.music.constants.DiscordStateTemplateKey
import com.anitail.music.constants.DiscordUserStatusKey
import com.anitail.music.constants.DiscordActivityNameKey
import com.anitail.music.constants.DiscordActivityTypeKey
import com.anitail.music.constants.DiscordAdvancedModeKey
import com.anitail.music.constants.EnableDiscordRPCKey
import com.anitail.music.discord.DiscordActivity
import com.anitail.music.discord.DiscordDefaults
import com.anitail.music.discord.DiscordRpcManager
import com.anitail.music.discord.DiscordActivityBuilder
import com.anitail.music.discord.DiscordTemplateRenderer
import com.anitail.music.constants.HideExplicitKey
import com.anitail.music.constants.HistoryDuration
import com.anitail.music.constants.JamConnectionHistoryKey
import com.anitail.music.constants.MediaSessionConstants.CommandClosePlayer
import com.anitail.music.constants.MediaSessionConstants.CommandToggleLike
import com.anitail.music.constants.MediaSessionConstants.CommandToggleRepeatMode
import com.anitail.music.constants.MediaSessionConstants.CommandToggleShuffle
import com.anitail.music.constants.NotificationButtonType
import com.anitail.music.constants.NotificationButtonTypeKey
import com.anitail.music.constants.PauseListenHistoryKey
import com.anitail.music.constants.PersistentQueueKey
import com.anitail.music.constants.PlayerVolumeKey
import com.anitail.music.constants.RepeatModeKey
import com.anitail.music.constants.ShowLyricsKey
import com.anitail.music.constants.SimilarContent
import com.anitail.music.constants.SkipSilenceKey
import com.anitail.music.db.MusicDatabase
import com.anitail.music.db.entities.Event
import com.anitail.music.db.entities.FormatEntity
import com.anitail.music.db.entities.LyricsEntity
import com.anitail.music.db.entities.RelatedSongMap
import com.anitail.music.db.entities.Song
import com.anitail.music.di.DownloadCache
import com.anitail.music.di.PlayerCache
import com.anitail.music.eq.EqualizerService
import com.anitail.music.eq.audio.CustomEqualizerAudioProcessor
import com.anitail.music.extensions.SilentHandler
import com.anitail.music.extensions.collect
import com.anitail.music.extensions.collectLatest
import com.anitail.music.extensions.currentMetadata
import com.anitail.music.extensions.findNextMediaItemById
import com.anitail.music.extensions.mediaItems
import com.anitail.music.extensions.metadata
import com.anitail.music.extensions.setOffloadEnabled
import com.anitail.music.extensions.toEnum
import com.anitail.music.extensions.toMediaItem
import com.anitail.music.lyrics.LyricsHelper
import com.anitail.music.lyrics.lyricsTextLooksSynced
import com.anitail.music.models.MediaMetadata
import com.anitail.music.models.PersistQueue
import com.anitail.music.models.toMediaMetadata
import com.anitail.music.playback.queues.EmptyQueue
import com.anitail.music.playback.queues.ListQueue
import com.anitail.music.playback.queues.QUEUE_INSERTION_CHUNK_SIZE
import com.anitail.music.playback.queues.Queue
import com.anitail.music.playback.queues.filterExplicit
import com.anitail.music.playback.queues.resolvePreloadedAnchorIndex
import com.anitail.music.playback.video.AndroidVideoModeController
import com.anitail.music.playback.video.MusicVideoResolver
import com.anitail.music.playback.video.VideoAwareMediaSourceFactory
import com.anitail.music.ui.component.MusicOrbWidgetProvider
import com.anitail.music.ui.component.MusicWidgetProvider.Companion.ACTION_NEXT
import com.anitail.music.ui.component.MusicWidgetProvider.Companion.ACTION_PLAY_PAUSE
import com.anitail.music.ui.component.MusicWidgetProvider.Companion.ACTION_PREV
import com.anitail.music.utils.CoilBitmapLoader
import com.anitail.music.utils.LanJamClient
import com.anitail.music.utils.LanJamCommands
import com.anitail.music.utils.LanJamQueueSync
import com.anitail.music.utils.LanJamServer
import com.anitail.music.utils.LastFmService
import com.anitail.music.utils.NetworkConnectivity
import com.anitail.music.utils.SyncUtils
import com.anitail.music.utils.InnerTubeXPlayer
import com.anitail.music.utils.YTPlayerUtils
import com.anitail.music.utils.dataStore
import com.anitail.music.utils.enumPreference
import com.anitail.music.utils.get
import com.anitail.music.utils.isInternetAvailable
import com.anitail.music.utils.reportException
import com.google.common.util.concurrent.MoreExecutors
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.yield
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import timber.log.Timber
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.UnknownHostException
import java.time.LocalDateTime
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import kotlin.math.min
import kotlin.math.pow
import kotlin.time.Duration.Companion.seconds

internal fun shouldPromoteForegroundOnStartCommand(action: String?): Boolean =
    when (action) {
        Intent.ACTION_MEDIA_BUTTON,
        ACTION_PLAY_PAUSE,
        ACTION_NEXT,
        ACTION_PREV -> true
        else -> false
    }

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@AndroidEntryPoint
class MusicService : MediaLibraryService(), Player.Listener, PlaybackStatsListener.Callback {
  @Inject lateinit var database: MusicDatabase

  @Inject lateinit var lyricsHelper: LyricsHelper
  @Inject lateinit var syncUtils: SyncUtils
  @Inject lateinit var equalizerService: EqualizerService
  @Inject lateinit var musicVideoResolver: MusicVideoResolver
    @Inject
    lateinit var downloadUtil: DownloadUtil


    @Inject
    lateinit var lastFmService: LastFmService

  private var widgetUpdateJob: Job? = null

  // Last.fm scrobbling variables
  private var scrobbleCheckJob: Job? = null
  private var currentSongStartTime: Long = 0L
  private var hasScrobbled = false
  private var lastScrobbleCheckSongId: String? = null
  private var widgetStaticCache: WidgetStaticCache? = null
  private val widgetImageLoader by lazy { coil.ImageLoader(this) }

  @Inject lateinit var mediaLibrarySessionCallback: MediaLibrarySessionCallback

  private var scope = CoroutineScope(Dispatchers.Main) + Job()
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val binder = MusicBinder()

  private lateinit var connectivityManager: ConnectivityManager
    lateinit var connectivityObserver: NetworkConnectivity
    val waitingForNetworkConnection = MutableStateFlow(false)
    private val isNetworkConnected = MutableStateFlow(false)

    // Cache simple: mediaId -> StreamInfo(url, mimeType, expiryMillis)
    private data class StreamInfo(val url: String, val mimeType: String, val expiry: Long)

    private val streamUrlCache = ConcurrentHashMap<String, StreamInfo>()

    private lateinit var audioQuality: com.anitail.music.constants.AudioQuality

  private val buttonType by
      enumPreference(this, NotificationButtonTypeKey, NotificationButtonType.CLOSE)

  private var currentQueue: Queue = EmptyQueue
  var queueTitle: String? = null
  var lanJamServer: LanJamServer? = null
  private var lanJamClient: LanJamClient? = null
  var isJamHost: Boolean = false
    private set

  var isJamEnabled: Boolean = false
    private set

  private var ignoreNextRemoteQueue: Boolean = false

  val currentMediaMetadata = MutableStateFlow<com.anitail.music.models.MediaMetadata?>(null)
  private val currentSong =
      currentMediaMetadata
          .flatMapLatest { mediaMetadata -> database.song(mediaMetadata?.id) }
          .stateIn(scope, SharingStarted.Lazily, null)
  private val currentFormat =
      currentMediaMetadata.flatMapLatest { mediaMetadata -> database.format(mediaMetadata?.id) }

  private val normalizeFactor = MutableStateFlow(1f)
    private val crossfadeDurationSeconds = MutableStateFlow(0)
    lateinit var playerVolume: MutableStateFlow<Float>
    private var crossfadeTriggerJob: Job? = null
    private var crossfadeJob: Job? = null
    private var secondaryPlayer: ExoPlayer? = null
    private var fadingPlayer: ExoPlayer? = null
    private var isCrossfading = false
    private val _playerFlow = MutableStateFlow<ExoPlayer?>(null)
    val playerFlow = _playerFlow.asStateFlow()

    private val directOkHttpClient by lazy {
        OkHttpClient.Builder()
            .proxy(YouTube.proxy)
            .proxyAuthenticator { _, response ->
                YouTube.proxyAuth?.let { auth ->
                    response.request.newBuilder()
                        .header("Proxy-Authorization", auth)
                        .build()
                } ?: response.request
            }
            .build()
    }

    private val videoAwareMediaSourceFactory: VideoAwareMediaSourceFactory by lazy {
        VideoAwareMediaSourceFactory(
            context = this,
            audioMediaSourceFactory =
                DefaultMediaSourceFactory(
                    createDataSourceFactory(),
                    DefaultExtractorsFactory(),
                ),
            directHttpDataSourceFactoryProvider = { headers ->
                val userAgentEntry =
                    headers.entries.firstOrNull { (key, _) -> key.equals("User-Agent", ignoreCase = true) }
                val filteredHeaders =
                    if (userAgentEntry != null) {
                        headers.filterKeys { !it.equals("User-Agent", ignoreCase = true) }
                    } else {
                        headers
                    }
                OkHttpDataSource.Factory(directOkHttpClient)
                    .setUserAgent(userAgentEntry?.value)
                    .apply {
                        if (filteredHeaders.isNotEmpty()) {
                            setDefaultRequestProperties(filteredHeaders)
                        }
                    }
            },
        )
    }

    lateinit var videoModeController: AndroidVideoModeController
        private set

    val isCasting: Boolean
        get() = castPlayer != null && this::mediaSession.isInitialized && mediaSession.player === castPlayer

    private val secondaryPlayerListener =
        object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                Timber.w(error, "Secondary player error during crossfade")
                crossfadeJob?.cancel()
                crossfadeJob = null
                runCatching { secondaryPlayer?.stop() }
                runCatching { secondaryPlayer?.clearMediaItems() }
                runCatching { secondaryPlayer?.release() }
                secondaryPlayer = null
                isCrossfading = false
            }
        }

  lateinit var sleepTimer: SleepTimer

  @Inject @PlayerCache lateinit var playerCache: SimpleCache

  @Inject @DownloadCache lateinit var downloadCache: SimpleCache

  lateinit var player: ExoPlayer
    private var castPlayer: CastPlayer? = null
  private lateinit var mediaSession: MediaLibrarySession

  private var isAudioEffectSessionOpened = false

    @Volatile private var discordRpcEnabled = false
    private val screenOffHandler = Handler(Looper.getMainLooper())
    private val screenOffTimeout = Runnable {
        runCatching {
            val isPlaying = if (this::player.isInitialized) player.isPlaying else false
            Timber.tag("DiscordSvc").i("screenOffTimeout: isPlaying=%s, isReady=%s",
                isPlaying, DiscordRpcManager.isReady())
            if (!isPlaying && DiscordRpcManager.isReady()) {
                Timber.tag("DiscordSvc").i("screenOffTimeout: disconnecting")
                DiscordRpcManager.disconnect()
            }
        }.onFailure { e ->
            Timber.tag("DiscordSvc").w(e, "screenOffTimeout: error checking player state")
        }
    }

    private val screenStateReceiver =
        object : BroadcastReceiver() {
            override fun onReceive(
                context: Context,
                intent: Intent,
            ) {
                when (intent.action) {
                    Intent.ACTION_SCREEN_OFF -> {
                        Timber.tag("DiscordSvc").i("SCREEN_OFF: delaying disconnect 60s")
                        screenOffHandler.postDelayed(screenOffTimeout, 60_000)
                    }

                    Intent.ACTION_SCREEN_ON -> {
                        Timber.tag("DiscordSvc").i("SCREEN_ON: removing disconnect delay")
                        screenOffHandler.removeCallbacks(screenOffTimeout)
                        if (this@MusicService::player.isInitialized &&
                            player.isPlaying && discordRpcEnabled) {
                            if (DiscordRpcManager.isReady()) {
                                currentSong.value?.let { song ->
                                    Timber.tag("DiscordSvc").i("SCREEN_ON: updating RPC")
                                    scope.launch {
                                        updateDiscordRPC(song)
                                    }
                                }
                            } else if (DiscordRpcManager.getAccessToken() != null) {
                                Timber.tag("DiscordSvc").i("SCREEN_ON: ensuring Discord RPC reconnection")
                                DiscordRpcManager.ensureConnected()
                            }
                        }
                    }
                }
            }
        }

  val automixItems = MutableStateFlow<List<MediaItem>>(emptyList())
  private var consecutivePlaybackErr = 0
    private var lastWidgetUpdateAt: Long = 0L

    private data class WidgetStaticCache(
        val mediaId: String,
        val coverUrl: String,
        val themeColor: Int,
        val dominantColor: Int
    )

    override fun onCreate() {
    super.onCreate()
    isRunning = true
    instance = this
    setListener(
        object : MediaSessionService.Listener {
            override fun onForegroundServiceStartNotAllowedException() {
                Timber.w("ForegroundServiceStartNotAllowedException in MusicService")
            }
        }
    )
    ensureForegroundChannelExists()

    connectivityManager = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager

    videoModeController =
        AndroidVideoModeController(
            context = this,
            dataStore = dataStore,
            connectivityManager = connectivityManager,
            scope = scope,
            ioScope = ioScope,
            musicVideoResolver = musicVideoResolver,
            videoMediaSourceFactory = videoAwareMediaSourceFactory,
            getCurrentMetadata = { if (this::player.isInitialized) player.currentMetadata else null },
            getCurrentMediaId = { if (this::player.isInitialized) player.currentMediaItem?.mediaId else null },
            getCurrentPositionMs = { if (this::player.isInitialized) player.currentPosition.coerceAtLeast(0L) else 0L },
            getPlaybackState = { if (this::player.isInitialized) player.playbackState else STATE_IDLE },
            getIsPlaying = { if (this::player.isInitialized) player.isPlaying else false },
            getPlayWhenReady = { if (this::player.isInitialized) player.playWhenReady else false },
            isVideoPlaybackAllowed = {
                !(castPlayer != null && this::mediaSession.isInitialized && mediaSession.player === castPlayer) &&
                    !(isJamEnabled && !isJamHost)
            },
            fetchVideoPlaybackData = { metadata, maxVideoHeight ->
                YTPlayerUtils.playerResponseForVideoPlayback(
                    videoId = metadata.id,
                    audioQuality = audioQuality,
                    maxVideoHeight = maxVideoHeight,
                    connectivityManager = connectivityManager,
                    isLive = metadata.isLive,
                    isExplicit = metadata.explicit,
                ).getOrNull()
            },
            fetchTrackMetadata = { videoId ->
                YouTube.queue(videoIds = listOf(videoId)).getOrNull()?.firstOrNull()
            },
            commitMediaReplacement = { targetMetadata, targetPositionMs, resumePlayback, replaceItem ->
                if (!this::player.isInitialized ||
                    (castPlayer != null && this::mediaSession.isInitialized && mediaSession.player === castPlayer)
                ) {
                    false
                } else {
                    val currentIndex = player.currentMediaItemIndex
                    if (currentIndex < 0 || currentIndex >= player.mediaItemCount) {
                        false
                    } else {
                        if (replaceItem) {
                            ioScope.launch {
                                runCatching {
                                    database.transaction {
                                        insert(targetMetadata)
                                    }
                                }
                            }
                        }
                        player.replaceMediaItem(currentIndex, targetMetadata.toMediaItem())
                        player.seekTo(currentIndex, targetPositionMs)
                        player.prepare()
                        player.playWhenReady = resumePlayback
                        currentMediaMetadata.value = targetMetadata
                        showMediaNotification()
                        sendWidgetUpdateBroadcast()
                        true
                    }
                }
            },
            onVideoModeCommitted = { isVideo ->
                if (this::player.isInitialized) {
                    if (isVideo) {
                        player.setOffloadEnabled(false)
                    } else {
                        player.setOffloadEnabled(dataStore.get(AudioOffload, false) && crossfadeDurationSeconds.value == 0)
                        scheduleCrossfade()
                    }
                }
            },
            onVideoStreamFailed = { videoId, clientName, excludeClient, refreshCipher ->
                if (excludeClient && !clientName.isNullOrBlank()) {
                    InnerTubeXPlayer.markStreamClientFailed(videoId, clientName)
                    if (clientName == "WEB_REMIX") {
                        YTPlayerUtils.markWebRemixFailed(videoId)
                    }
                }
                if (refreshCipher) {
                    ioScope.launch {
                        InnerTubeXPlayer.refreshAfterStreamRejection()
                        if (CipherDeobfuscator.onStreamRejected()) {
                            YTPlayerUtils.clearWebRemixFailures()
                        }
                    }
                }
            },
        )

    player =
        ExoPlayer.Builder(this)
            .setMediaSourceFactory(createMediaSourceFactory())
            .setRenderersFactory(createRenderersFactory())
            .setLoadControl(
                DefaultLoadControl.Builder()
                    .setBufferDurationsMs(15_000, 30_000, 2_000, 5_000)
                    .build(),
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                true,
            )
            .setSeekBackIncrementMs(5000)
            .setSeekForwardIncrementMs(5000)
            .build()
            .apply {
              addListener(this@MusicService)
              sleepTimer = SleepTimer(scope, this)
              addListener(sleepTimer)
              addAnalyticsListener(PlaybackStatsListener(false, this@MusicService))
                setOffloadEnabled(dataStore.get(AudioOffload, false))

            }
        _playerFlow.value = player
    mediaLibrarySessionCallback.apply {
      toggleLike = ::toggleLike
      toggleLibrary = ::toggleLibrary
    }
    mediaSession =
        MediaLibrarySession.Builder(this, player, mediaLibrarySessionCallback)
            .setSessionActivity(
                PendingIntent.getActivity(
                    this,
                    0,
                    Intent(this, MainActivity::class.java),
                    PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            .setBitmapLoader(CoilBitmapLoader(this, scope))
            .build()

    addSession(mediaSession)

    player.repeatMode = dataStore.get(RepeatModeKey, REPEAT_MODE_OFF)

        connectivityObserver = NetworkConnectivity(this)
        audioQuality =
            dataStore.get(AudioQualityKey).toEnum(com.anitail.music.constants.AudioQuality.AUTO)
        playerVolume = MutableStateFlow(dataStore.get(PlayerVolumeKey, 1f).coerceIn(0f, 1f))

        scope.launch {
            connectivityObserver.networkStatus.collect { isConnected ->
                isNetworkConnected.value = isConnected
                if (isConnected && waitingForNetworkConnection.value) {
                    waitingForNetworkConnection.value = false
                    player.prepare()
                    player.play()
                }
            }
        }

        combine(playerVolume, normalizeFactor) { volumeLevel, normalizationFactor ->
            volumeLevel * normalizationFactor
        }
        .collectLatest(scope) { player.volume = it }

    playerVolume.debounce(1000).collect(scope) { volume ->
      dataStore.edit { settings -> settings[PlayerVolumeKey] = volume }
    }
    currentSong.debounce(1000).collect(scope) { song ->
      updateNotification()
      if (song != null) {
        scope.launch {
          updateDiscordRPC(song)
        }
      } else {
        if (DiscordRpcManager.isReady()) {
          DiscordRpcManager.clear()
        }
      }
    }
    // Collecting this flow activates the internal map that updates lyricsProviders in LyricsHelper
    lyricsHelper.preferred.collectLatest(scope) {}
    combine(
            currentMediaMetadata.distinctUntilChangedBy { it?.id },
            dataStore.data.map { it[ShowLyricsKey] ?: false }.distinctUntilChanged(),
        ) { mediaMetadata, showLyrics ->
          mediaMetadata to showLyrics
        }
        .collectLatest(scope) { (mediaMetadata, _) ->
          if (mediaMetadata != null) {

            scope.launch(Dispatchers.IO) {
              try {

                val existingLyrics = database.lyrics(mediaMetadata.id).firstOrNull()
                val needsFetch = existingLyrics == null ||
                    existingLyrics.lyrics == LyricsEntity.LYRICS_NOT_FOUND ||
                    !lyricsTextLooksSynced(existingLyrics.lyrics)

                if (needsFetch) {
                  Timber.d("Descargando letras para ${mediaMetadata.title}")
                  val lyricsWithProvider = lyricsHelper.getLyrics(mediaMetadata)
                  val shouldUpsert = existingLyrics == null ||
                      existingLyrics.lyrics == LyricsEntity.LYRICS_NOT_FOUND ||
                      lyricsTextLooksSynced(lyricsWithProvider.lyrics)

                  if (shouldUpsert) {
                    database.query {
                      upsert(
                          LyricsEntity(
                              id = mediaMetadata.id,
                              lyrics = lyricsWithProvider.lyrics,
                              provider = lyricsWithProvider.provider,
                          ),
                      )
                    }
                  }
                }
              } catch (e: Exception) {
                Timber.e(e, "Error al obtener letras para ${mediaMetadata.title}")
              }
            }

            scope.launch(Dispatchers.IO) {
              try {
                val nextItems = getNextQueueItems(3)
                nextItems.forEach { nextItem ->
                  val nextId = nextItem.mediaId
                  val metadata = nextItem.metadata ?: return@forEach

                  val existingNext = database.lyrics(nextId).firstOrNull()
                  val needsNextFetch = existingNext == null ||
                      existingNext.lyrics == LyricsEntity.LYRICS_NOT_FOUND ||
                      !lyricsTextLooksSynced(existingNext.lyrics)

                  if (needsNextFetch) {
                    Timber.d("Precargando letras para próxima canción: ${metadata.title}")
                    try {
                      val lyricsWithProvider = lyricsHelper.getLyrics(metadata)
                      val shouldUpsert = existingNext == null ||
                          existingNext.lyrics == LyricsEntity.LYRICS_NOT_FOUND ||
                          lyricsTextLooksSynced(lyricsWithProvider.lyrics)
                      if (shouldUpsert) {
                        database.query {
                          upsert(
                              LyricsEntity(
                                  id = nextId,
                                  lyrics = lyricsWithProvider.lyrics,
                                  provider = lyricsWithProvider.provider,
                              ),
                          )
                        }
                      }
                    } catch (e: Exception) {
                      Timber.e(e, "Error precargando letras: ${e.message}")
                    }
                  }
                }
              } catch (e: Exception) {
                Timber.e(e, "Error precargando letras de canciones próximas")
              }
            }
          }
        }

    dataStore.data
        .map { it[SkipSilenceKey] ?: false }
        .distinctUntilChanged()
        .collectLatest(scope) { player.skipSilenceEnabled = it }

        dataStore.data
            .map { (it[CrossfadeDurationKey] ?: 0).coerceIn(0, 12) }
            .distinctUntilChanged()
            .collectLatest(scope) { durationSeconds ->
                crossfadeDurationSeconds.value = durationSeconds
                if (durationSeconds == 0) {
                    player.setOffloadEnabled(
                        dataStore.get(AudioOffload, false) && !videoModeController.isVideoModeActive.value,
                    )
                    resetCrossfadeState()
                } else {
                    player.setOffloadEnabled(false)
                    scheduleCrossfade()
                }
            }

        dataStore.data
            .map { it[MusicVideoPlaybackEnabledKey] ?: true }
            .distinctUntilChanged()
            .collect(scope) { enabled ->
                videoModeController.onVideoPlaybackSettingChanged(enabled)
            }

        combine(
            videoModeController.isVideoModeActive,
            videoModeController.isVideoModeResolving,
        ) { active, resolving -> active || resolving }
            .distinctUntilChanged()
            .collectLatest(scope) { active ->
                while (active && kotlinx.coroutines.currentCoroutineContext().isActive) {
                    if (this::player.isInitialized) {
                        videoAwareMediaSourceFactory.updatePlaybackPosition(player.currentPosition)
                    }
                    delay(500)
                }
            }

    combine(
            currentFormat,
            dataStore.data.map { it[AudioNormalizationKey] ?: true }.distinctUntilChanged(),
        ) { format, normalizeAudio ->
          format to normalizeAudio
        }
        .collectLatest(scope) { (format, normalizeAudio) ->
          normalizeFactor.value =
              if (normalizeAudio && format?.loudnessDb != null) {
                min(10f.pow(-format.loudnessDb.toFloat() / 20), 1f)
              } else {
                1f
              }
        }

        val screenStateFilter =
            IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_SCREEN_OFF)
            }
        registerReceiver(screenStateReceiver, screenStateFilter)

        discordRpcEnabled = dataStore.get(EnableDiscordRPCKey, true)
        dataStore.data
            .map { it[EnableDiscordRPCKey] ?: true }
            .distinctUntilChanged()
            .collect(scope) { enabled ->
                Timber.tag("DiscordSvc").i("RPC toggle: enabled=%s, isReady=%s, hasToken=%s",
                    enabled, DiscordRpcManager.isReady(), DiscordRpcManager.getAccessToken() != null)
                discordRpcEnabled = enabled
                if (enabled) {
                    if (DiscordRpcManager.isReady()) {
                        Timber.tag("DiscordSvc").i("RPC toggle: already ready, updating RPC")
                        scope.launch {
                            currentSong.value?.let { updateDiscordRPC(it) }
                        }
                    } else {
                        // Always ensure init is called first so the native lib loads
                        // and the stored token is populated into accessTokenFlow
                        scope.launch(Dispatchers.IO) {
                            if (!DiscordRpcManager.isInitialized()) {
                                Timber.tag("DiscordSvc").i("RPC toggle: initializing DiscordRpcManager")
                                DiscordRpcManager.init(this@MusicService)
                            }
                            val token = DiscordRpcManager.getAccessToken()
                            if (token != null) {
                                Timber.tag("DiscordSvc").i("RPC toggle: has stored token, ensuring connection")
                                DiscordRpcManager.ensureConnected()
                            } else {
                                Timber.tag("DiscordSvc").w("RPC toggle: enabled but no token stored")
                            }
                        }
                    }
                } else if (DiscordRpcManager.isReady()) {
                    Timber.tag("DiscordSvc").i("RPC toggle: disabled, disconnecting")
                    scope.launch(Dispatchers.IO) {
                        DiscordRpcManager.disconnect()
                    }
                }
            }

        DiscordRpcManager.accessTokenFlow.collectLatest(scope) { token ->
                Timber.tag("DiscordSvc").i("Token change: hasToken=%s, initialized=%s, authorized=%s, ready=%s, enabled=%s",
                    token != null, DiscordRpcManager.isInitialized(), DiscordRpcManager.isAuthorized(), DiscordRpcManager.isReady(), discordRpcEnabled)
                if (token == null) {
                    if (DiscordRpcManager.isReady()) {
                        Timber.tag("DiscordSvc").i("Token change: empty token, disconnecting")
                        DiscordRpcManager.disconnect()
                    }
                    return@collectLatest
                }
                if (!discordRpcEnabled) {
                    Timber.tag("DiscordSvc").i("Token change: RPC disabled, skipping reconnect")
                    return@collectLatest
                }
                if (!DiscordRpcManager.isInitialized()) {
                    Timber.tag("DiscordSvc").i("Token change: initializing")
                    DiscordRpcManager.init(this@MusicService)
                }
                if (!DiscordRpcManager.isReady()) {
                    Timber.tag("DiscordSvc").i("Token change: ensuring connection")
                    DiscordRpcManager.ensureConnected()
                } else {
                    Timber.tag("DiscordSvc").i("Token change: already ready, skipping reconnect")
                }
            }

        scope.launch {
            DiscordRpcManager.connectionStatus.collect { status ->
                val isPlayerPlaying = withContext(Dispatchers.Main) { player.isPlaying }
                Timber.tag("DiscordSvc").i("Status change: %s (discordRpcEnabled=%s, playing=%s)",
                    status, discordRpcEnabled, isPlayerPlaying)
                if (status == DiscordRpcManager.Status.Connected && discordRpcEnabled && isPlayerPlaying) {
                    currentSong.value?.let { song ->
                        Timber.tag("DiscordSvc").i("Status change: connected, updating RPC for song=%s", song.song.title)
                        updateDiscordRPC(song)
                    }
                }
            }
        }

        scope.launch {
            DiscordRpcManager.settingsChanged.collect {
                if (discordRpcEnabled && DiscordRpcManager.isReady()) {
                    Timber.tag("DiscordSvc").i("Settings changed, re-updating RPC")
                    currentSong.value?.let { song ->
                        updateDiscordRPC(song)
                    }
                }
            }
        }

    if (dataStore.get(PersistentQueueKey, true)) {
      scope.launch(Dispatchers.IO) {
        val persistedQueue =
            runCatching {
                  val file = filesDir.resolve(PERSISTENT_QUEUE_FILE)
                  if (file.exists()) {
                    val json = file.readText(Charsets.UTF_8)
                    Json.decodeFromString<PersistQueue>(json)
                  } else {
                    null
                  }
                }
                .onFailure { Timber.w(it, "Failed to restore persistent queue") }
                .getOrNull()

        val persistedAutomix =
            runCatching {
                  val file = filesDir.resolve(PERSISTENT_AUTOMIX_FILE)
                  if (file.exists()) {
                    val json = file.readText(Charsets.UTF_8)
                    Json.decodeFromString<PersistQueue>(json)
                  } else {
                    null
                  }
                }
                .onFailure { Timber.w(it, "Failed to restore persistent automix queue") }
                .getOrNull()

        withContext(Dispatchers.Main) {
          persistedQueue?.let { queue ->
            playQueue(
                queue =
                    ListQueue(
                        title = queue.title,
                        items = queue.items.map { it.toMediaItem() },
                        startIndex = queue.mediaItemIndex,
                        position = queue.position,
                    ),
                playWhenReady = false,
            )
          }

          persistedAutomix?.let { queue ->
            automixItems.value = queue.items.map { it.toMediaItem() }
          }
        }
      }
    }

    // Save queue periodically to prevent queue loss from crash or force kill
    scope.launch {
      while (isActive) {
        delay(30.seconds)
        if (dataStore.get(PersistentQueueKey, true)) {
          saveQueueToDisk()
        }
      }
    }

    // Start periodic scrobble checking
    startPeriodicScrobbleCheck()
  }

    private fun waitOnNetworkError() {
        waitingForNetworkConnection.value = true
    }

    private fun skipOnError() {
        /**
         * Auto skip to the next media item on error.
         *
         * To prevent a "runaway diesel engine" scenario, force the user to take action after
         * too many errors come up too quickly. Pause to show player "stopped" state
         */
        consecutivePlaybackErr += 2
        val nextWindowIndex = player.nextMediaItemIndex

        if (consecutivePlaybackErr <= MAX_CONSECUTIVE_ERR && nextWindowIndex != C.INDEX_UNSET) {
            player.seekTo(nextWindowIndex, C.TIME_UNSET)
            player.prepare()
            player.play()
            return
        }

        player.pause()
        consecutivePlaybackErr = 0
    }

    private fun stopOnError() {
        player.pause()
    }


    /**
   * Actualiza la configuración de LAN JAM y gestiona los ciclos de vida de servidor/cliente Llamar
   * desde MainActivity o donde se observe el JamViewModel
   *
   * @param enabled Si LAN JAM está activado
   * @param isHost Si este dispositivo es el host (servidor)
   * @param hostIp IP del host al que conectar si este dispositivo es cliente
   */
  fun updateJamSettings(enabled: Boolean, isHost: Boolean, hostIp: String) {
    if (!this::player.isInitialized) {
      return
    }

    if (enabled && !isJamEnabled) {
      val hasNetwork = isInternetAvailable(this)
      if (!hasNetwork) {
        return
      }
    }

    val currentHostIp = lanJamClient?.host ?: ""
    val shouldReconnectClient =
        isJamEnabled && !isJamHost && enabled && !isHost && currentHostIp != hostIp
    val settingsChanged =
        isJamEnabled != enabled ||
            isJamHost != isHost ||
            (!isJamHost && enabled && hostIp != currentHostIp && hostIp.isNotBlank())

    if (!settingsChanged && !shouldReconnectClient) {
      return
    }

    scope.launch {
      withContext(Dispatchers.IO) {
        if (lanJamServer != null) {
          try {
            lanJamServer?.stop()
          } catch (_: Exception) {} finally {
            lanJamServer = null
          }
        }

        if (lanJamClient != null) {
          try {
            lanJamClient?.disconnect()
          } catch (_: Exception) {} finally {
            lanJamClient = null
          }
        }
      }

      isJamEnabled = enabled
      isJamHost = isHost

      if (isJamEnabled) {
        if (isJamHost) {
          lanJamServer =
              LanJamServer(
                  onMessage = { msg ->
                    if (msg == "PING") {
                      scope.launch(Dispatchers.IO) {
                        try {
                          lanJamServer?.send("PONG")
                        } catch (_: Exception) {}
                      }
                      return@LanJamServer
                    }

                    if (!ignoreNextRemoteQueue) {
                      try {
                        val remoteQueue = LanJamQueueSync.deserializeQueue(msg)
                        ignoreNextRemoteQueue = true
                        playRemoteQueue(remoteQueue)
                      } catch (_: Exception) {}
                    } else {
                      ignoreNextRemoteQueue = false
                    }
                  },
                  onClientConnected = { clientIp, timestamp ->
                    scope.launch { saveJamConnection(clientIp, timestamp) }

                    scope.launch {
                      val isEmpty = player.mediaItems.isEmpty()
                      if (!isEmpty) {
                          // Snapshot en main para evitar accesos en hilos equivocados
                          val titleSnap = queueTitle
                          val itemsSnap = player.mediaItems
                          val currentIndexSnap = player.currentMediaItemIndex
                          val positionSnap = player.currentPosition
                          val isPlayingSnap = player.isPlaying
                          val repeatModeSnap = player.repeatMode
                          val shuffleSnap = player.shuffleModeEnabled

                        withContext(Dispatchers.IO) {
                          try {
                            val persistQueue =
                                PersistQueue(
                                    title = titleSnap,
                                    items = itemsSnap.mapNotNull { it.metadata },
                                    mediaItemIndex = currentIndexSnap,
                                    position = positionSnap,
                                )
                            val queueMessage = LanJamQueueSync.serializeQueue(persistQueue)
                            val success = lanJamServer?.sendWithRetry(queueMessage, 3) ?: 0

                            if (success > 0) {
                              Timber.tag("LanJam").d("Cola enviada al cliente nuevo correctamente")

                              delay(200)
                              val playStateCommand =
                                  LanJamCommands.serialize(
                                      LanJamCommands.Command(
                                          type =
                                              if (isPlayingSnap) LanJamCommands.CommandType.PLAY
                                              else LanJamCommands.CommandType.PAUSE))
                              lanJamServer?.sendWithRetry(playStateCommand, 2)

                              delay(100)
                              lanJamServer?.sendWithRetry(
                                  LanJamCommands.serialize(
                                      LanJamCommands.Command(
                                          type = LanJamCommands.CommandType.TOGGLE_REPEAT,
                                          repeatMode = repeatModeSnap
                                      )
                                  ),
                                  2)

                                if (shuffleSnap) {
                                delay(100)
                                lanJamServer?.sendWithRetry(
                                    LanJamCommands.serialize(
                                        LanJamCommands.Command(
                                            type = LanJamCommands.CommandType.TOGGLE_SHUFFLE)),
                                    2)
                              }
                            } else {
                              Timber.tag("LanJam")
                                  .w("No se pudo enviar cola al cliente recién conectado")
                            }
                          } catch (_: Exception) {}
                        }
                      }
                    }
                  })

          try {
            lanJamServer?.start()
          } catch (_: Exception) {}
        } else {
          if (hostIp.isBlank()) {
            return@launch
          }

          lanJamClient =
              LanJamClient(
                  hostIp,
                  onMessage = { msg ->
                    if (msg == "PONG") {
                      return@LanJamClient
                    }

                    if (LanJamCommands.isCommand(msg)) {
                      try {
                        val command = LanJamCommands.deserialize(msg)
                        command?.let {
                          scope.launch(Dispatchers.Main) {
                            when (command.type) {
                              LanJamCommands.CommandType.PLAY -> {
                                if (player.playbackState == STATE_IDLE) {
                                  player.prepare()
                                }
                                player.playWhenReady = true
                              }
                              LanJamCommands.CommandType.PAUSE -> {
                                player.playWhenReady = false
                              }
                              LanJamCommands.CommandType.NEXT -> {
                                player.seekToNext()
                                player.prepare()
                                player.playWhenReady = true
                              }
                              LanJamCommands.CommandType.PREVIOUS -> {
                                player.seekToPrevious()
                                player.prepare()
                                player.playWhenReady = true
                              }
                              LanJamCommands.CommandType.SEEK -> {
                                player.seekTo(command.position)
                              }
                              LanJamCommands.CommandType.TOGGLE_REPEAT -> {
                                player.repeatMode = command.repeatMode
                              }
                              LanJamCommands.CommandType.TOGGLE_SHUFFLE -> {
                                player.shuffleModeEnabled = !player.shuffleModeEnabled
                              }
                            }
                          }
                        }
                      } catch (_: Exception) {}
                    } else if (!ignoreNextRemoteQueue) {
                      try {
                        val remoteQueue = LanJamQueueSync.deserializeQueue(msg)
                        ignoreNextRemoteQueue = true
                        playRemoteQueue(remoteQueue)
                      } catch (_: Exception) {}
                    } else {
                      ignoreNextRemoteQueue = false
                    }
                  })

          try {
            lanJamClient?.connect()
          } catch (_: Exception) {}

          scope.launch {
            while (isJamEnabled && !isJamHost && lanJamClient != null) {
              try {
                withContext(Dispatchers.IO) {
                  if (lanJamClient?.isConnected() == true) {
                    lanJamClient?.send("PING")
                  }
                }
              } catch (_: Exception) {}

              delay(15000)
            }
          }
        }
      }
    }
  }

  private fun updateNotification() {
    val buttons = mutableListOf<CommandButton>()
    val isFavorite =
        currentSong.value?.song?.let { song ->
          if (song.isEpisode) song.inLibrary != null else song.liked
        } == true
    when (buttonType) {
      NotificationButtonType.LIKE -> {
        buttons.add(
            CommandButton.Builder()
                .setDisplayName(
                    getString(
                        if (isFavorite) {
                          R.string.action_remove_like
                        } else {
                          R.string.action_like
                        },
                    ),
                )
                .setIconResId(
                    if (isFavorite) R.drawable.favorite
                    else R.drawable.favorite_border)
                .setSessionCommand(CommandToggleLike)
                .setEnabled(currentSong.value != null)
                .build())
      }
      NotificationButtonType.CLOSE -> {
        buttons.add(
            CommandButton.Builder()
                .setDisplayName(getString(R.string.close))
                .setIconResId(R.drawable.close)
                .setSessionCommand(CommandClosePlayer)
                .setEnabled(currentSong.value != null)
                .build())
      }
    }
    buttons.add(
        CommandButton.Builder()
            .setDisplayName(
                getString(
                    when (player.repeatMode) {
                      REPEAT_MODE_OFF -> R.string.repeat_mode_off
                      REPEAT_MODE_ONE -> R.string.repeat_mode_one
                      REPEAT_MODE_ALL -> R.string.repeat_mode_all
                      else -> throw IllegalStateException()
                    },
                ),
            )
            .setIconResId(
                when (player.repeatMode) {
                  REPEAT_MODE_OFF -> R.drawable.repeat
                  REPEAT_MODE_ONE -> R.drawable.repeat_one_on
                  REPEAT_MODE_ALL -> R.drawable.repeat_on
                  else -> throw IllegalStateException()
                },
            )
            .setSessionCommand(CommandToggleRepeatMode)
            .build())

    buttons.add(
        CommandButton.Builder()
            .setDisplayName(
                getString(
                    if (player.shuffleModeEnabled) R.string.action_shuffle_off
                    else R.string.action_shuffle_on))
            .setIconResId(
                if (player.shuffleModeEnabled) R.drawable.shuffle_on else R.drawable.shuffle)
            .setSessionCommand(CommandToggleShuffle)
            .build())

    if (this::mediaSession.isInitialized) {
        mediaSession.setCustomLayout(buttons)
        showMediaNotification()
    }
  }

  private suspend fun recoverSong(
      mediaId: String,
      playbackData: YTPlayerUtils.PlaybackData? = null
  ) {
    val song = database.song(mediaId).first()
    val songEntity = song?.song
    val mediaMetadata =
        withContext(Dispatchers.Main) { player.findNextMediaItemById(mediaId)?.metadata } ?: return
      val localSourceUri =
          songEntity?.mediaStoreUri ?: songEntity?.takeIf { it.isLocal }?.downloadUri
      val localMetadata = localSourceUri?.let { loadLocalAudioMetadata(it.toUri()) }
      if (localMetadata != null && songEntity != null) {
          val localDurationSeconds =
              localMetadata.durationMs?.takeIf { it > 0 }?.div(1000L)?.toInt()
          val updatedSongEntity = songEntity.copy(
              title = songEntity.title.ifBlank { localMetadata.title ?: songEntity.title },
              artistName = songEntity.artistName ?: localMetadata.artist,
              albumName = songEntity.albumName ?: localMetadata.album,
              duration = when {
                  songEntity.duration > 0 -> songEntity.duration
                  localDurationSeconds != null && localDurationSeconds > 0 -> localDurationSeconds
                  else -> songEntity.duration
              }
          )
          if (updatedSongEntity != songEntity) {
              database.query { upsert(updatedSongEntity) }
          }
          if (playbackData == null) {
              return
          }
      }
    val duration =
        songEntity?.duration?.takeIf { it != -1 }
            ?: mediaMetadata.duration.takeIf { it != -1 }
            ?: (playbackData?.videoDetails
                    ?: YTPlayerUtils.playerResponseForMetadata(mediaId).getOrNull()?.videoDetails)
                ?.lengthSeconds
                ?.toInt()
            ?: -1
    database.query {
      if (song == null) insert(mediaMetadata.copy(duration = duration))
      else if (songEntity != null && songEntity.duration == -1) update(songEntity.copy(duration = duration))
    }
    if (!database.hasRelatedSongs(mediaId)) {
      val relatedEndpoint =
          YouTube.next(WatchEndpoint(videoId = mediaId)).getOrNull()?.relatedEndpoint ?: return
      val relatedPage = YouTube.related(relatedEndpoint).getOrNull() ?: return
      database.query {
        relatedPage.songs
            .map(SongItem::toMediaMetadata)
            .onEach(::insert)
            .map { RelatedSongMap(songId = mediaId, relatedSongId = it.id) }
            .forEach(::insert)
      }
    }
  }

    private fun loadLocalAudioMetadata(uri: Uri): LocalAudioMetadata? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(applicationContext, uri)
            LocalAudioMetadata(
                title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE),
                artist =
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                        ?: retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST),
                album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM),
                durationMs =
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                        ?.toLongOrNull(),
            )
        } catch (error: Throwable) {
            Timber.w(error, "Failed to read local audio metadata for %s", uri)
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private data class LocalAudioMetadata(
        val title: String?,
        val artist: String?,
        val album: String?,
        val durationMs: Long?,
    )

  private var playQueueJob: Job? = null

  fun playQueue(queue: Queue, playWhenReady: Boolean = true, skipJamBroadcast: Boolean = false) {
    if (!scope.isActive) scope = CoroutineScope(Dispatchers.Main) + Job()
    playQueueJob?.cancel()
    currentQueue = queue
    queueTitle = null
    player.shuffleModeEnabled = false
    val preloadedMediaItem = if (playWhenReady) queue.preloadMediaItem else null
    if (preloadedMediaItem != null) {
      player.setMediaItem(preloadedMediaItem)
      player.prepare()
      player.playWhenReady = playWhenReady
    }
    playQueueJob =
        scope.launch(SilentHandler) {
          if (preloadedMediaItem != null) {
            // Let the touch ripple, active-song highlight, and MiniPlayer render Frame 1 cleanly
            // before building and attaching the rest of the queue timeline.
            delay(16)
          }
          val initialStatus =
              withContext(Dispatchers.IO) {
                queue.getInitialStatus().filterExplicit(dataStore.get(HideExplicitKey, false))
              }
          if (!isActive || currentQueue !== queue) return@launch
          if (preloadedMediaItem != null && player.playbackState == STATE_IDLE) return@launch
          if (initialStatus.title != null) {
            queueTitle = initialStatus.title
          }
          if (initialStatus.items.isEmpty()) return@launch
          if (preloadedMediaItem != null) {
            val anchorIndex =
                resolvePreloadedAnchorIndex(
                    itemIds = initialStatus.items.map { it.mediaId },
                    requestedIndex = initialStatus.mediaItemIndex,
                    preloadedMediaId = preloadedMediaItem.mediaId,
                )
            val beforeItems =
                if (anchorIndex > 0) initialStatus.items.subList(0, anchorIndex) else emptyList()
            val afterStart = if (anchorIndex >= 0) anchorIndex + 1 else 0
            val afterItems =
                if (afterStart < initialStatus.items.size) {
                  initialStatus.items.subList(afterStart, initialStatus.items.size)
                } else {
                  emptyList()
                }

            var insertAt = 0
            for (chunk in beforeItems.chunked(QUEUE_INSERTION_CHUNK_SIZE)) {
              if (!isActive || currentQueue !== queue || player.playbackState == STATE_IDLE) return@launch
              player.addMediaItems(insertAt, chunk)
              insertAt += chunk.size
              if (beforeItems.size > QUEUE_INSERTION_CHUNK_SIZE) yield()
            }
            for (chunk in afterItems.chunked(QUEUE_INSERTION_CHUNK_SIZE)) {
              if (!isActive || currentQueue !== queue || player.playbackState == STATE_IDLE) return@launch
              player.addMediaItems(chunk)
              if (afterItems.size > QUEUE_INSERTION_CHUNK_SIZE) yield()
            }
          } else {
            player.setMediaItems(
                initialStatus.items,
                if (initialStatus.mediaItemIndex > 0) {
                  initialStatus.mediaItemIndex
                } else {
                  0
                },
                initialStatus.position,
            )
            player.prepare()
            player.playWhenReady = playWhenReady
            delay(50)
          }
          if (isJamEnabled && isJamHost && !skipJamBroadcast && currentQueue === queue) {
            val title = queueTitle
            val items = player.mediaItems.mapNotNull { it.metadata }
            val currentIndex = player.currentMediaItemIndex
            val position = player.currentPosition
            withContext(Dispatchers.IO) {
              try {
                val persistQueue =
                    PersistQueue(
                        title = title,
                        items = items,
                        mediaItemIndex = currentIndex,
                        position = position,
                    )
                lanJamServer?.sendWithRetry(LanJamQueueSync.serializeQueue(persistQueue), 2)
              } catch (_: Exception) {}
            }
          }
        }
  }

  private fun playRemoteQueue(persistQueue: PersistQueue) {
    if (persistQueue.items.isEmpty()) {
      return
    }
    val isMainThread = Thread.currentThread() == Looper.getMainLooper().thread
    try {
      val validItems =
          persistQueue.items.filter { item ->
              item.id.isNotBlank()
          }
      if (validItems.isEmpty()) {
        return
      }
      val safeStartIndex = persistQueue.mediaItemIndex.coerceIn(0, validItems.size - 1)
      val queue =
          ListQueue(
              title = persistQueue.title ?: "remote",
              items = validItems.map { it.toMediaItem() },
              startIndex = safeStartIndex,
              position = persistQueue.position.coerceAtLeast(0L))
      if (!isMainThread) {
        scope.launch(Dispatchers.Main) {
          try {
            playQueue(queue = queue, playWhenReady = false, skipJamBroadcast = true)
          } catch (_: Exception) {}
        }
      } else {
        try {
          playQueue(queue = queue, playWhenReady = false, skipJamBroadcast = true)
        } catch (_: Exception) {}
      }
    } catch (e: Exception) {
      reportException(e)
    }
  }

  fun getAutomix(playlistId: String) {
    if (dataStore[SimilarContent] == true) {
      scope.launch(SilentHandler) {
        YouTube.next(WatchEndpoint(playlistId = playlistId)).onSuccess {
          YouTube.next(WatchEndpoint(playlistId = it.endpoint.playlistId)).onSuccess {
            automixItems.value = it.items.map { song -> song.toMediaItem() }
          }
        }
      }
    }
  }

  fun addToQueueAutomix(
      item: MediaItem,
      position: Int,
  ) {
    automixItems.value = automixItems.value.toMutableList().apply { removeAt(position) }
    addToQueue(listOf(item))
  }

  fun playNextAutomix(
      item: MediaItem,
      position: Int,
  ) {
    automixItems.value = automixItems.value.toMutableList().apply { removeAt(position) }
    playNext(listOf(item))
  }

  fun clearAutomix() {
    filesDir.resolve(PERSISTENT_QUEUE_FILE).delete()
    automixItems.value = emptyList()
  }

  fun playNext(items: List<MediaItem>) {
      val insertIndex = if (player.mediaItemCount == 0) 0 else player.currentMediaItemIndex + 1
      player.addMediaItems(insertIndex, items)
    player.prepare()

      // Si hay una sesión de Cast activa, agregar también al Cast
      if (castPlayer != null && mediaSession.player === castPlayer) {
          scope.launch(Dispatchers.IO) {
              try {
                  val castItems = items.mapNotNull { it.toCastMediaItem() }
                  if (castItems.isNotEmpty()) {
                      withContext(Dispatchers.Main) {
                          val castInsertIndex =
                              if (castPlayer?.mediaItemCount == 0) 0 else castPlayer?.currentMediaItemIndex?.plus(
                                  1
                              ) ?: 0
                          castPlayer?.addMediaItems(castInsertIndex, castItems)
                      }
                      // Cast log eliminado
                  }
              } catch (e: Exception) {
                  // Cast log eliminado
              }
          }
      }
    
    if (isJamEnabled && isJamHost) {
      val title = queueTitle
      scope.launch {
        delay(50)
        val allItems = player.mediaItems.mapNotNull { it.metadata }
        val currentIndex = player.currentMediaItemIndex
        val position = player.currentPosition
        withContext(Dispatchers.IO) {
          try {
            val persistQueue =
                PersistQueue(
                    title = title,
                    items = allItems,
                    mediaItemIndex = currentIndex,
                    position = position,
                )
            lanJamServer?.send(LanJamQueueSync.serializeQueue(persistQueue))
          } catch (_: Exception) {}
        }
      }
    }
  }

  fun addToQueue(items: List<MediaItem>) {
    player.addMediaItems(items)
    player.prepare()

      // Si hay una sesión de Cast activa, agregar también al Cast
      if (castPlayer != null && mediaSession.player === castPlayer) {
          scope.launch(Dispatchers.IO) {
              try {
                  val castItems = items.mapNotNull { it.toCastMediaItem() }
                  if (castItems.isNotEmpty()) {
                      withContext(Dispatchers.Main) {
                          castPlayer?.addMediaItems(castItems)
                      }
                  }
              } catch (e: Exception) {
              }
          }
      }
    
    if (isJamEnabled && isJamHost) {
      val title = queueTitle
      val allItems = player.mediaItems.mapNotNull { it.metadata }
      val currentIndex = player.currentMediaItemIndex
      val position = player.currentPosition
      scope.launch {
        delay(50)
        withContext(Dispatchers.IO) {
          try {
            val persistQueue =
                PersistQueue(
                    title = title,
                    items = allItems,
                    mediaItemIndex = currentIndex,
                    position = position,
                )
            lanJamServer?.send(LanJamQueueSync.serializeQueue(persistQueue))
          } catch (_: Exception) {}
        }
      }
    }
  }

  private fun toggleLibrary() {
    database.query { currentSong.value?.let { update(it.song.toggleLibrary()) } }
  }

  @RequiresApi(Build.VERSION_CODES.O)
  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    if (shouldPromoteForegroundOnStartCommand(intent?.action)) {
      showMediaNotification(forceForeground = true)
    }

    if (intent?.action == null) {
      return super.onStartCommand(intent, flags, startId)
    }

    when (intent.action) {
      ACTION_DOWNLOAD_LYRICS -> {
        val songId = intent.getStringExtra(EXTRA_SONG_ID)
        if (songId != null) {
          scope.launch { downloadLyricsForSong(songId) }
        }
      }
      "com.anitail.music.action.UPDATE_WIDGET" -> {
        sendWidgetUpdateBroadcast()
      }
      ACTION_PLAY_PAUSE -> {
        val wasPlaying = player.isPlaying

        if (wasPlaying) {
          player.pause()
        } else {
          player.play()
        }

        sendWidgetUpdateBroadcast()
        showMediaNotification()
      }
      ACTION_NEXT -> {
        player.seekToNext()
        player.playWhenReady = true
        showMediaNotification()
      }
      ACTION_PREV -> {
        player.seekToPrevious()
        player.playWhenReady = true
        showMediaNotification()
      }
      "com.anitail.music.action.TOGGLE_LIKE" -> {
        toggleLike()
        showMediaNotification()
      }
      "com.anitail.music.action.CLOSE_PLAYER" -> {
        closePlayer()
      }
    }

    return super.onStartCommand(intent, flags, startId)
  }

  @Volatile
  private var notificationChannelCreated = false

  private fun ensureForegroundChannelExists() {
    if (notificationChannelCreated) return
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
      val channel =
          NotificationChannel(
              CHANNEL_ID,
              getString(R.string.music_player),
              NotificationManager.IMPORTANCE_LOW,
          ).apply {
            setShowBadge(false)
            description = getString(R.string.music_player)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setSound(null, null)
            enableVibration(false)
          }
      notificationManager.createNotificationChannel(channel)
    }
    notificationChannelCreated = true
  }

  private data class PostedNotificationSnapshot(
      val title: String,
      val artist: String,
      val isPlaying: Boolean,
      val isFavorite: Boolean,
      val artworkGenerationId: Int,
      val inForeground: Boolean,
  )

  private var isForegroundService = false
  private var lastArtworkBitmap: Bitmap? = null
  private var lastArtworkUrl: String? = null
  private var lastPostedNotification: PostedNotificationSnapshot? = null
  private var artworkJob: Job? = null
  private var idleForegroundCleanupJob: Job? = null

  private val openAppPendingIntent: PendingIntent by lazy {
    PendingIntent.getActivity(
        this,
        0,
        Intent(this, MainActivity::class.java).apply {
          flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        },
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
  }

  private val prevPendingIntent: PendingIntent by lazy {
    PendingIntent.getService(
        this,
        1,
        Intent(this, MusicService::class.java).apply { action = ACTION_PREV },
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
  }

  private val playPausePendingIntent: PendingIntent by lazy {
    PendingIntent.getService(
        this,
        2,
        Intent(this, MusicService::class.java).apply { action = ACTION_PLAY_PAUSE },
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
  }

  private val nextPendingIntent: PendingIntent by lazy {
    PendingIntent.getService(
        this,
        3,
        Intent(this, MusicService::class.java).apply { action = ACTION_NEXT },
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
  }

  private val closePendingIntent: PendingIntent by lazy {
    PendingIntent.getService(
        this,
        4,
        Intent(this, MusicService::class.java).apply { action = "com.anitail.music.action.CLOSE_PLAYER" },
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
  }

  private val likePendingIntent: PendingIntent by lazy {
    PendingIntent.getService(
        this,
        5,
        Intent(this, MusicService::class.java).apply { action = "com.anitail.music.action.TOGGLE_LIKE" },
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
  }

  private fun buildForegroundBootstrapNotification(): Notification {
    ensureForegroundChannelExists()
    val builder = NotificationCompat.Builder(this, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_ani)
        .setContentTitle(getString(R.string.music_player))
        .setContentIntent(openAppPendingIntent)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setPriority(NotificationCompat.PRIORITY_LOW)
        .setSilent(true)
        .setOnlyAlertOnce(true)
    if (this::mediaSession.isInitialized) {
      builder.setStyle(MediaStyleNotificationHelper.MediaStyle(mediaSession))
    }
    return builder.build()
  }

  private fun scheduleIdleForegroundCleanup() {
    idleForegroundCleanupJob?.cancel()
    idleForegroundCleanupJob = scope.launch {
      delay(2_000L)
      if (
          this@MusicService::player.isInitialized &&
          player.playbackState == STATE_IDLE &&
          !player.playWhenReady &&
          isForegroundService
      ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
          stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
          @Suppress("DEPRECATION")
          stopForeground(true)
        }
        isForegroundService = false
        lastPostedNotification = null
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        notificationManager?.cancel(NOTIFICATION_ID)
      }
    }
  }

  private fun showMediaNotification(forceForeground: Boolean = false) {
    if (!this::player.isInitialized || !this::mediaSession.isInitialized) {
      if (forceForeground) {
        if (startForegroundSafely(buildForegroundBootstrapNotification())) {
          isForegroundService = true
        }
        scheduleIdleForegroundCleanup()
      }
      return
    }

    if (player.playbackState == STATE_IDLE) {
      if (forceForeground) {
        ensureForegroundChannelExists()
        val bootstrapNotification = buildForegroundBootstrapNotification()
        if (startForegroundSafely(bootstrapNotification)) {
          isForegroundService = true
        }
        lastPostedNotification = null
        scheduleIdleForegroundCleanup()
        return
      }

      idleForegroundCleanupJob?.cancel()
      val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
      notificationManager?.cancel(NOTIFICATION_ID)
      lastPostedNotification = null
      if (isForegroundService) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
          stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
          @Suppress("DEPRECATION")
          stopForeground(true)
        }
        isForegroundService = false
      }
      return
    }

    idleForegroundCleanupJob?.cancel()
    ensureForegroundChannelExists()

    val currentMetadata = player.currentMetadata ?: currentMediaMetadata.value
    val title = currentMetadata?.title?.takeIf { it.isNotBlank() }
        ?: currentSong.value?.song?.title
        ?: getString(R.string.music_player)
    val artist = currentMetadata?.artistName
        ?: currentSong.value?.song?.artistName
        ?: currentSong.value?.artists?.joinToString { it.name }
        ?: ""
    val artworkUrl = currentSong.value?.song?.thumbnailUrl
        ?: currentMetadata?.thumbnailUrl
        ?: player.currentMediaItem?.mediaMetadata?.artworkUri?.toString()

    val isPlaying = player.playWhenReady &&
        (player.playbackState == Player.STATE_READY || player.playbackState == Player.STATE_BUFFERING)

    val matchingArtwork = if (artworkUrl != null && artworkUrl == lastArtworkUrl) lastArtworkBitmap else null
    buildAndPostNotification(title, artist, isPlaying, matchingArtwork, forceForeground = forceForeground)

    if (!artworkUrl.isNullOrBlank() && artworkUrl != lastArtworkUrl) {
      artworkJob?.cancel()
      artworkJob = scope.launch(Dispatchers.IO) {
        val bitmap = runCatching {
          val request = ImageRequest.Builder(this@MusicService)
              .data(artworkUrl)
              .size(512, 512)
              .allowHardware(false)
              .build()
          (imageLoader.execute(request).drawable as? BitmapDrawable)?.bitmap
        }.getOrNull()

        if (bitmap != null && isActive) {
          lastArtworkBitmap = bitmap
          lastArtworkUrl = artworkUrl
          withContext(Dispatchers.Main) {
            if (this@MusicService::player.isInitialized) {
              val currentIsPlaying = player.playWhenReady &&
                  (player.playbackState == Player.STATE_READY || player.playbackState == Player.STATE_BUFFERING)
              buildAndPostNotification(title, artist, currentIsPlaying, bitmap)
            }
          }
        }
      }
    }
  }

  private fun buildAndPostNotification(
      title: String,
      artist: String,
      isPlaying: Boolean,
      artwork: Bitmap?,
      forceForeground: Boolean = false,
  ) {
    val isFavorite = currentSong.value?.song?.let { song ->
      if (song.isEpisode) song.inLibrary != null else song.liked
    } == true

    val validArtwork = artwork?.takeIf { !it.isRecycled }
    val needsForeground = isPlaying || forceForeground
    val targetInForeground = isForegroundService || needsForeground
    val snapshot =
        PostedNotificationSnapshot(
            title = title,
            artist = artist,
            isPlaying = isPlaying,
            isFavorite = isFavorite,
            artworkGenerationId = validArtwork?.generationId ?: 0,
            inForeground = targetInForeground,
        )
    if (!forceForeground && snapshot == lastPostedNotification) {
      return
    }

    val builder = NotificationCompat.Builder(this, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_ani)
        .setContentTitle(title)
        .setContentText(artist)
        .setContentIntent(openAppPendingIntent)
        .setDeleteIntent(closePendingIntent)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setPriority(NotificationCompat.PRIORITY_LOW)
        .setOngoing(isPlaying)
        .setSilent(true)
        .setOnlyAlertOnce(true)
        .setStyle(
            MediaStyleNotificationHelper.MediaStyle(mediaSession)
                .setShowActionsInCompactView(0, 1, 2)
        )

    if (validArtwork != null) {
      builder.setLargeIcon(validArtwork)
    }

    // Action 0: Previous
    builder.addAction(R.drawable.skip_previous, getString(R.string.previous), prevPendingIntent)

    // Action 1: Play / Pause
    if (isPlaying) {
      builder.addAction(R.drawable.pause, getString(R.string.pause), playPausePendingIntent)
    } else {
      builder.addAction(R.drawable.play, getString(R.string.play), playPausePendingIntent)
    }

    // Action 2: Next
    builder.addAction(R.drawable.skip_next, getString(R.string.next), nextPendingIntent)

    // Action 3: Like
    builder.addAction(
        if (isFavorite) R.drawable.favorite else R.drawable.favorite_border,
        getString(if (isFavorite) R.string.action_remove_like else R.string.action_like),
        likePendingIntent
    )

    val notification = builder.build()
    val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager

    if (needsForeground && (!isForegroundService || forceForeground)) {
      if (startForegroundSafely(notification)) {
        isForegroundService = true
      } else {
        notificationManager?.notify(NOTIFICATION_ID, notification)
      }
    } else {
      notificationManager?.notify(NOTIFICATION_ID, notification)
    }
    lastPostedNotification = snapshot.copy(inForeground = isForegroundService)
  }

  private fun startForegroundSafely(
      notification: Notification,
      stopOnFailure: Boolean = false,
  ): Boolean =
      try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          startForeground(
              NOTIFICATION_ID,
              notification,
              ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
          )
        } else {
          startForeground(NOTIFICATION_ID, notification)
        }
        true
      } catch (e: Exception) {
        Timber.w(e, "Failed to startForeground in MusicService")
        if (stopOnFailure) {
          stopSelf()
        }
        false
      }

  private fun ensureForegroundBootstrap() {
    ensureForegroundChannelExists()
    showMediaNotification()
  }

  fun toggleLike() {
    database.query {
      currentSong.value?.let {
        val song = it.song.toggleLike()
        update(song)
        if (!song.isEpisode) {
          syncUtils.likeSong(song)
        }

        // Check if auto-download on like is enabled and the song is now liked
        if (dataStore.get(AutoDownloadOnLikeKey, false) &&
            song.liked &&
            !song.isEpisode &&
            !song.isLocal &&
            !song.id.startsWith("LOCAL_")
        ) {
          // Trigger download for the liked song using metadata-capable format when available
            scope.launch(Dispatchers.IO) {
              downloadUtil.downloadToMediaStoreWithMetadataPreference(it)
            }

          // Download lyrics if auto-download lyrics is enabled
          if (dataStore.get(AutoDownloadLyricsKey, false)) {
            scope.launch { downloadLyricsForSong(song.id) }
          }
        }
      }
    }
  }

  /** Downloads lyrics for a specific song */
  suspend fun downloadLyricsForSong(songId: String) {
    val mediaMetadata = database.song(songId).firstOrNull()?.toMediaMetadata() ?: return
    val existing = database.lyrics(songId).firstOrNull()
    val needsFetch = existing == null ||
        existing.lyrics == LyricsEntity.LYRICS_NOT_FOUND ||
        !lyricsTextLooksSynced(existing.lyrics)
    if (needsFetch) {
      val lyricsWithProvider = lyricsHelper.getLyrics(mediaMetadata)
      val shouldUpsert = existing == null ||
          existing.lyrics == LyricsEntity.LYRICS_NOT_FOUND ||
          lyricsTextLooksSynced(lyricsWithProvider.lyrics)
      if (shouldUpsert) {
        database.query {
          upsert(
              LyricsEntity(
                  id = songId,
                  lyrics = lyricsWithProvider.lyrics,
                  provider = lyricsWithProvider.provider,
              ),
          )
        }
      }
    }
  }

  private fun openAudioEffectSession() {
    if (isAudioEffectSessionOpened) return
    isAudioEffectSessionOpened = true
    val sessionId = player.audioSessionId
    ioScope.launch {
      sendBroadcast(
          Intent(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION).apply {
            putExtra(AudioEffect.EXTRA_AUDIO_SESSION, sessionId)
            putExtra(AudioEffect.EXTRA_PACKAGE_NAME, packageName)
            putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
          },
      )
    }
  }

  private fun closeAudioEffectSession() {
    if (!isAudioEffectSessionOpened) return
    isAudioEffectSessionOpened = false
    val sessionId = player.audioSessionId
    ioScope.launch {
      sendBroadcast(
          Intent(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION).apply {
            putExtra(AudioEffect.EXTRA_AUDIO_SESSION, sessionId)
            putExtra(AudioEffect.EXTRA_PACKAGE_NAME, packageName)
          },
      )
    }
  }

  override fun onMediaItemTransition(
      mediaItem: MediaItem?,
      reason: Int,
  ) {
      if (videoModeController.isCommittingTransition) {
          return
      }
      if (!isCrossfading) {
          resetCrossfadeState()
      }
      videoModeController.onTrackTransition(mediaItem?.metadata)

    if (dataStore.get(AutoLoadMoreKey, true) &&
        reason != Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT &&
        player.mediaItemCount - player.currentMediaItemIndex <= 5 &&
        currentQueue.hasNextPage()) {
      scope.launch(SilentHandler) {
        val mediaItems =
            currentQueue.nextPage().filterExplicit(dataStore.get(HideExplicitKey, false))
        if (player.playbackState != STATE_IDLE) {
            player.addMediaItems(mediaItems.drop(1))
        }
      }
    }
      scheduleCrossfade()
  }

  private fun sendWidgetUpdateBroadcast() {
    if (Looper.myLooper() != Looper.getMainLooper()) {
      scope.launch(Dispatchers.Main) { sendWidgetUpdateBroadcast() }
      return
    }

      // Throttle: evita emitir demasiadas actualizaciones seguidas
      val now = android.os.SystemClock.uptimeMillis()
      if (now - lastWidgetUpdateAt < WIDGET_UPDATE_THROTTLE_MS) {
          return
      }
      lastWidgetUpdateAt = now

    sendWidgetUpdateInternal()
  }

  private fun sendWidgetUpdateInternal() {
    if (Looper.myLooper() != Looper.getMainLooper()) {
      scope.launch(Dispatchers.Main) { sendWidgetUpdateInternal() }
      return
    }

    val meta = currentMediaMetadata.value
    val song = currentSong.value
    val isPlaying = player.isPlaying
    val songTitle = meta?.title ?: song?.song?.title ?: ""

    var artistName = meta?.artistName ?: song?.song?.artistName ?: ""

    if (artistName.isBlank() && meta?.artists?.isNotEmpty() == true) {
      artistName = meta.artists.joinToString(", ") { it.name }
    }

    val mediaId = meta?.id ?: song?.song?.id ?: ""
  val coverUrl = meta?.thumbnailUrl ?: song?.thumbnailUrl ?: ""
    val defaultColor = com.anitail.music.ui.theme.DefaultThemeColor.toArgb()
    val staticCache = widgetStaticCache
    val canReuseStaticCache =
        staticCache != null &&
            staticCache.mediaId == mediaId &&
            staticCache.coverUrl == coverUrl

    if (canReuseStaticCache) {
      val cachedStatic = staticCache
      scope.launch(Dispatchers.IO) {
        sendWidgetBroadcast(
            songTitle,
            artistName,
            isPlaying,
            cachedStatic.themeColor,
            coverUrl,
            cachedStatic.dominantColor)
      }
      return
    }

    scope.launch(Dispatchers.IO) {
      val dominantColor = resolveWidgetDominantColor(coverUrl, defaultColor)
      val refreshedStaticCache =
          WidgetStaticCache(
              mediaId = mediaId,
              coverUrl = coverUrl,
              themeColor = dominantColor,
              dominantColor = dominantColor)

      widgetStaticCache = refreshedStaticCache
      sendWidgetBroadcast(
          songTitle,
          artistName,
          isPlaying,
          refreshedStaticCache.themeColor,
          coverUrl,
          refreshedStaticCache.dominantColor)
    }
  }

  private suspend fun resolveWidgetDominantColor(coverUrl: String, defaultColor: Int): Int {
    if (coverUrl.isBlank()) {
      return defaultColor
    }

    return try {
      val request =
          coil.request.ImageRequest.Builder(this@MusicService)
              .data(coverUrl)
              .allowHardware(false)
              .build()
      val result = widgetImageLoader.execute(request)
      val bitmap =
          (result.drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap ?: return defaultColor

      try {
        val palette =
            androidx.palette.graphics.Palette.Builder(bitmap).maximumColorCount(32).generate()
        palette.vibrantSwatch?.rgb
            ?: palette.mutedSwatch?.rgb
            ?: palette.darkVibrantSwatch?.rgb
            ?: palette.darkMutedSwatch?.rgb
            ?: defaultColor
      } catch (_: Exception) {
        defaultColor
      }
    } catch (_: Exception) {
      defaultColor
    }
  }

  private suspend fun sendWidgetBroadcast(
      songTitle: String,
      artistName: String,
      isPlaying: Boolean,
      themeColor: Int,
      coverUrl: String,
      dominantColor: Int
  ) {
    val finalArtistName = artistName.ifBlank { getString(R.string.unknown_artist) }
    val (duration, position) =
        withContext(Dispatchers.Main) {
          player.duration.coerceAtLeast(1L) to player.currentPosition.coerceAtLeast(0L)
        }
    val progress = ((position.toFloat() / duration.toFloat()) * 100).toInt().coerceIn(0, 100)
    val widgetProviders =
        listOf(
            com.anitail.music.ui.component.MusicWidgetProvider::class.java,
            MusicOrbWidgetProvider::class.java,
        )

    widgetProviders.forEach { widgetProvider ->
      val intent =
          Intent(ACTION_WIDGET_UPDATE).apply {
            component = ComponentName(this@MusicService, widgetProvider)
            putExtra(EXTRA_WIDGET_SONG_TITLE, songTitle)
            putExtra(EXTRA_WIDGET_ARTIST, finalArtistName)
            putExtra(EXTRA_WIDGET_IS_PLAYING, isPlaying)
            putExtra(EXTRA_WIDGET_THEME_COLOR, themeColor)
            putExtra(EXTRA_WIDGET_COVER_URL, coverUrl)
            putExtra(EXTRA_WIDGET_DOMINANT_COLOR, dominantColor)
            putExtra(EXTRA_WIDGET_PROGRESS, progress)
            putExtra(EXTRA_WIDGET_CURRENT_POSITION, position)
            putExtra(EXTRA_WIDGET_DURATION, duration)
            addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES)
            addCategory(Intent.CATEGORY_DEFAULT)
          }

      try {
        sendBroadcast(intent)
      } catch (_: Exception) {}
    }
  }

  override fun onPlaybackStateChanged(
      @Player.State playbackState: Int,
  ) {
    if (playbackState == STATE_IDLE) {
      val recoveringVideoError =
          player.playerError != null &&
              this::videoModeController.isInitialized &&
              (videoModeController.isVideoModeActive.value || videoModeController.isVideoModeResolving.value)
      if (!recoveringVideoError) {
        currentQueue = EmptyQueue
        player.shuffleModeEnabled = false
        queueTitle = null
      }
    }
  }

  override fun onEvents(
      player: Player,
      events: Player.Events,
  ) {
    if (events.containsAny(EVENT_TIMELINE_CHANGED) && isJamEnabled && isJamHost) {
      if (!ignoreNextRemoteQueue) {

        scope.launch(Dispatchers.Main) {
          delay(100)
          syncQueueWithClients()
        }
      }
    }

    if (events.containsAny(
        Player.EVENT_PLAYBACK_STATE_CHANGED, Player.EVENT_PLAY_WHEN_READY_CHANGED)) {
        if (this::videoModeController.isInitialized && videoModeController.isVideoModeActive.value) {
          val shouldSuspendSabr = player.playbackState == STATE_READY && !player.playWhenReady
          if (shouldSuspendSabr) {
            videoAwareMediaSourceFactory.suspendSabrProducers()
          } else {
            videoAwareMediaSourceFactory.resumeSabrProducers(player.currentPosition)
          }
        }
        scheduleCrossfade()
      val isBufferingOrReady =
          player.playbackState == Player.STATE_BUFFERING || player.playbackState == STATE_READY
      if (isBufferingOrReady && player.playWhenReady) {
        openAudioEffectSession()

        if (isJamEnabled && isJamHost) {
          sendJamCommand(LanJamCommands.CommandType.PLAY)
        }
      } else {
        closeAudioEffectSession()

        if (isJamEnabled && isJamHost && !player.playWhenReady) {
          sendJamCommand(LanJamCommands.CommandType.PAUSE)
        }
      }
      val isPlayingNow = player.isPlaying
      val hasDuration = player.duration > 0
      scope.launch(Dispatchers.Main) {
        delay(50)
        sendWidgetUpdateBroadcast()
        if (isPlayingNow && hasDuration) {
          startPeriodicWidgetUpdates()
            if (scrobbleCheckJob?.isActive != true) {
                startPeriodicScrobbleCheck()
            }
        } else {
            if (!isCrossfadeTransitionActive()) {
                resetCrossfadeState()
            }
          stopPeriodicWidgetUpdates()
          stopPeriodicScrobbleCheck()
        }
      }
    }
    if (events.containsAny(EVENT_TIMELINE_CHANGED, EVENT_POSITION_DISCONTINUITY)) {
      currentMediaMetadata.value = player.currentMetadata
      currentSong.value?.let { song -> lastFmService.updateNowPlaying(song) }

      scope.launch(Dispatchers.Main) {
        delay(100)
        sendWidgetUpdateBroadcast()
      }
    }

    if (events.contains(Player.EVENT_MEDIA_ITEM_TRANSITION)) {
      player.currentMediaItem?.mediaId?.let { songRetryCount.remove(it) }
    }

    if (events.containsAny(
        Player.EVENT_PLAYBACK_STATE_CHANGED,
        Player.EVENT_PLAY_WHEN_READY_CHANGED,
        Player.EVENT_MEDIA_ITEM_TRANSITION,
        Player.EVENT_IS_PLAYING_CHANGED,
    )) {
      if (this::mediaSession.isInitialized) {
        showMediaNotification()
      }
    }

    if (events.contains(Player.EVENT_IS_PLAYING_CHANGED) && discordRpcEnabled) {
      currentSong.value?.let { song ->
        scope.launch {
          updateDiscordRPC(song)
        }
      }
    }
  }

  override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
    updateNotification()
    if (shuffleModeEnabled) {
      val shuffledIndices = IntArray(player.mediaItemCount) { it }
      shuffledIndices.shuffle()
      shuffledIndices[shuffledIndices.indexOf(player.currentMediaItemIndex)] = shuffledIndices[0]
      shuffledIndices[0] = player.currentMediaItemIndex
        player.shuffleOrder = DefaultShuffleOrder(shuffledIndices, System.currentTimeMillis())
    }

    if (isJamEnabled && isJamHost) {
      sendJamCommand(LanJamCommands.CommandType.TOGGLE_SHUFFLE)
    }
  }

  override fun onRepeatModeChanged(repeatMode: Int) {
    updateNotification()
    scope.launch { dataStore.edit { settings -> settings[RepeatModeKey] = repeatMode } }

    if (isJamEnabled && isJamHost) {
      sendJamCommand(
          commandType = LanJamCommands.CommandType.TOGGLE_REPEAT, repeatMode = repeatMode)
    }
  }

  private val songRetryCount = java.util.concurrent.ConcurrentHashMap<String, Int>()
  private var retryJob: Job? = null
  private val MAX_RETRY_PER_SONG = 3
  private val RETRY_DELAY_MS = 300L

  private fun getHttpResponseCode(error: PlaybackException): Int? {
      var cause: Throwable? = error.cause
      while (cause != null) {
          if (cause is HttpDataSource.InvalidResponseCodeException) {
              return cause.responseCode
          }
          cause = cause.cause
      }
      return null
  }

  private fun isExpiredUrlError(error: PlaybackException): Boolean {
      val responseCode = getHttpResponseCode(error)
      return responseCode == 403 || responseCode == 410
  }

  private fun handleExpiredUrlError(mediaId: String?, failedStreamClient: String?) {
      if (mediaId == null) {
          stopOnError()
          return
      }

      val retryCount = songRetryCount[mediaId] ?: 0
      if (retryCount >= MAX_RETRY_PER_SONG) {
          Timber.tag("MusicService").w("Song $mediaId reached retry limit for expired URL error")
          songRetryCount.remove(mediaId)
          if (dataStore.get(AutoSkipNextOnErrorKey, false)) {
              skipOnError()
          } else {
              stopOnError()
          }
          return
      }
      songRetryCount[mediaId] = retryCount + 1

      StreamUrlCache.invalidate(mediaId)
      streamUrlCache.remove(mediaId)
      if (failedStreamClient != null) {
          InnerTubeXPlayer.markStreamClientFailed(mediaId, failedStreamClient)
      }
      if (failedStreamClient == "WEB_REMIX") {
          YTPlayerUtils.markWebRemixFailed(mediaId)
      }
      Timber.tag("MusicService").d("Cleared cached URL for $mediaId after 403/410 error (client=$failedStreamClient)")

      scope.launch(Dispatchers.IO) {
          InnerTubeXPlayer.refreshAfterStreamRejection()
          if (CipherDeobfuscator.onStreamRejected()) {
              Timber.tag("MusicService").d("Player config changed after stream rejection -> restoring WEB_REMIX")
              YTPlayerUtils.clearWebRemixFailures()
          }
      }

      val retryPosition = player.currentPosition
      val retryIndex = player.currentMediaItemIndex
      val retryPlayWhenReady = player.playWhenReady
      retryJob?.cancel()
      retryJob = scope.launch(Dispatchers.Main) {
          delay(RETRY_DELAY_MS)
          if (player.currentMediaItem?.mediaId != mediaId ||
              player.currentMediaItemIndex != retryIndex
          ) {
              Timber.tag("MusicService").d("Skipping stale retry for $mediaId")
              return@launch
          }
          retryJob = null
          player.seekTo(retryIndex, retryPosition)
          player.prepare()
          if (retryPlayWhenReady) {
              player.play()
          }
          Timber.tag("MusicService").d("Retrying playback for $mediaId after expired URL error")
      }
  }

  private fun isNetworkConnectionError(error: PlaybackException): Boolean {
      if (error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED) {
          return true
      }
      val visited = mutableSetOf<Throwable>()
      var cause: Throwable? = error
      while (cause != null && visited.add(cause)) {
          if (cause is PlaybackException &&
              cause.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED
          ) {
              return true
          }
          if (cause is UnknownHostException ||
              cause is ConnectException ||
              cause is NoRouteToHostException
          ) {
              return true
          }
          cause = cause.cause
      }
      return false
  }

  override fun onPlayerError(error: PlaybackException) {
      val mediaId = player.currentMediaItem?.mediaId
      val failedStreamClient = mediaId?.let { StreamUrlCache.clientName(it) }

      Timber.tag("MusicService").w(error, "Player error occurred for $mediaId: errorCode=${error.errorCode}, message=${error.message}")

      if (!isNetworkConnected.value || isNetworkConnectionError(error)) {
          waitOnNetworkError()
          return
      }

      if (this::videoModeController.isInitialized &&
          (videoModeController.isVideoModeActive.value || videoModeController.isVideoModeResolving.value)
      ) {
          videoModeController.handlePlaybackError(error)
          return
      }

      if (isExpiredUrlError(error)) {
          Timber.tag("MusicService").d("Expired/Forbidden URL (403/410) detected, refreshing stream URL for $mediaId")
          handleExpiredUrlError(mediaId, failedStreamClient)
          return
      }

      if (dataStore.get(AutoSkipNextOnErrorKey, false)) {
          skipOnError()
      } else {
          stopOnError()
      }
  }

    override fun onPositionDiscontinuity(
        oldPosition: Player.PositionInfo,
        newPosition: Player.PositionInfo,
        reason: Int,
    ) {
        if (reason == Player.DISCONTINUITY_REASON_SEEK ||
            reason == Player.DISCONTINUITY_REASON_SEEK_ADJUSTMENT
        ) {
            videoAwareMediaSourceFactory.beginPlaybackSeek(newPosition.positionMs)
            videoAwareMediaSourceFactory.endPlaybackSeek(newPosition.positionMs)
            if (this::videoModeController.isInitialized &&
                (videoModeController.isVideoModeActive.value || videoModeController.isVideoModeResolving.value)
            ) {
                videoAwareMediaSourceFactory.resumeSabrProducers(newPosition.positionMs)
            }
            if (reason == Player.DISCONTINUITY_REASON_SEEK) {
                scheduleCrossfade()
            }
        }
    }

    private fun scheduleCrossfade() {
        crossfadeTriggerJob?.cancel()
        crossfadeTriggerJob = null

        if (this::videoModeController.isInitialized &&
            (videoModeController.isVideoModeActive.value || videoModeController.isVideoModeResolving.value)
        ) {
            return
        }

        val durationMs = crossfadeDurationSeconds.value * 1_000L
        if (durationMs <= 0L) return
        if (mediaSession.player !== player) return
        if (isCrossfading || crossfadeJob?.isActive == true || secondaryPlayer != null) return
        if (!player.playWhenReady || player.playbackState != STATE_READY) return
        if (!player.hasNextMediaItem() && player.repeatMode != REPEAT_MODE_ONE) return
        if (player.duration == C.TIME_UNSET || player.duration <= durationMs) return

        val delayMs = (player.duration - durationMs - player.currentPosition).coerceAtLeast(0L)
        if (delayMs <= 0L) return
        val targetMediaId = player.currentMediaItem?.mediaId

        crossfadeTriggerJob =
            scope.launch {
                delay(delayMs)
                if (!isActive) return@launch
                if (mediaSession.player !== player || !player.isPlaying) return@launch
                if (player.currentMediaItem?.mediaId != targetMediaId) return@launch
                if (sleepTimer.pauseWhenSongEnd) return@launch
                startCrossfade()
            }
    }

    private fun startCrossfade() {
        if (isCrossfading || secondaryPlayer != null) return

        val currentPlayer = player
        val targetIndex =
            if (currentPlayer.repeatMode == REPEAT_MODE_ONE) {
                currentPlayer.currentMediaItemIndex
            } else {
                currentPlayer.nextMediaItemIndex
            }
        if (targetIndex == C.INDEX_UNSET) return

        val nextPlayer = buildCrossfadeSecondaryPlayer()
        secondaryPlayer = nextPlayer
        nextPlayer.addListener(secondaryPlayerListener)

        val queueItems = mutableListOf<MediaItem>()
        for (index in 0 until currentPlayer.mediaItemCount) {
            queueItems.add(currentPlayer.getMediaItemAt(index))
        }

        nextPlayer.setMediaItems(queueItems)
        nextPlayer.seekTo(targetIndex, 0L)
        nextPlayer.volume = 0f
        nextPlayer.repeatMode = currentPlayer.repeatMode
        nextPlayer.shuffleModeEnabled = currentPlayer.shuffleModeEnabled
        nextPlayer.prepare()
        nextPlayer.playWhenReady = true

        performCrossfadeSwap()
    }

    private fun performCrossfadeSwap() {
        val nextPlayer = secondaryPlayer ?: return
        val currentPlayer = player
        isCrossfading = true
        crossfadeTriggerJob?.cancel()
        crossfadeTriggerJob = null

        fadingPlayer = currentPlayer
        player = nextPlayer
        _playerFlow.value = player
        secondaryPlayer = null

        fadingPlayer?.removeListener(this)
        fadingPlayer?.removeListener(sleepTimer)

        nextPlayer.addListener(
            object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    if (isCrossfading && fadingPlayer != null) {
                        if (isPlaying) fadingPlayer?.play() else fadingPlayer?.pause()
                    } else {
                        nextPlayer.removeListener(this)
                    }
                }
            },
        )

        nextPlayer.removeListener(secondaryPlayerListener)
        nextPlayer.addListener(this)
        nextPlayer.addListener(sleepTimer)
        nextPlayer.addAnalyticsListener(PlaybackStatsListener(false, this@MusicService))
        sleepTimer.player = nextPlayer

        try {
            (mediaSession as MediaSession).player = nextPlayer
        } catch (error: Exception) {
            Timber.w(error, "Failed to swap MediaSession player during crossfade")
            cleanupCrossfade()
            return
        }

        crossfadeJob?.cancel()
        crossfadeJob =
            scope.launch {
                val transitionMs =
                    (crossfadeDurationSeconds.value * 1_000L).coerceAtLeast(
                        CROSSFADE_MIN_DURATION_MS
                    )
                val stepTimeMs =
                    (transitionMs / CROSSFADE_STEPS).coerceAtLeast(CROSSFADE_STEP_INTERVAL_MS)
                val baseVolume = (playerVolume.value * normalizeFactor.value).coerceIn(0f, 1f)

                for (step in 0..CROSSFADE_STEPS) {
                    if (!isActive) break
                    while (!player.isPlaying && isActive) {
                        delay(CROSSFADE_PAUSED_POLL_INTERVAL_MS)
                    }

                    val progress = step / CROSSFADE_STEPS.toFloat()
                    val fadeIn = 1f - (1f - progress) * (1f - progress)
                    val fadeOut = (1f - progress) * (1f - progress)
                    try {
                        player.volume = (baseVolume * fadeIn).coerceIn(0f, 1f)
                        fadingPlayer?.volume = (baseVolume * fadeOut).coerceIn(0f, 1f)
                    } catch (error: Exception) {
                        Timber.w(error, "Crossfade step failed")
                        break
                    }

                    delay(stepTimeMs)
                }

                runCatching {
                    fadingPlayer?.volume = 0f
                    player.volume = (playerVolume.value * normalizeFactor.value).coerceIn(0f, 1f)
                }
                    .onFailure { Timber.w(it, "Crossfade final volume normalization failed") }

                cleanupCrossfade()
            }
    }

    private fun buildCrossfadeSecondaryPlayer(): ExoPlayer {
        return ExoPlayer.Builder(this)
            .setMediaSourceFactory(createMediaSourceFactory())
            .setRenderersFactory(createRenderersFactory())
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                true,
            )
            .setSeekBackIncrementMs(5_000L)
            .setSeekForwardIncrementMs(5_000L)
            .build()
            .apply {
                setOffloadEnabled(false)
                volume = 0f
            }
    }

    private fun cleanupCrossfade() {
        runCatching { fadingPlayer?.stop() }
        runCatching { fadingPlayer?.clearMediaItems() }
        runCatching { fadingPlayer?.release() }
        fadingPlayer = null
        isCrossfading = false
        crossfadeJob = null
        scheduleCrossfade()
    }

    private fun isCrossfadeTransitionActive(): Boolean {
        return isCrossfading ||
                crossfadeJob?.isActive == true ||
                crossfadeTriggerJob?.isActive == true ||
                secondaryPlayer != null
    }

    private fun resetCrossfadeState() {
        val hadActiveCrossfadeResources =
            isCrossfading ||
                crossfadeTriggerJob != null ||
                crossfadeJob != null ||
                secondaryPlayer != null ||
                fadingPlayer != null
        if (!hadActiveCrossfadeResources) return

        crossfadeTriggerJob?.cancel()
        crossfadeTriggerJob = null
        crossfadeJob?.cancel()
        crossfadeJob = null
        isCrossfading = false

        runCatching {
            secondaryPlayer?.removeListener(secondaryPlayerListener)
            secondaryPlayer?.stop()
            secondaryPlayer?.clearMediaItems()
            secondaryPlayer?.release()
        }
            .onFailure { Timber.w(it, "Failed to release pending secondary player") }
        secondaryPlayer = null

        runCatching {
            fadingPlayer?.stop()
            fadingPlayer?.clearMediaItems()
            fadingPlayer?.release()
        }
            .onFailure { Timber.w(it, "Failed to release fading player") }
        fadingPlayer = null

        runCatching {
            if (this::player.isInitialized) {
                player.volume = (playerVolume.value * normalizeFactor.value).coerceIn(0f, 1f)
            }
        }
            .onFailure {
                Timber.w(
                    it,
                    "Failed to restore base player volume after crossfade reset"
                )
            }
    }

    private fun createCacheDataSource(): CacheDataSource.Factory =
        CacheDataSource
            .Factory()
            .setCache(downloadCache)
            .setFlags(FLAG_IGNORE_CACHE_ON_ERROR)
            .setUpstreamDataSourceFactory(
                CacheDataSource
                    .Factory()
                    .setCache(playerCache)
                    .setFlags(FLAG_IGNORE_CACHE_ON_ERROR)
                    .setUpstreamDataSourceFactory(
                        DefaultDataSource.Factory(
                            this,
                            OkHttpDataSource.Factory(directOkHttpClient)
                                .setUserAgent(YouTubeClient.USER_AGENT_WEB),
                        ),
                    ).setCacheWriteDataSinkFactory(null),
            )

  private fun createDataSourceFactory(): DataSource.Factory {
    return ResolvingDataSource.Factory(createCacheDataSource()) { dataSpec ->
      val mediaId = dataSpec.key ?: error("No media id")
        // Check local URIs first (local playback)
        val song = database.getSongByIdBlocking(mediaId)
        val localUri =
            when {
                song?.song?.mediaStoreUri != null -> song.song.mediaStoreUri
                song?.song?.isLocal == true && song.song.downloadUri != null -> song.song.downloadUri
                else -> null
            }
        if (localUri != null) {
            Timber.d("Playing local media from URI: $localUri")
            scope.launch(Dispatchers.IO) { recoverSong(mediaId) }
            return@Factory dataSpec.withUri(localUri.toUri())
        }

        // Check if cached and validate cache content exists
        val isCached = downloadCache.isCached(
          mediaId, dataSpec.position, if (dataSpec.length >= 0) dataSpec.length else 1) ||
                playerCache.isCached(mediaId, dataSpec.position, CHUNK_LENGTH)

        if (isCached) {
            Timber.d("Cache hit for $mediaId")
            // Try to get a valid streaming URL from cache first
            val cachedStream = StreamUrlCache.get(mediaId)
            if (cachedStream != null) {
                scope.launch(Dispatchers.IO) { recoverSong(mediaId) }
                return@Factory dataSpec
                    .withUri(cachedStream.url.toUri())
                    .withRequestHeaders(dataSpec.httpRequestHeaders + cachedStream.requestHeaders)
            }

            // If no URL in memory cache, get it from YouTube
            // CacheDataSource will still use cached data when available
            // This ensures we always have a valid HTTP URL to fallback to
            Timber.d("No cached URL for $mediaId, fetching from YouTube")
        } else {
            // Check URL cache before making API call
            StreamUrlCache.get(mediaId)?.let { cached ->
                scope.launch(Dispatchers.IO) { recoverSong(mediaId) }
                return@Factory dataSpec
                    .withUri(cached.url.toUri())
                    .withRequestHeaders(dataSpec.httpRequestHeaders + cached.requestHeaders)
            }
        }

        // Fetch streaming URL from YouTube
        val playbackData = fetchPlaybackDataBlocking(mediaId)

      if (playbackData == null) {
        throw PlaybackException(
            getString(R.string.error_unknown), null, PlaybackException.ERROR_CODE_REMOTE_ERROR)
      }

        val format = playbackData.format

        database.query {
            upsert(
                FormatEntity(
                    id = mediaId,
                    itag = format.itag,
                    mimeType = format.mimeType.split(";")[0],
                    codecs = format.mimeType.split("codecs=")[1].removeSurrounding("\""),
                    bitrate = format.bitrate,
                    sampleRate = format.audioSampleRate,
                    contentLength = format.contentLength ?: 0L,
                    loudnessDb = playbackData.audioConfig?.loudnessDb,
                    playbackUrl = playbackData.playbackTracking?.videostatsPlaybackUrl?.baseUrl
                )
            )
        }
        scope.launch(Dispatchers.IO) { recoverSong(mediaId, playbackData) }

        val streamUrl = playbackData.streamUrl
        streamUrlCache[mediaId] =
            StreamInfo(
                url = streamUrl,
                mimeType = format.mimeType.split(";").firstOrNull() ?: format.mimeType,
                expiry = System.currentTimeMillis() + (playbackData.streamExpiresInSeconds * 1000L),
            )

        return@Factory dataSpec.withUri(streamUrl.toUri())
            .subrange(dataSpec.uriPositionOffset, CHUNK_LENGTH)
            .withRequestHeaders(dataSpec.httpRequestHeaders + playbackData.streamHeaders)
    }
  }

    @SuppressLint("NewApi")
    private fun fetchPlaybackDataBlocking(mediaId: String): YTPlayerUtils.PlaybackData? {
        val future = CompletableFuture<YTPlayerUtils.PlaybackData?>()
        ioScope.launch {
            val data =
                YTPlayerUtils.playerResponseForPlayback(
                    mediaId,
                    audioQuality = audioQuality,
                    connectivityManager = connectivityManager,
                ).getOrNull()
            future.complete(data)
        }
        return try {
            future.get(15, TimeUnit.SECONDS)
        } catch (_: Exception) {
            null
        }
    }

  private fun createMediaSourceFactory() = videoAwareMediaSourceFactory

  private fun createRenderersFactory() =
      object : DefaultRenderersFactory(this) {
        private val equalizerProcessor = CustomEqualizerAudioProcessor().also {
            equalizerService.addAudioProcessor(it)
        }

        override fun buildAudioSink(
            context: Context,
            enableFloatOutput: Boolean,
            enableAudioTrackPlaybackParams: Boolean,
        ) =
            DefaultAudioSink.Builder(this@MusicService)
                .setEnableFloatOutput(enableFloatOutput)
                .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                .setAudioProcessorChain(
                    DefaultAudioSink.DefaultAudioProcessorChain(
                        arrayOf(equalizerProcessor),
                        SilenceSkippingAudioProcessor(2_000_000, 20_000, 256),
                        SonicAudioProcessor(),
                    ),
                )
                .build()
      }.setEnableDecoderFallback(true)

  override fun onPlaybackStatsReady(
      eventTime: AnalyticsListener.EventTime,
      playbackStats: PlaybackStats,
  ) {
    val mediaItem = eventTime.timeline.getWindow(eventTime.windowIndex, Timeline.Window()).mediaItem

    // History tracking (original logic)
    if (playbackStats.totalPlayTimeMs >=
        (if ((dataStore.get(HistoryDuration, 30f)) == 0f) 0f
        else dataStore.get(HistoryDuration, 30f).times(1000f)) &&
        !dataStore.get(PauseListenHistoryKey, false)) {
      database.query {
        incrementTotalPlayTime(mediaItem.mediaId, playbackStats.totalPlayTimeMs)
        try {
          insert(
              Event(
                  songId = mediaItem.mediaId,
                  timestamp = LocalDateTime.now(),
                  playTime = playbackStats.totalPlayTimeMs,
              ),
          )
        } catch (_: SQLException) {}
      }
    }

    CoroutineScope(Dispatchers.IO).launch {
      val playbackUrl =
          database.format(mediaItem.mediaId).first()?.playbackUrl
              ?: YTPlayerUtils.playerResponseForMetadata(mediaItem.mediaId, null)
                  .getOrNull()
                  ?.playbackTracking
                  ?.videostatsPlaybackUrl
                  ?.baseUrl
      playbackUrl?.let {
        YouTube.registerPlayback(null, playbackUrl).onFailure { reportException(it) }
      }
    }
  }

  private fun saveQueueToDisk() {
    if (player.playbackState == STATE_IDLE) {
      filesDir.resolve(PERSISTENT_AUTOMIX_FILE).delete()
      filesDir.resolve(PERSISTENT_QUEUE_FILE).delete()
      return
    }
      // Capturar snapshot rápido en main y escribir en IO
      scope.launch(Dispatchers.Default) {
          val snapshot = withContext(Dispatchers.Main.immediate) {
              Pair(
                  PersistQueue(
                      title = queueTitle,
                      items = player.mediaItems.mapNotNull { it.metadata },
                      mediaItemIndex = player.currentMediaItemIndex,
                      position = player.currentPosition,
                  ),
                  PersistQueue(
                      title = "automix",
                      items = automixItems.value.mapNotNull { it.metadata },
                      mediaItemIndex = 0,
                      position = 0,
                  ),
        )
          }
          withContext(Dispatchers.IO) {
              runCatching {
                  val json = Json.encodeToString(snapshot.first)
                  filesDir.resolve(PERSISTENT_QUEUE_FILE).writeText(json, Charsets.UTF_8)
              }
                  .onFailure { reportException(it) }
              runCatching {
                  val json = Json.encodeToString(snapshot.second)
                  filesDir.resolve(PERSISTENT_AUTOMIX_FILE).writeText(json, Charsets.UTF_8)
              }
                  .onFailure { reportException(it) }
          }
      }
  }

  override fun onDestroy() {
      isRunning = false
      try {
          castPlayer?.release()
      } catch (_: Exception) {
      }
      resetCrossfadeState()
    widgetStaticCache = null
    stopPeriodicWidgetUpdates()
    widgetUpdateJob?.cancel()
    idleForegroundCleanupJob?.cancel()
    stopPeriodicScrobbleCheck()

    if (dataStore.get(PersistentQueueKey, true)) {
      saveQueueToDisk()
    }
      DiscordRpcManager.disconnect()

    // Cancel all coroutines before releasing the player to prevent
    // accessing the player after it has been released.
    if (this::videoModeController.isInitialized) {
        videoModeController.release()
    }
    scope.cancel()

    if (this::mediaSession.isInitialized) {
        removeSession(mediaSession)
        mediaSession.release()
    }
    player.removeListener(this)
    player.removeListener(sleepTimer)
    player.release()
    instance = null

       try {
           unregisterReceiver(screenStateReceiver)
       } catch (_: IllegalArgumentException) {}
       super.onDestroy()
  }

  override fun onBind(intent: Intent?) = super.onBind(intent) ?: binder

  override fun onTaskRemoved(rootIntent: Intent?) {
    super.onTaskRemoved(rootIntent)
    if (!player.playWhenReady) {
      stopSelf()
    }
  }

  override fun onGetSession(controllerInfo: MediaSession.ControllerInfo) = mediaSession

  override fun onUpdateNotification(session: MediaSession, startForeground: Boolean) {
    showMediaNotification(forceForeground = startForeground)
  }

  inner class MusicBinder : Binder() {
    val service: MusicService
      get() = this@MusicService
  }

  companion object {
    const val ROOT = "root"
    // --- Widget Broadcast constants ---
    const val ACTION_WIDGET_UPDATE = "com.anitail.music.widget.ACTION_WIDGET_UPDATE"
    const val EXTRA_WIDGET_SONG_TITLE = "com.anitail.music.widget.EXTRA_WIDGET_SONG_TITLE"
    const val EXTRA_WIDGET_ARTIST = "com.anitail.music.widget.EXTRA_WIDGET_ARTIST"
    const val EXTRA_WIDGET_IS_PLAYING = "com.anitail.music.widget.IS_PLAYING"
    const val EXTRA_WIDGET_THEME_COLOR = "com.anitail.music.widget.THEME_COLOR"
    const val EXTRA_WIDGET_COVER_URL = "com.anitail.music.widget.COVER_URL"
    const val EXTRA_WIDGET_DOMINANT_COLOR = "com.anitail.music.widget.DOMINANT_COLOR"
    const val EXTRA_WIDGET_PROGRESS = "com.anitail.music.widget.PROGRESS"
    const val EXTRA_WIDGET_CURRENT_POSITION = "com.anitail.music.widget.CURRENT_POSITION"
    const val EXTRA_WIDGET_DURATION = "com.anitail.music.widget.DURATION"
    const val SONG = "song"
    const val ARTIST = "artist"
    const val ALBUM = "album"
    const val PLAYLIST = "playlist"

    const val CHANNEL_ID = "anitail_playback_channel"
    const val NOTIFICATION_ID = 1001
    const val ERROR_CODE_NO_STREAM = 1000001
    const val CHUNK_LENGTH = 512 * 1024L
    const val PERSISTENT_QUEUE_FILE = "persistent_queue.data"
    const val PERSISTENT_AUTOMIX_FILE = "persistent_automix.data"
      const val MAX_CONSECUTIVE_ERR = 5
      const val WIDGET_UPDATE_THROTTLE_MS = 300L
      const val WIDGET_PERIODIC_UPDATE_MS = 1000L
      const val CROSSFADE_MIN_DURATION_MS = 350L
      const val CROSSFADE_STEP_INTERVAL_MS = 50L
      const val CROSSFADE_PAUSED_POLL_INTERVAL_MS = 100L
      const val CROSSFADE_STEPS = 20


      // Constants for lyrics download action
    const val ACTION_DOWNLOAD_LYRICS = "com.anitail.music.action.DOWNLOAD_LYRICS"
    const val EXTRA_SONG_ID = "com.anitail.music.extra.SONG_ID"
    // Static instance to access the service from callbacks
    var instance: MusicService? = null
      private set
    @Volatile
    var isRunning: Boolean = false
      private set
  }

  /**
   * Closes the player when the X button is clicked either from the miniplayer or notification Stops
   * playback, saves state, and cleans up resources
   */
  fun closePlayer() {
    if (!this::player.isInitialized) return
    player.pause()
      resetCrossfadeState()
    if (this::videoModeController.isInitialized) {
        videoModeController.clearVideoMode(resetViewerPreference = false)
    }
    videoAwareMediaSourceFactory.releaseAll()
    widgetStaticCache = null

    if (dataStore.get(PersistentQueueKey, true)) {
      saveQueueToDisk()
    }

    player.stop()
    player.clearMediaItems()
    currentQueue = EmptyQueue
    queueTitle = null
    currentMediaMetadata.value = null
      DiscordRpcManager.disconnect()

    if (isAudioEffectSessionOpened) {
      closeAudioEffectSession()
    }

    idleForegroundCleanupJob?.cancel()
    val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
    notificationManager?.cancel(NOTIFICATION_ID)
    lastPostedNotification = null
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
      stopForeground(STOP_FOREGROUND_REMOVE)
    } else {
      @Suppress("DEPRECATION")
      stopForeground(true)
    }
    isForegroundService = false

    mediaSession.setCustomLayout(emptyList())
    stopSelf()
  }

    /**
     * Attempt to cast the current queue to an available Cast session. This uses Media3 CastPlayer.
     * If no session is active, this is a no-op.
     */
    private var originalItemsBeforeCast: List<MediaItem>? = null
    val isCastPreparing = MutableStateFlow(false)

    /**
     * Obtiene (y cachea) la URL de stream directa para un mediaId. Devuelve null si falla.
     */
    private suspend fun getStreamInfo(mediaId: String): StreamInfo? = withContext(Dispatchers.IO) {
        streamUrlCache[mediaId]?.takeIf { it.expiry > System.currentTimeMillis() }
            ?.let { return@withContext it }
        val playbackData = YTPlayerUtils.playerResponseForPlayback(
            mediaId,
            audioQuality = audioQuality,
            connectivityManager = connectivityManager,
        ).getOrNull() ?: return@withContext null
        val info = StreamInfo(
            url = playbackData.streamUrl,
            mimeType = playbackData.format.mimeType.split(";").firstOrNull()
                ?: playbackData.format.mimeType,
            expiry = System.currentTimeMillis() + (playbackData.streamExpiresInSeconds * 1000L)
        )
        streamUrlCache[mediaId] = info
        info
    }

    /** Convierte MediaItem local (con uri = id) en uno con uri remota reproducible por Chromecast */
    private suspend fun MediaItem.toCastMediaItem(): MediaItem? {
        val md = metadata ?: run {
            // Cast log eliminado
            return null
        }

        try {
            val info = getStreamInfo(md.id) ?: return null
            return MediaItem.Builder()
                .setMediaId(md.id)
                .setUri(info.url)
                .setCustomCacheKey(md.id)
                .setMimeType(info.mimeType)
                .setTag(md)
                .setMediaMetadata(
                    androidx.media3.common.MediaMetadata.Builder()
                        .setTitle(md.title)
                        .setSubtitle(md.artistName ?: md.artists.joinToString { it.name })
                        .setArtist(md.artistName ?: md.artists.joinToString { it.name })
                        .setArtworkUri(md.thumbnailUrl?.toUri())
                        .setAlbumTitle(md.album?.title)
                        .setMediaType(androidx.media3.common.MediaMetadata.MEDIA_TYPE_MUSIC)
                        .build()
                )
                .build()
        } catch (e: Exception) {
            // Cast log eliminado
            return null
        }
    }

    fun castCurrentToDevice() {
        try {
            // Verificar si Cast está disponible antes de proceder
            val castContext =
                com.anitail.music.utils.GooglePlayServicesUtils.getCastContextOrNull(this)
                    ?: return
            castContext.sessionManager.currentCastSession ?: return
            if (castPlayer == null) {
                castPlayer = CastPlayer(castContext)
            }
            if (mediaSession.player === castPlayer) return

            if (isCastPreparing.value) {
                return
            }
            if (this::videoModeController.isInitialized) {
                videoModeController.clearVideoMode(resetViewerPreference = false)
            }
            isCastPreparing.value = true
            // Capturar estado del player en el hilo principal sin bloqueo
            val (itemsSnapshot, originalIndex, currentPos) =
                if (Looper.myLooper() == Looper.getMainLooper()) {
                    val items = (0 until player.mediaItemCount).map { player.getMediaItemAt(it) }
                    val currentIndex = player.currentMediaItemIndex.coerceAtLeast(0)
                    Triple(
                        items,
                        currentIndex,
                        player.currentPosition
                    )
                } else {
                    // Evitar runBlocking en el hilo principal - usar withContext en su lugar
                    scope.launch(Dispatchers.Main) {
                        val items =
                            (0 until player.mediaItemCount).map { player.getMediaItemAt(it) }
                        val snapshot = Triple(
                            items,
                            player.currentMediaItemIndex.coerceAtLeast(0),
                            player.currentPosition
                        )
                        // Continuar procesamiento en background
                        startCastWithSnapshot(snapshot)
                    }
                    return
                }
            if (itemsSnapshot.isEmpty()) return
            startCastWithSnapshot(Triple(itemsSnapshot, originalIndex, currentPos))
        } catch (_: Exception) {
        }
    }

    private fun startCastWithSnapshot(snapshot: Triple<List<MediaItem>, Int, Long>) {
        val (itemsSnapshot, originalIndex, currentPos) = snapshot

            scope.launch(Dispatchers.IO) {
                try {
                    // 1. Preparar SOLO la canción actual
                    val currentLocal = itemsSnapshot.getOrNull(originalIndex)
                    val currentCast = currentLocal?.toCastMediaItem()
                    if (currentCast == null) {
                        withContext(Dispatchers.Main) { isCastPreparing.value = false }
                        return@launch
                    }
                    withContext(Dispatchers.Main) {
                        try {
                            originalItemsBeforeCast = itemsSnapshot
                            castPlayer?.setMediaItems(
                                listOf(currentCast), /* startIndex */
                                0,
                                currentPos
                            )
                            castPlayer?.prepare()
                            castPlayer?.play()
                            // Cambiar a cast y pausar local
                            player.pause()
                            castPlayer?.let { mediaSession.setPlayer(it) }
                            updateNotification()
                        } catch (e: Exception) {
                            // Cast log eliminado
                            mediaSession.setPlayer(player)
                            isCastPreparing.value = false
                            return@withContext
                        } finally {
                            // Liberar el estado de preparación sólo respecto a la pista inicial
                            isCastPreparing.value = false
                        }
                    }

                    // 2. Rellenar resto de la cola en background manteniendo orden original
                    val after = (originalIndex + 1 until itemsSnapshot.size).toList()
                    val before =
                        (0 until originalIndex).toList() // se añadirán al principio en orden inverso

                    // Información de preparación de cola de Cast omitida

                    // Preparar listas en background y añadir en lotes en Main
                    val castAfter = mutableListOf<MediaItem>()
                    for (idx in after) {
                        if (!isActive) break
                        val castItem = itemsSnapshot[idx].toCastMediaItem()
                        if (castItem != null) {
                            castAfter.add(castItem)
                        }
                    }
                    val castBefore = mutableListOf<MediaItem>()
                    for (idx in before) { // en orden natural 0..originalIndex-1
                        if (!isActive) break
                        val castItem = itemsSnapshot[idx].toCastMediaItem()
                        if (castItem != null) {
                            castBefore.add(castItem)
                        }
                    }


                    // Diagnosticar metadatos antes de agregar al Cast Player
                    // Diagnóstico de preagregado eliminado
                    
                    withContext(Dispatchers.Main) {
                        if (castAfter.isNotEmpty()) {
                            castPlayer?.addMediaItems(castAfter)

                            // Verificar metadatos después de agregar
                            // Verificación de post-agregado eliminada
                        }
                        if (castBefore.isNotEmpty()) {
                            castPlayer?.addMediaItems(0, castBefore)

                            // Verificar metadatos después de agregar al inicio
                            // Verificación de post-agregado eliminada
                        }

                        // Verificar el total final después de todas las operaciones
                        // Resumen de cola remoto eliminado
                    }
                } catch (e: Exception) {
                    // Cast log eliminado
                }
            }
    }

    /** Optional helper to return playback to local device after cast session ends */
    fun returnToLocalPlayback() {
        try {
            if (Looper.myLooper() != Looper.getMainLooper()) {
                scope.launch(Dispatchers.Main) { returnToLocalPlayback() }
                return
            }
            if (castPlayer == null) return
            val usingCast = mediaSession.player === castPlayer
            if (!usingCast) return
            val index = castPlayer?.currentMediaItemIndex?.takeIf { it >= 0 } ?: 0
            val pos = castPlayer?.currentPosition ?: 0L
            castPlayer?.pause()
            val restoreItems = originalItemsBeforeCast ?: player.mediaItems
            player.setMediaItems(restoreItems, index, pos)
            mediaSession.setPlayer(player)
            player.prepare()
            player.play()
            updateNotification()
        } catch (e: Exception) {
            // Cast log eliminado
        }
    }

  /** Starts periodic widget updates to show song progress */
  private fun startPeriodicWidgetUpdates() {
      if (Looper.myLooper() != Looper.getMainLooper()) {
      scope.launch(Dispatchers.Main) { startPeriodicWidgetUpdates() }
      return
    }

    widgetUpdateJob?.cancel()

    widgetUpdateJob =
        scope.launch(Dispatchers.Main) {
          try {
            while (isActive) {
              if (player.isPlaying && player.playbackState == STATE_READY) {
                sendWidgetUpdateBroadcast()
              }
                delay(WIDGET_PERIODIC_UPDATE_MS)
            }
          } catch (_: Exception) {}
        }
  }

  /** Stops periodic widget updates */
  private fun stopPeriodicWidgetUpdates() {
    widgetUpdateJob?.cancel()
    widgetUpdateJob = null
  }

  private suspend fun saveJamConnection(clientIp: String, timestamp: String) {
    dataStore.edit { preferences ->
      val existingHistory = preferences[JamConnectionHistoryKey] ?: ""
      val newEntry = "$clientIp|$timestamp"

      val historyEntries = existingHistory.split(";").filter { it.isNotEmpty() }.toMutableList()

      historyEntries.add(0, newEntry)

      val trimmedHistory = historyEntries.take(30).joinToString(";")
      preferences[JamConnectionHistoryKey] = trimmedHistory
    }
  }

  /**
   * Envía un comando de control de reproducción a los clientes JAM
   *
   * @param commandType Tipo de comando a enviar
   * @param position Posición de reproducción (para SEEK)
   * @param repeatMode Modo de repetición (para TOGGLE_REPEAT)
   */
  internal fun sendJamCommand(
      commandType: LanJamCommands.CommandType,
      position: Long = 0,
      repeatMode: Int = 0
  ) {
    if (!isJamEnabled || !isJamHost) {
      return
    }

    scope.launch(Dispatchers.IO) {
      try {
        val command =
            LanJamCommands.Command(type = commandType, position = position, repeatMode = repeatMode)
        val commandMessage = LanJamCommands.serialize(command)

        lanJamServer?.sendWithRetry(commandMessage, 2) ?: 0
      } catch (_: Exception) {}
    }
  }

  /**
   * Función utilitaria para sincronizar la cola actual con los clientes JAM Se debe llamar después
   * de cualquier modificación a la cola (eliminar, reorganizar, etc.)
   */

  fun syncQueueWithClients() {
    if (!isJamEnabled || !isJamHost || player.mediaItemCount == 0) {
      return
    }

      scope.launch(Dispatchers.Default) {
      try {
          data class QueueSnapshot(
              val title: String?,
              val items: List<MediaItem>,
              val index: Int,
              val position: Long,
          )
          // Captura mínima en el hilo principal
          val snap = withContext(Dispatchers.Main.immediate) {
              QueueSnapshot(
                  title = queueTitle,
                  items = player.mediaItems,
                  index = player.currentMediaItemIndex,
                  position = player.currentPosition,
              )
          }
          // Trabajo pesado fuera de main
          val mapped = snap.items.mapNotNull { it.metadata }
        val persistQueue =
            PersistQueue(
                title = snap.title,
                items = mapped,
                mediaItemIndex = snap.index,
                position = snap.position,
            )
        val queueMessage = LanJamQueueSync.serializeQueue(persistQueue)
          withContext(Dispatchers.IO) { lanJamServer?.sendWithRetry(queueMessage, 2) ?: 0 }
      } catch (_: Exception) {}
    }
  }

  private suspend fun updateDiscordRPC(song: Song) {
      if (!discordRpcEnabled) return
      if (!DiscordRpcManager.isReady()) {
          if (!DiscordRpcManager.isInitialized()) {
              withContext(Dispatchers.IO) {
                  DiscordRpcManager.init(this@MusicService)
              }
          }
          if (DiscordRpcManager.getAccessToken() != null) {
              DiscordRpcManager.ensureConnected()
          }
          return
      }

      try {
          // Snapshot player state on the main thread (ExoPlayer requirement)
          val (isPlaying, duration, currentPosition) = withContext(Dispatchers.Main) {
              Triple(player.isPlaying, player.duration, player.currentPosition)
          }

          val advancedMode = dataStore.get(DiscordAdvancedModeKey, false)
          val activityTypeStr = dataStore.get(DiscordActivityTypeKey, DiscordDefaults.ACTIVITY_TYPE)
          val activityType = activityTypeStr.toIntOrNull() ?: DiscordDefaults.ACTIVITY_TYPE_LISTENING.toInt()
          val activityName = dataStore.get(DiscordActivityNameKey, DiscordDefaults.ACTIVITY_NAME)
          val stateTemplate = dataStore.get(DiscordStateTemplateKey, DiscordDefaults.STATE_TEMPLATE)
          val detailsTemplate = dataStore.get(DiscordDetailsTemplateKey, DiscordDefaults.DETAILS_TEMPLATE)
          val btn1Enabled = dataStore.get(DiscordButton1EnabledKey, true)
          val btn1Label = dataStore.get(DiscordButton1LabelKey, DiscordDefaults.BUTTON1_LABEL)
          val btn1Url = dataStore.get(DiscordButton1UrlKey, DiscordDefaults.BUTTON1_URL_TEMPLATE)
          val btn2Enabled = dataStore.get(DiscordButton2EnabledKey, true)
          val btn2Label = dataStore.get(DiscordButton2LabelKey, DiscordDefaults.BUTTON2_LABEL)
          val btn2Url = dataStore.get(DiscordButton2UrlKey, DiscordDefaults.BUTTON2_URL)
          val userStatus = dataStore.get(DiscordUserStatusKey, DiscordDefaults.USER_STATUS)

          val primaryArtist = song.artists.firstOrNull()?.name ?: song.song.artistName ?: ""
          val albumTitle = song.album?.title
          val artistThumbnail = song.artists.firstOrNull()?.thumbnailUrl

          val startTimestamp = if (isPlaying) System.currentTimeMillis() / 1000L else 0L
          val endTimestamp = if (isPlaying && duration > 0) {
              (System.currentTimeMillis() + (duration - currentPosition)) / 1000L
          } else {
              0L
          }

          val activity = DiscordActivityBuilder.build(
              song = song,
              artistName = primaryArtist,
              albumName = albumTitle,
              artistThumbnail = artistThumbnail,
              songTitle = song.song.title,
              startTimestamp = startTimestamp,
              endTimestamp = if (endTimestamp > 0) endTimestamp else null,
              advancedMode = advancedMode,
              activityType = activityType,
              activityName = activityName,
              stateTemplate = stateTemplate,
              detailsTemplate = detailsTemplate,
              btn1Enabled = btn1Enabled,
              btn1Label = btn1Label,
              btn1Url = btn1Url,
              btn2Enabled = btn2Enabled,
              btn2Label = btn2Label,
              btn2Url = btn2Url
          )

          DiscordRpcManager.setActivity(activity)

          val statusType = when (userStatus) {
              "idle" -> DiscordRpcManager.StatusType.Idle
              "dnd" -> DiscordRpcManager.StatusType.Dnd
              else -> DiscordRpcManager.StatusType.Online
          }
          DiscordRpcManager.setOnlineStatus(statusType)
      } catch (e: Exception) {
          Timber.tag("DiscordSvc").e(e, "Error updating Discord RPC")
      }
  }



    private suspend fun getNextQueueItems(count: Int): List<MediaItem> =
        withContext(Dispatchers.Main) {
            val result = mutableListOf<MediaItem>()
            val currentIndex = player.currentMediaItemIndex
            val totalItems = player.mediaItemCount

            for (i in 1..count) {
                val nextIndex = currentIndex + i
                if (nextIndex < totalItems) {
                    player.getMediaItemAt(nextIndex).let { result.add(it) }
                }
            }

            result
        }

    /** Starts periodic scrobble checking during playbook */
  private fun startPeriodicScrobbleCheck() {
    if (Looper.myLooper() != Looper.getMainLooper()) {
      scope.launch(Dispatchers.Main) { startPeriodicScrobbleCheck() }
      return
    }

        // Solo crear un nuevo job si no hay uno activo
        if (scrobbleCheckJob?.isActive == true) {
            Timber.d("🔄 Scrobble check job already running, skipping")
            return
        }

    scrobbleCheckJob?.cancel()
        Timber.d("🎵 Starting scrobble check loop")
    scrobbleCheckJob =
        scope.launch(Dispatchers.Main) {
          try {
            while (isActive) {
              if (player.isPlaying && player.playbackState == STATE_READY) {
                checkAndScrobbleIfNeeded()
              }
              delay(5000) // Check every 5 seconds
            }
          } catch (e: Exception) {
            Timber.e(e, "Error in scrobble check loop")
          } finally {
              Timber.d("🛑 Scrobble check loop ended")
          }
        }
  }

  /** Stops periodic scrobble checking */
  private fun stopPeriodicScrobbleCheck() {
    scrobbleCheckJob?.cancel()
    scrobbleCheckJob = null
  }
  /** Checks if current song should be scrobbled and scrobbles if needed */

  private fun checkAndScrobbleIfNeeded() {
      if (Looper.myLooper() != Looper.getMainLooper()) {
          scope.launch(Dispatchers.Main) { checkAndScrobbleIfNeeded() }
          return
      }

    currentSong.value?.let { song ->
      val currentPosition = player.currentPosition
      val songId = song.song.id
        val currentMetadata = player.currentMetadata

        if (currentMetadata?.id != songId) {
            Timber.d(
                "🔄 Metadata mismatch, skipping scrobble check: metadata=${currentMetadata?.id}, song=$songId"
            )
            return
        }

      // Reset scrobble status if song changed
      if (lastScrobbleCheckSongId != songId) {
        lastScrobbleCheckSongId = songId
        currentSongStartTime = System.currentTimeMillis()
        hasScrobbled = false
          Timber.d("🔄 New song detected for scrobble tracking: ${song.song.title} (ID: $songId)")
          return // Exit early to avoid scrobbling immediately after song change
      }

        // Only proceed if we haven't scrobbled this song yet
        if (hasScrobbled) {
            return // Already scrobbled this song
      }

      val realPlayedTime = System.currentTimeMillis() - currentSongStartTime

        if (realPlayedTime >= 30000L && currentPosition >= 30000L) {
            // Double-check que no hemos scrobbled ya (protección adicional)
            if (!hasScrobbled) {
                hasScrobbled = true
                val scrobbleTimestamp = currentSongStartTime / 1000
                Timber.d(
                    "📻 Scrobbling song: ${song.song.title} after ${realPlayedTime}ms real time, position: ${currentPosition}ms, timestamp: $scrobbleTimestamp"
                )
                lastFmService.scrobble(song, scrobbleTimestamp)
            } else {
                Timber.w("⚠️ Attempted duplicate scrobble prevented for: ${song.song.title}")
            }
      }
    } ?: run { Timber.w("⚠️ currentSong is null in scrobble check") }
  }
}
