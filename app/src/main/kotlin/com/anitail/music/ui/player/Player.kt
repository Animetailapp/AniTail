package com.anitail.music.ui.player

import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.ui.platform.LocalView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.Player.STATE_ENDED
import androidx.media3.common.Player.STATE_READY
import androidx.navigation.NavController
import androidx.palette.graphics.Palette
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import coil.size.Size
import com.anitail.innertube.YouTube
import com.anitail.music.LocalDatabase
import com.anitail.music.LocalPlayerConnection
import com.anitail.music.R
import com.anitail.music.constants.DarkModeKey
import com.anitail.music.constants.HideStatusBarOnFullscreenKey
import com.anitail.music.constants.PlayerBackgroundStyle
import com.anitail.music.constants.PlayerBackgroundStyleKey
import com.anitail.music.constants.PlayerButtonsStyle
import com.anitail.music.constants.PlayerButtonsStyleKey
import com.anitail.music.constants.PlayerHorizontalPadding
import com.anitail.music.constants.QueuePeekHeight
import com.anitail.music.constants.ShowLyricsKey
import com.anitail.music.constants.SliderStyle
import com.anitail.music.constants.SliderStyleKey
import com.anitail.music.constants.ThumbnailCornerRadius
import com.anitail.music.constants.UseNewMiniPlayerDesignKey
import com.anitail.music.constants.UseNewPlayerDesignKey
import com.anitail.music.constants.MusicVideoPlaybackEnabledKey
import com.anitail.music.constants.ShowPlayerVideoButtonKey
import com.anitail.music.playback.video.shouldShowMusicVideoSurface
import com.anitail.music.db.entities.LyricsEntity
import com.anitail.music.extensions.metadata
import com.anitail.music.extensions.togglePlayPause
import com.anitail.music.extensions.toggleRepeatMode
import com.anitail.music.lyrics.lyricsTextLooksSynced
import com.anitail.music.models.MediaMetadata
import com.anitail.music.ui.component.ActionPromptDialog
import com.anitail.music.ui.component.BottomSheet
import com.anitail.music.ui.component.BottomSheetState
import com.anitail.music.ui.component.LocalBottomSheetPageState
import com.anitail.music.ui.component.LocalMenuState
import com.anitail.music.ui.component.Lyrics
import com.anitail.music.ui.component.PlayerSliderTrack
import com.anitail.music.ui.component.ResizableIconButton
import com.anitail.music.ui.component.rememberBottomSheetState
import com.anitail.music.ui.menu.AddToPlaylistDialog
import com.anitail.music.ui.menu.LyricsMenu
import com.anitail.music.ui.menu.PlayerMenu
import com.anitail.music.ui.screens.settings.DarkMode
import com.anitail.music.ui.utils.LocalIsTelevision
import com.anitail.music.ui.utils.PlayerFocusAction
import com.anitail.music.ui.utils.ShowMediaInfo
import com.anitail.music.ui.utils.ShowOffsetDialog
import com.anitail.music.ui.utils.resolvePlayerFocusAction
import com.anitail.music.ui.utils.tvClickable
import com.anitail.music.ui.utils.tvFocusable
import com.anitail.music.utils.LanJamCommands
import com.anitail.music.utils.makeTimeString
import com.anitail.music.utils.rememberEnumPreference
import com.anitail.music.utils.rememberPreference
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.anitail.music.ui.component.WavySlider
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BottomSheetPlayer(
    state: BottomSheetState,
    navController: NavController,
    modifier: Modifier = Modifier,
    pureBlack: Boolean,
) {
    val context = LocalContext.current
    val menuState = LocalMenuState.current

    val bottomSheetPageState = LocalBottomSheetPageState.current
    val isTelevision = LocalIsTelevision.current

    val playerConnection = LocalPlayerConnection.current ?: return
    val coroutineScope = rememberCoroutineScope()
    val database = LocalDatabase.current
    val (useNewPlayerDesign, _) = rememberPreference(
        UseNewPlayerDesignKey,
        defaultValue = true
    )

    val (useNewMiniPlayerDesign) = rememberPreference(
        UseNewMiniPlayerDesignKey,
        defaultValue = true
    )


    val playerBackground by rememberEnumPreference(
        key = PlayerBackgroundStyleKey,
        defaultValue = PlayerBackgroundStyle.DEFAULT
    )

    val playerButtonsStyle by rememberEnumPreference(
        key = PlayerButtonsStyleKey,
        defaultValue = PlayerButtonsStyle.DEFAULT
    )

    val textBackgroundColor = when (playerBackground) {
        PlayerBackgroundStyle.DEFAULT -> MaterialTheme.colorScheme.onBackground
        PlayerBackgroundStyle.BLUR, PlayerBackgroundStyle.GRADIENT -> Color.White
    }

    val isSystemInDarkTheme = isSystemInDarkTheme()
    val darkTheme by rememberEnumPreference(DarkModeKey, defaultValue = DarkMode.AUTO)
    val useDarkTheme = remember(darkTheme, isSystemInDarkTheme) {
        if (darkTheme == DarkMode.AUTO) isSystemInDarkTheme else darkTheme == DarkMode.ON
    }
    val onBackgroundColor = when (playerBackground) {
        PlayerBackgroundStyle.DEFAULT -> MaterialTheme.colorScheme.secondary
        else ->
            if (useDarkTheme)
                MaterialTheme.colorScheme.onSurface
            else
                MaterialTheme.colorScheme.onPrimary
    }
    val useBlackBackground =
        remember(isSystemInDarkTheme, darkTheme, pureBlack) {
            val useDarkTheme =
                if (darkTheme == DarkMode.AUTO) isSystemInDarkTheme else darkTheme == DarkMode.ON
            useDarkTheme && pureBlack
        }
    if (useNewMiniPlayerDesign) {
        if (useBlackBackground && state.value > state.collapsedBound) {
            // Make background transparent when collapsed, gradually show when pulled up (same as normal mode)
            val progress =
                ((state.value - state.collapsedBound) / (state.expandedBound - state.collapsedBound))
                    .coerceIn(0f, 1f)
            Color.Black.copy(alpha = progress)
        } else {
            // Make background transparent when collapsed, gradually show when pulled up
            val progress =
                ((state.value - state.collapsedBound) / (state.expandedBound - state.collapsedBound))
                    .coerceIn(0f, 1f)
            MaterialTheme.colorScheme.surfaceContainer.copy(alpha = progress)
        }
    } else {
        if (useBlackBackground) {
            lerp(MaterialTheme.colorScheme.surfaceContainer, Color.Black, state.progress)
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        }
    }

    val playbackState by playerConnection.playbackState.collectAsState()
    val isPlaying by playerConnection.isPlaying.collectAsState()
    val mediaMetadata by playerConnection.mediaMetadata.collectAsState()
    val currentSong by playerConnection.currentSong.collectAsState(initial = null)
    val automix by playerConnection.service.automixItems.collectAsState()
    val repeatMode by playerConnection.repeatMode.collectAsState()

    val canSkipPrevious by playerConnection.canSkipPrevious.collectAsState()
    val canSkipNext by playerConnection.canSkipNext.collectAsState()

    val isVideoModeActive by playerConnection.isVideoModeActive.collectAsState()
    val isVideoModeResolving by playerConnection.isVideoModeResolving.collectAsState()
    val isVideoViewerVisible by playerConnection.isVideoViewerVisible.collectAsState()
    val currentVideoPlaybackData by playerConnection.currentVideoPlaybackData.collectAsState()
    val videoSize by playerConnection.videoSize.collectAsState()
    val musicVideoPlaybackEnabled by rememberPreference(MusicVideoPlaybackEnabledKey, defaultValue = true)
    val showPlayerVideoButton by rememberPreference(ShowPlayerVideoButtonKey, defaultValue = true)
    val isInPipMode = LocalIsInPipMode.current
    var isVideoFullscreen by rememberSaveable { mutableStateOf(false) }

    val view = LocalView.current
    LaunchedEffect(isVideoModeActive, isInPipMode) {
        if (!isVideoModeActive || isInPipMode) {
            isVideoFullscreen = false
        }
    }

    LaunchedEffect(playerConnection) {
        playerConnection.videoErrorEvent.collect { message ->
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }

    val keepVideoScreenOn = isVideoModeActive && isPlaying && !state.isCollapsed && !isInPipMode
    DisposableEffect(view, keepVideoScreenOn) {
        if (keepVideoScreenOn) {
            view.keepScreenOn = true
        }
        onDispose {
            if (keepVideoScreenOn) {
                view.keepScreenOn = false
            }
        }
    }

    val showVideoButton =
        musicVideoPlaybackEnabled &&
            showPlayerVideoButton &&
            mediaMetadata?.isLocalTrack == false &&
            !playerConnection.service.isCasting &&
            !(playerConnection.service.isJamEnabled && !playerConnection.service.isJamHost)

    val showEmbeddedVideo =
        shouldShowMusicVideoSurface(
            isVideoModeActive = isVideoModeActive,
            isVideoViewerVisible = isVideoViewerVisible,
            hasVideo = currentVideoPlaybackData?.hasVideo == true,
            presentationAllowed = !state.isCollapsed && !isVideoFullscreen && !isInPipMode,
        )

    var showLyrics by rememberPreference(ShowLyricsKey, defaultValue = false)
    val (hideStatusBarOnFullscreen) = rememberPreference(HideStatusBarOnFullscreenKey, false)
    var isFullScreen by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(showLyrics) {
        if (!showLyrics) {
            isFullScreen = false
        }
    }

    DisposableEffect(state.isExpanded, isFullScreen, hideStatusBarOnFullscreen) {
        val window = (context as? android.app.Activity)?.window
        if (window != null && state.isExpanded) {
            val insetsController = WindowCompat.getInsetsController(window, window.decorView)
            if (isFullScreen && hideStatusBarOnFullscreen) {
                insetsController.hide(WindowInsetsCompat.Type.statusBars())
                insetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            } else {
                insetsController.show(WindowInsetsCompat.Type.statusBars())
            }
        }
        onDispose {
            if (window != null) {
                val insetsController = WindowCompat.getInsetsController(window, window.decorView)
                insetsController.show(WindowInsetsCompat.Type.statusBars())
            }
        }
    }
    val playerFocusRequester = remember { FocusRequester() }
    var hasRequestedPlayerFocus by remember { mutableStateOf(false) }
    val focusAction = resolvePlayerFocusAction(
        isTelevision = isTelevision,
        isExpanded = state.isExpanded,
        hasRequestedFocus = hasRequestedPlayerFocus,
    )

    val sliderStyle by rememberEnumPreference(SliderStyleKey, SliderStyle.DEFAULT)
    val shuffleModeEnabled by playerConnection.shuffleModeEnabled.collectAsState()

    LaunchedEffect(focusAction) {
        when (focusAction) {
            PlayerFocusAction.Reset -> hasRequestedPlayerFocus = false
            PlayerFocusAction.Request -> {
                delay(150)
                playerFocusRequester.requestFocus()
                hasRequestedPlayerFocus = true
            }

            PlayerFocusAction.None -> Unit
        }
    }

    var position by rememberSaveable {
        mutableLongStateOf(playerConnection.player.currentPosition)
    }
    var duration by rememberSaveable {
        mutableLongStateOf(playerConnection.player.duration)
    }
    var sliderPosition by remember {
        mutableStateOf<Long?>(null)
    }

    var gradientColors by remember {
        mutableStateOf<List<Color>>(emptyList())
    }

    // Cache for gradient colors to prevent re-extraction for same songs
    val gradientColorsCache = remember { mutableMapOf<String, List<Color>>() }

    if (!canSkipNext && automix.isNotEmpty()) {
        playerConnection.service.addToQueueAutomix(automix[0], 0)
    }

    // Default gradient colors for fallback
    val defaultGradientColors =
        listOf(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.surfaceVariant)

    val isSheetExpandedAboveCollapsed = state.value > state.collapsedBound

    LaunchedEffect(mediaMetadata?.id, playerBackground, isSheetExpandedAboveCollapsed) {
        if (useBlackBackground && playerBackground != PlayerBackgroundStyle.BLUR) {
            gradientColors = listOf(Color.Black, Color.Black)
        } else if (playerBackground == PlayerBackgroundStyle.GRADIENT) {
            if (!isSheetExpandedAboveCollapsed) return@LaunchedEffect
            val currentMetadata = mediaMetadata
            if (currentMetadata != null && currentMetadata.thumbnailUrl != null) {
                // Check cache first
                val cachedColors = gradientColorsCache[currentMetadata.id]
                if (cachedColors != null) {
                    gradientColors = cachedColors
                } else {
                    try {
                        val extractedColors = withContext(Dispatchers.IO) {
                            val request = ImageRequest.Builder(context)
                                .data(currentMetadata.thumbnailUrl)
                                .size(Size(160, 160))
                                .allowHardware(false)
                                .memoryCacheKey("gradient_${currentMetadata.id}")
                                .build()

                            val drawable = context.imageLoader.execute(request).drawable
                            if (drawable != null) {
                                withContext(Dispatchers.Default) {
                                    val bitmap = drawable.toBitmap()
                                    val palette = Palette.from(bitmap)
                                        .maximumColorCount(16)
                                        .generate()

                                    val dominantColor = palette.dominantSwatch?.rgb?.let { Color(it) }
                                    fun isColorDark(color: Color): Boolean {
                                        val yiq =
                                            ((color.red * 255) * 299 + (color.green * 255) * 587 + (color.blue * 255) * 114) / 1000
                                        return yiq < 128
                                    }

                                    if (dominantColor != null) {
                                        if (isColorDark(dominantColor)) {
                                            listOf(
                                                dominantColor,
                                                Color(
                                                    red = (dominantColor.red + 0.2f).coerceAtMost(1f),
                                                    green = (dominantColor.green + 0.2f).coerceAtMost(1f),
                                                    blue = (dominantColor.blue + 0.2f).coerceAtMost(1f),
                                                    alpha = dominantColor.alpha,
                                                ),
                                            )
                                        } else {
                                            listOf(
                                                dominantColor,
                                                Color(
                                                    red = (dominantColor.red - 0.2f).coerceAtLeast(0f),
                                                    green = (dominantColor.green - 0.2f).coerceAtLeast(0f),
                                                    blue = (dominantColor.blue - 0.2f).coerceAtLeast(0f),
                                                    alpha = dominantColor.alpha,
                                                ),
                                            )
                                        }
                                    } else {
                                        defaultGradientColors
                                    }
                                }
                            } else {
                                defaultGradientColors
                            }
                        }

                        gradientColorsCache[currentMetadata.id] = extractedColors
                        gradientColors = extractedColors
                    } catch (e: Exception) {
                        gradientColors = defaultGradientColors
                        e.printStackTrace()
                    }
                }
            } else {
                gradientColors = emptyList()
            }
        } else {
            gradientColors = emptyList()
        }
    }

    state.expandedBound / 3

    val TextBackgroundColor =
        when (playerBackground) {
            PlayerBackgroundStyle.DEFAULT -> MaterialTheme.colorScheme.onBackground
            PlayerBackgroundStyle.BLUR -> Color.White
            PlayerBackgroundStyle.GRADIENT -> Color.White
        }

    val icBackgroundColor =
        when (playerBackground) {
            PlayerBackgroundStyle.DEFAULT -> MaterialTheme.colorScheme.surface
            PlayerBackgroundStyle.BLUR -> Color.Black
            PlayerBackgroundStyle.GRADIENT -> Color.Black
        }

    val (textButtonColor, iconButtonColor) = when (playerButtonsStyle) {
        PlayerButtonsStyle.DEFAULT -> Pair(TextBackgroundColor, icBackgroundColor)
        PlayerButtonsStyle.SECONDARY -> Pair(
            MaterialTheme.colorScheme.secondary,
            MaterialTheme.colorScheme.onSecondary
        )
    }

    var showChoosePlaylistDialog by rememberSaveable {
        mutableStateOf(false)
    }
    if (showChoosePlaylistDialog) {
        AddToPlaylistDialog(
            isVisible = true,
            onGetSong = { playlist ->
                mediaMetadata?.let { metadata ->
                    database.transaction { insert(metadata) }
                    coroutineScope.launch(Dispatchers.IO) {
                        playlist.playlist.browseId?.let {
                            YouTube.addToPlaylist(it, metadata.id)
                        }
                    }
                    listOf(metadata.id)
                } ?: emptyList()
            },
            onDismiss = { showChoosePlaylistDialog = false }
        )
    }

    state.progress.coerceIn(0f, 1f)

    var showSleepTimerDialog by rememberSaveable { mutableStateOf(false) }
    var sleepTimerValue by remember { mutableFloatStateOf(30f) }
    if (showSleepTimerDialog) {
        ActionPromptDialog(
            titleBar = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = stringResource(R.string.sleep_timer),
                        overflow = TextOverflow.Ellipsis,
                        maxLines = 1,
                        style = MaterialTheme.typography.headlineSmall,
                    )
                }
            },
            onDismiss = { showSleepTimerDialog = false },
            onConfirm = {
                showSleepTimerDialog = false
                playerConnection.service.sleepTimer.start(sleepTimerValue.roundToInt())
            },
            onCancel = {
                showSleepTimerDialog = false
            },
            onReset = {
                sleepTimerValue = 30f // Default value
            },
            content = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = pluralStringResource(
                            R.plurals.minute,
                            sleepTimerValue.roundToInt(),
                            sleepTimerValue.roundToInt()
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                    )

                    Spacer(Modifier.height(16.dp))

                    Slider(
                        value = sleepTimerValue,
                        onValueChange = { sleepTimerValue = it },
                        valueRange = 5f..120f,
                        steps = (120 - 5) / 5 - 1,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            showSleepTimerDialog = false
                            playerConnection.service.sleepTimer.start(-1)
                        }
                    ) {
                        Text(stringResource(R.string.end_of_song))
                    }
                }
            },
        )
    }

    LaunchedEffect(playbackState, isPlaying) {
        if (playbackState == STATE_READY && isPlaying) {
            while (isActive) {
                delay(100)
                if (sliderPosition == null) {
                    position = playerConnection.player.currentPosition
                    duration = playerConnection.player.duration
                }
            }
        }
    }

    LaunchedEffect(playbackState, mediaMetadata?.id) {
        if (sliderPosition == null) {
            position = playerConnection.player.currentPosition
            duration = playerConnection.player.duration
        }
    }
    // Use fixed dismissedBound to prevent background showing when nav bar disappears (only for new design)
    val dismissedBound = if (useNewMiniPlayerDesign) {
        QueuePeekHeight
    } else {
        // Original behavior (exactly as main branch)
        QueuePeekHeight + WindowInsets.systemBars.asPaddingValues().calculateBottomPadding()
    }

    val queueSheetState =
        rememberBottomSheetState(
            dismissedBound = dismissedBound,
            expandedBound = state.expandedBound,
        )

    val bottomSheetBackgroundColor = when (playerBackground) {
        PlayerBackgroundStyle.BLUR, PlayerBackgroundStyle.GRADIENT ->
            MaterialTheme.colorScheme.surfaceContainer

        else ->
            if (useBlackBackground) Color.Black
            else MaterialTheme.colorScheme.surfaceContainer
    }

    val backgroundAlpha = state.progress.coerceIn(0f, 1f)
    val focusTrapModifier =
        if (isTelevision && state.isExpanded) {
            Modifier
                .focusGroup()
                .focusProperties { onExit = { cancelFocusChange() } }
                .onKeyEvent { keyEvent ->
                    if (keyEvent.type == KeyEventType.KeyDown) {
                        when (keyEvent.key) {
                            Key.DirectionCenter, Key.Spacebar, Key.MediaPlayPause -> {
                                playerConnection.player.togglePlayPause()
                                true
                            }
                            Key.MediaPlay -> {
                                if (!playerConnection.player.isPlaying) {
                                    playerConnection.player.play()
                                }
                                true
                            }
                            Key.MediaPause -> {
                                if (playerConnection.player.isPlaying) {
                                    playerConnection.player.pause()
                                }
                                true
                            }
                            Key.MediaNext -> {
                                if (playerConnection.player.hasNextMediaItem()) {
                                    playerConnection.player.seekToNext()
                                }
                                true
                            }
                            Key.MediaPrevious -> {
                                if (playerConnection.player.hasPreviousMediaItem()) {
                                    playerConnection.player.seekToPrevious()
                                }
                                true
                            }
                            else -> false
                        }
                    } else false
                }
        } else {
            Modifier
        }

    BottomSheet(
        state = state,
        modifier = modifier,
        background = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(bottomSheetBackgroundColor)
            ) {
                when (playerBackground) {
                    PlayerBackgroundStyle.BLUR -> {
                        AnimatedContent(
                            targetState = mediaMetadata?.thumbnailUrl,
                            transitionSpec = {
                                fadeIn(tween(800)).togetherWith(fadeOut(tween(800)))
                            },
                            label = "blurBackground"
                        ) { thumbnailUrl ->
                            if (thumbnailUrl != null) {
                                Box(modifier = Modifier.alpha(backgroundAlpha)) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(context)
                                            .data(thumbnailUrl)
                                            .size(100, 100)
                                            .allowHardware(false)
                                            .build(),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .blur(if (useDarkTheme) 150.dp else 100.dp)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Color.Black.copy(alpha = 0.3f))
                                    )
                                }
                            }
                        }
                    }

                    PlayerBackgroundStyle.GRADIENT -> {
                        AnimatedContent(
                            targetState = gradientColors,
                            transitionSpec = {
                                fadeIn(tween(800)).togetherWith(fadeOut(tween(800)))
                            },
                            label = "gradientBackground"
                        ) { colors ->
                            if (colors.isNotEmpty()) {
                                val gradientColorStops = if (colors.size >= 3) {
                                    arrayOf(
                                        0.0f to colors[0],
                                        0.5f to colors[1],
                                        1.0f to colors[2]
                                    )
                                } else {
                                    arrayOf(
                                        0.0f to colors[0],
                                        0.6f to colors[0].copy(alpha = 0.7f),
                                        1.0f to Color.Black
                                    )
                                }
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .alpha(backgroundAlpha)
                                        .background(Brush.verticalGradient(colorStops = gradientColorStops))
                                        .background(Color.Black.copy(alpha = 0.2f))
                                )
                            }
                        }
                    }

                    else -> {
                        PlayerBackgroundStyle.DEFAULT
                    }
                }
            }
        },
        onDismiss = {
            playerConnection.service.clearAutomix()
            playerConnection.player.stop()
            playerConnection.player.clearMediaItems()
        },
        collapsedContent = {
            MiniPlayer(
                positionProvider = { position },
                durationProvider = { duration },
                pureBlack = pureBlack,
                isPlayerCollapsed = state.isCollapsed,
                onOpenPlayer = state::expandSoft,
            )
        },
    ) {
        val controlsContent: @Composable ColumnScope.(MediaMetadata) -> Unit = { mediaMetadata ->
            val playPauseRoundness by animateDpAsState(
                targetValue = if (isPlaying) 24.dp else 36.dp,
                animationSpec = tween(durationMillis = 90, easing = LinearEasing),
                label = "playPauseRoundness",
            )

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = PlayerHorizontalPadding),
            ) {
                AnimatedContent(
                    targetState = showLyrics,
                    transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(120)) },
                    label = "ThumbnailAnimation",
                ) { isLyricsVisible ->
                    if (isLyricsVisible) {
                        val showThumbnailOverlay = isFullScreen && (!isPlaying || playbackState == STATE_ENDED)
                        val thumbnailActionLabel = if (isPlaying) {
                            stringResource(R.string.pause)
                        } else {
                            stringResource(R.string.play)
                        }
                        Row {
                            Box(
                                modifier =
                                    Modifier
                                        .size(56.dp)
                                        .clip(RoundedCornerShape(ThumbnailCornerRadius))
                                        .then(
                                            if (isFullScreen) {
                                                Modifier.semantics { contentDescription = thumbnailActionLabel }
                                            } else {
                                                Modifier.clearAndSetSemantics {}
                                            },
                                        )
                                        .clickable(
                                            enabled = isFullScreen,
                                            role = Role.Button,
                                            onClickLabel = thumbnailActionLabel,
                                        ) {
                                            if (playbackState == STATE_ENDED) {
                                                playerConnection.player.seekTo(0, 0)
                                                playerConnection.player.playWhenReady = true
                                            } else {
                                                playerConnection.player.togglePlayPause()
                                            }
                                        },
                                contentAlignment = Alignment.Center,
                            ) {
                                AsyncImage(
                                    model = mediaMetadata.thumbnailUrl,
                                    contentDescription = null,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                if (showThumbnailOverlay) {
                                    Box(
                                        modifier =
                                            Modifier
                                                .fillMaxSize()
                                                .background(Color.Black.copy(alpha = 0.4f)),
                                    )
                                    Icon(
                                        painter =
                                            painterResource(
                                                if (playbackState == STATE_ENDED) R.drawable.replay else R.drawable.play
                                            ),
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                        }
                    } else {
                        Spacer(modifier = Modifier.width(0.dp))
                    }
                }
                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    AnimatedContent(
                        targetState = mediaMetadata.title,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "",
                    ) { title ->
                        val albumId = mediaMetadata.album?.id
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = TextBackgroundColor,
                            modifier =
                                Modifier
                                    .basicMarquee()
                                    .tvClickable(enabled = albumId != null) {
                                        albumId?.let {
                                            navController.navigate("album/$it")
                                            state.collapseSoft()
                                        }
                                    },
                        )
                    }

                    Spacer(Modifier.height(6.dp))

                    val annotatedString = buildAnnotatedString {
                        mediaMetadata.artists.forEachIndexed { index, artist ->
                            val tag = "artist_${artist.id.orEmpty()}"
                            pushStringAnnotation(tag = tag, annotation = artist.id.orEmpty())
                            withStyle(SpanStyle(color = TextBackgroundColor, fontSize = 16.sp)) {
                                append(artist.name)
                            }
                            pop()
                            if (index != mediaMetadata.artists.lastIndex) append(", ")
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .basicMarquee()
                            .padding(end = 12.dp)
                    ) {
                        @Suppress("DEPRECATION")
                        ClickableText(
                            text = annotatedString,
                            style = MaterialTheme.typography.titleMedium.copy(color = TextBackgroundColor),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            onClick = { offset ->
                                annotatedString
                                    .getStringAnnotations(start = offset, end = offset)
                                    .firstOrNull()
                                    ?.let { ann ->
                                        val artistId = ann.item
                                        if (artistId.isNotBlank()) {
                                            navController.navigate("artist/$artistId")
                                            state.collapseSoft()
                                        }
                                    }
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                if (useNewPlayerDesign) {
                    val addToPlaylistShape = RoundedCornerShape(
                        topStart = 5.dp, bottomStart = 5.dp,
                        topEnd = 50.dp, bottomEnd = 50.dp
                    )

                    val favShape = RoundedCornerShape(
                        topStart = 50.dp, bottomStart = 50.dp,
                        topEnd = 5.dp, bottomEnd = 5.dp
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AnimatedContent(
                            targetState = showLyrics,
                            transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(120)) },
                            label = "ShareButton",
                        ) { isLyricsVisible ->
                            if (isLyricsVisible) {
                                FilledIconButton(
                                    onClick = { isFullScreen = !isFullScreen },
                                    shape = favShape,
                                    colors = IconButtonDefaults.filledIconButtonColors(
                                        containerColor = textButtonColor,
                                        contentColor = iconButtonColor,
                                    ),
                                    modifier = Modifier.size(42.dp),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.fullscreen),
                                        contentDescription = null,
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(favShape)
                                        .background(textButtonColor)
                                        .tvClickable {
                                            playerConnection.toggleLike()
                                        }
                                ) {
                                    Image(
                                        painter = painterResource(
                                            if (
                                                if (currentSong?.song?.isEpisode == true) {
                                                    currentSong?.song?.inLibrary != null
                                                } else {
                                                    currentSong?.song?.liked == true
                                                }
                                            )
                                                R.drawable.favorite
                                            else R.drawable.favorite_border
                                        ),
                                        contentDescription = null,
                                        colorFilter = ColorFilter.tint(iconButtonColor),
                                        modifier = Modifier
                                            .align(Alignment.Center)
                                            .size(24.dp)
                                    )
                                }
                            }
                        }

                        AnimatedContent(
                            targetState = showLyrics,
                            transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(120)) },
                            label = "LikeButton",
                        ) { isLyricsVisible ->
                            if (isLyricsVisible) {
                                val currentLyrics by playerConnection.currentLyrics.collectAsStateWithLifecycle(initialValue = null)
                                FilledIconButton(
                                    onClick = {
                                        menuState.show {
                                            LyricsMenu(
                                                lyricsProvider = { currentLyrics },
                                                songProvider = { currentSong?.song },
                                                mediaMetadataProvider = { mediaMetadata },
                                                onDismiss = menuState::dismiss,
                                                onShowOffsetDialog = {
                                                    bottomSheetPageState.show {
                                                        ShowOffsetDialog(
                                                            songProvider = { currentSong?.song },
                                                        )
                                                    }
                                                },
                                            )
                                        }
                                    },
                                    shape = addToPlaylistShape,
                                    colors = IconButtonDefaults.filledIconButtonColors(
                                        containerColor = textButtonColor,
                                        contentColor = iconButtonColor,
                                    ),
                                    modifier = Modifier.size(42.dp),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.more_horiz),
                                        contentDescription = null,
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(addToPlaylistShape)
                                        .background(textButtonColor)
                                        .tvClickable {
                                            showChoosePlaylistDialog = true
                                        }
                                ) {
                                    Image(
                                        painter = painterResource(R.drawable.playlist_add),
                                        contentDescription = null,
                                        colorFilter = ColorFilter.tint(iconButtonColor),
                                        modifier = Modifier
                                            .align(Alignment.Center)
                                            .size(24.dp)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    AnimatedContent(
                        targetState = showLyrics,
                        transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(120)) },
                        label = "ShareButton",
                    ) { isLyricsVisible ->
                        if (isLyricsVisible) {
                            Box(
                                modifier =
                                    Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(24.dp))
                                        .background(textButtonColor)
                                        .tvClickable { isFullScreen = !isFullScreen },
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.fullscreen),
                                    contentDescription = null,
                                    tint = iconButtonColor,
                                    modifier =
                                        Modifier
                                            .align(Alignment.Center)
                                            .size(24.dp),
                                )
                            }
                        } else {
                            Box(
                                modifier =
                                    Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(24.dp))
                                        .background(textButtonColor)
                                        .tvClickable {
                                            val intent =
                                                Intent().apply {
                                                    action = Intent.ACTION_SEND
                                                    type = "text/plain"
                                                    putExtra(
                                                        Intent.EXTRA_TEXT,
                                                        "https://music.youtube.com/watch?v=${mediaMetadata.id}"
                                                    )
                                                }
                                            context.startActivity(Intent.createChooser(intent, null))
                                        },
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.share),
                                    contentDescription = null,
                                    colorFilter = ColorFilter.tint(iconButtonColor),
                                    modifier =
                                        Modifier
                                            .align(Alignment.Center)
                                            .size(24.dp),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.size(12.dp))

                    AnimatedContent(
                        targetState = showLyrics,
                        transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(120)) },
                        label = "LikeButton",
                    ) { isLyricsVisible ->
                        if (isLyricsVisible) {
                            val currentLyrics by playerConnection.currentLyrics.collectAsStateWithLifecycle(initialValue = null)
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier =
                                    Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(24.dp))
                                        .background(textButtonColor)
                                        .tvClickable {
                                            menuState.show {
                                                LyricsMenu(
                                                    lyricsProvider = { currentLyrics },
                                                    songProvider = { currentSong?.song },
                                                    mediaMetadataProvider = { mediaMetadata },
                                                    onDismiss = menuState::dismiss,
                                                    onShowOffsetDialog = {
                                                        bottomSheetPageState.show {
                                                            ShowOffsetDialog(
                                                                songProvider = { currentSong?.song },
                                                            )
                                                        }
                                                    },
                                                )
                                            }
                                        },
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.more_horiz),
                                    contentDescription = null,
                                    tint = iconButtonColor,
                                    modifier =
                                        Modifier
                                            .align(Alignment.Center)
                                            .size(24.dp),
                                )
                            }
                        } else {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier =
                                    Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(24.dp))
                                        .background(textButtonColor)
                                        .tvClickable {
                                            menuState.show {
                                                PlayerMenu(
                                                    mediaMetadata = mediaMetadata,
                                                    navController = navController,
                                                    playerBottomSheetState = state,
                                                    onShowDetailsDialog = {
                                                        mediaMetadata.id.let {
                                                            bottomSheetPageState.show {
                                                                ShowMediaInfo(it)
                                                            }
                                                        }
                                                    },
                                                    onDismiss = menuState::dismiss,
                                                    onShowSleepTimerDialog = {
                                                        showSleepTimerDialog = true
                                                    },
                                                )
                                            }
                                        },
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.more_horiz),
                                    contentDescription = null,
                                    colorFilter = ColorFilter.tint(iconButtonColor),
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            PlayerSeekBarSection(
                positionProvider = { position },
                durationProvider = { duration },
                sliderPosition = sliderPosition,
                onSliderPositionChange = { sliderPosition = it },
                onSeekCommit = { targetPos, sendJam ->
                    playerConnection.player.seekTo(targetPos)
                    position = targetPos
                    if (sendJam &&
                        playerConnection.service.isJamEnabled &&
                        playerConnection.service.isJamHost
                    ) {
                        playerConnection.service.sendJamCommand(
                            LanJamCommands.CommandType.SEEK,
                            position = targetPos,
                        )
                    }
                },
                sliderStyle = sliderStyle,
                isPlaying = isPlaying,
                isTelevision = isTelevision,
                textButtonColor = textButtonColor,
                textBackgroundColor = TextBackgroundColor,
            )

            Spacer(Modifier.height(12.dp))

            AnimatedVisibility(
                visible = !isFullScreen,
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = shrinkVertically(shrinkTowards = Alignment.Top) + slideOutVertically(targetOffsetY = { it }) + fadeOut(),
            ) {
                Column {
                    if (useNewPlayerDesign) {
                val configuration = LocalConfiguration.current
                val maxW =
                    if (configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
                        (configuration.screenWidthDp * (if (showLyrics) 0.39f else 0.5f)).dp
                    } else {
                        configuration.screenWidthDp.dp
                    }
                Box(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val playButtonHeight = maxW / 6f
                    val playButtonWidth = playButtonHeight * 1.1f
                    val sideButtonHeight = playButtonHeight * 0.7f
                    val sideButtonWidth = sideButtonHeight * 1.3f

                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (isTelevision) {
                            // 1. Repeat Button
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .tvClickable(
                                        shape = CircleShape,
                                        onClick = { playerConnection.player.toggleRepeatMode() }
                                    )
                            ) {
                                Icon(
                                    painter = painterResource(
                                        when (repeatMode) {
                                            Player.REPEAT_MODE_OFF, Player.REPEAT_MODE_ALL -> R.drawable.repeat
                                            Player.REPEAT_MODE_ONE -> R.drawable.repeat_one
                                            else -> R.drawable.repeat
                                        }
                                    ),
                                    contentDescription = "Repeat",
                                    tint = if (repeatMode == Player.REPEAT_MODE_OFF) textBackgroundColor.copy(alpha = 0.4f) else textBackgroundColor,
                                    modifier = Modifier.size(24.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(16.dp))

                            // 2. Previous Button
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(width = sideButtonWidth, height = sideButtonHeight)
                                    .clip(RoundedCornerShape(32.dp))
                                    .background(if (canSkipPrevious) textButtonColor else textButtonColor.copy(alpha = 0.5f))
                                    .tvClickable(
                                        enabled = canSkipPrevious,
                                        shape = RoundedCornerShape(32.dp),
                                        onClick = playerConnection::seekToPrevious
                                    )
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.skip_previous),
                                    contentDescription = null,
                                    tint = iconButtonColor,
                                    modifier = Modifier.size(32.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(16.dp))

                            // 3. Play/Pause Button
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(width = playButtonWidth, height = playButtonHeight)
                                    .clip(RoundedCornerShape(32.dp))
                                    .background(textButtonColor)
                                    .focusRequester(playerFocusRequester)
                                    .tvClickable(
                                        shape = RoundedCornerShape(32.dp),
                                        onClick = {
                                            if (playbackState == STATE_ENDED) {
                                                playerConnection.player.seekTo(0, 0)
                                                playerConnection.player.playWhenReady = true
                                            } else {
                                                playerConnection.player.togglePlayPause()
                                            }
                                        }
                                    )
                            ) {
                                Icon(
                                    painter = painterResource(
                                        when {
                                            playbackState == STATE_ENDED -> R.drawable.replay
                                            isPlaying -> R.drawable.pause
                                            else -> R.drawable.play
                                        }
                                    ),
                                    contentDescription = null,
                                    tint = iconButtonColor,
                                    modifier = Modifier.size(42.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(16.dp))

                            // 4. Next Button
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(width = sideButtonWidth, height = sideButtonHeight)
                                    .clip(RoundedCornerShape(32.dp))
                                    .background(if (canSkipNext) textButtonColor else textButtonColor.copy(alpha = 0.5f))
                                    .tvClickable(
                                        enabled = canSkipNext,
                                        shape = RoundedCornerShape(32.dp),
                                        onClick = playerConnection::seekToNext
                                    )
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.skip_next),
                                    contentDescription = null,
                                    tint = iconButtonColor,
                                    modifier = Modifier.size(32.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(16.dp))

                            // 5. Shuffle Button
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .tvClickable(
                                        shape = CircleShape,
                                        onClick = {
                                            playerConnection.player.shuffleModeEnabled =
                                                !playerConnection.player.shuffleModeEnabled
                                        }
                                    )
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.shuffle),
                                    contentDescription = "shuffle",
                                    tint = if (shuffleModeEnabled) textBackgroundColor else textBackgroundColor.copy(alpha = 0.4f),
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        } else {
                            IconButton(
                                onClick = { playerConnection.player.toggleRepeatMode() },
                                modifier = Modifier
                                    .size(48.dp)
                                    .tvFocusable(shape = CircleShape)
                            ) {
                                Icon(
                                    painter = painterResource(
                                        when (repeatMode) {
                                            Player.REPEAT_MODE_OFF, Player.REPEAT_MODE_ALL -> R.drawable.repeat
                                            Player.REPEAT_MODE_ONE -> R.drawable.repeat_one
                                            else -> R.drawable.repeat
                                        }
                                    ),
                                    contentDescription = "Repeat",
                                    tint = if (repeatMode == Player.REPEAT_MODE_OFF) textBackgroundColor.copy(
                                        alpha = 0.4f
                                    )
                                    else textBackgroundColor,
                                    modifier = Modifier.size(24.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(16.dp))

                            FilledTonalIconButton(
                                onClick = playerConnection::seekToPrevious,
                                enabled = canSkipPrevious,
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = textButtonColor,
                                    contentColor = iconButtonColor
                                ),
                                modifier = Modifier
                                    .size(width = sideButtonWidth, height = sideButtonHeight)
                                    .clip(RoundedCornerShape(32.dp))
                                    .tvFocusable(shape = RoundedCornerShape(32.dp))
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.skip_previous),
                                    contentDescription = null,
                                    modifier = Modifier.size(32.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(16.dp))

                            FilledIconButton(
                                onClick = {
                                    if (playbackState == STATE_ENDED) {
                                        playerConnection.player.seekTo(0, 0)
                                        playerConnection.player.playWhenReady = true
                                    } else {
                                        playerConnection.player.togglePlayPause()
                                    }
                                },
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = textButtonColor,
                                    contentColor = iconButtonColor
                                ),
                                modifier = Modifier
                                    .size(width = playButtonWidth, height = playButtonHeight)
                                    .clip(RoundedCornerShape(32.dp))
                                    .focusRequester(playerFocusRequester)
                                    .tvFocusable(shape = RoundedCornerShape(32.dp))
                            ) {
                                Icon(
                                    painter = painterResource(
                                        when {
                                            playbackState == STATE_ENDED -> R.drawable.replay
                                            isPlaying -> R.drawable.pause
                                            else -> R.drawable.play
                                        }
                                    ),
                                    contentDescription = null,
                                    modifier = Modifier.size(42.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(16.dp))

                            FilledTonalIconButton(
                                onClick = playerConnection::seekToNext,
                                enabled = canSkipNext,
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = textButtonColor,
                                    contentColor = iconButtonColor
                                ),
                                modifier = Modifier
                                    .size(width = sideButtonWidth, height = sideButtonHeight)
                                    .clip(RoundedCornerShape(32.dp))
                                    .tvFocusable(shape = RoundedCornerShape(32.dp))
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.skip_next),
                                    contentDescription = null,
                                    modifier = Modifier.size(32.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(16.dp))

                            IconButton(
                                onClick = {
                                    playerConnection.player.shuffleModeEnabled =
                                        !playerConnection.player.shuffleModeEnabled
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .tvFocusable(shape = CircleShape)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.shuffle),
                                    contentDescription = "shuffle",
                                    tint = if (shuffleModeEnabled) textBackgroundColor else textBackgroundColor.copy(
                                        alpha = 0.4f
                                    ),
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        }
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = PlayerHorizontalPadding),
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        ResizableIconButton(
                            icon = when (repeatMode) {
                                Player.REPEAT_MODE_OFF, Player.REPEAT_MODE_ALL -> R.drawable.repeat
                                Player.REPEAT_MODE_ONE -> R.drawable.repeat_one
                                else -> throw IllegalStateException()
                            },
                            color = TextBackgroundColor,
                            modifier = Modifier
                                .size(32.dp)
                                .padding(4.dp)
                                .align(Alignment.Center)
                                .alpha(if (repeatMode == Player.REPEAT_MODE_OFF) 0.5f else 1f),
                            onClick = {
                                playerConnection.player.toggleRepeatMode()
                            },
                        )
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        ResizableIconButton(
                            icon = R.drawable.skip_previous,
                            enabled = canSkipPrevious,
                            color = TextBackgroundColor,
                            modifier =
                                Modifier
                                    .size(32.dp)
                                    .align(Alignment.Center),
                            onClick = playerConnection::seekToPrevious,
                        )
                    }

                    Spacer(Modifier.width(8.dp))

                    Box(
                        modifier =
                            Modifier
                                .size(72.dp)
                                .clip(RoundedCornerShape(playPauseRoundness))
                                .background(textButtonColor)
                                .focusRequester(playerFocusRequester)
                                .tvClickable {
                                    if (playbackState == STATE_ENDED) {
                                        playerConnection.player.seekTo(0, 0)
                                        playerConnection.player.playWhenReady = true
                                        if (playerConnection.service.isJamEnabled &&
                                            playerConnection.service.isJamHost
                                        ) {
                                            playerConnection.service.sendJamCommand(
                                                LanJamCommands.CommandType.SEEK,
                                                position = 0
                                            )
                                            playerConnection.service.sendJamCommand(
                                                LanJamCommands.CommandType.PLAY
                                            )
                                        }
                                    } else {
                                        playerConnection.player.togglePlayPause()
                                        if (playerConnection.service.isJamEnabled &&
                                            playerConnection.service.isJamHost
                                        ) {
                                            val commandType =
                                                if (playerConnection.player.playWhenReady) {
                                                    LanJamCommands.CommandType.PAUSE
                                                } else {
                                                    LanJamCommands.CommandType.PLAY
                                                }
                                            playerConnection.service.sendJamCommand(commandType)
                                        }
                                    }
                                },
                    ) {
                        Image(
                            painter =
                                painterResource(
                                    if (playbackState ==
                                        STATE_ENDED
                                    ) {
                                        R.drawable.replay
                                    } else if (isPlaying) {
                                        R.drawable.pause
                                    } else {
                                        R.drawable.play
                                    },
                                ),
                            contentDescription = null,
                            colorFilter = ColorFilter.tint(iconButtonColor),
                            modifier =
                                Modifier
                                    .align(Alignment.Center)
                                    .size(36.dp),
                        )
                    }

                    Spacer(Modifier.width(8.dp))

                    Box(modifier = Modifier.weight(1f)) {
                        ResizableIconButton(
                            icon = R.drawable.skip_next,
                            enabled = canSkipNext,
                            color = TextBackgroundColor,
                            modifier =
                                Modifier
                                    .size(32.dp)
                                    .align(Alignment.Center),
                            onClick = playerConnection::seekToNext,
                        )
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        ResizableIconButton(
                            icon = if (
                                if (currentSong?.song?.isEpisode == true) {
                                    currentSong?.song?.inLibrary != null
                                } else {
                                    currentSong?.song?.liked == true
                                }
                            ) R.drawable.favorite else R.drawable.favorite_border,
                            color = if (
                                if (currentSong?.song?.isEpisode == true) {
                                    currentSong?.song?.inLibrary != null
                                } else {
                                    currentSong?.song?.liked == true
                                }
                            ) MaterialTheme.colorScheme.error else TextBackgroundColor,
                            modifier =
                                Modifier
                                    .size(32.dp)
                                    .padding(4.dp)
                                    .align(Alignment.Center),
                            onClick = playerConnection::toggleLike,
                        )
                    }
                }
            }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(focusTrapModifier)
        ) {
            if (playerBackground != PlayerBackgroundStyle.DEFAULT) {
                val lyricsScrimAlpha by animateFloatAsState(
                    targetValue = if (state.isExpanded && showLyrics) 0.3f else 0f,
                    animationSpec = tween(durationMillis = 180),
                    label = "lyricsScrimAlpha",
                )
                if (lyricsScrimAlpha > 0.001f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = lyricsScrimAlpha }
                            .background(Color.Black)
                    )
                }
            }
            val isCoverVisible = !showLyrics && !showEmbeddedVideo
            val coverAlpha by animateFloatAsState(
                targetValue = if (isCoverVisible) 1f else 0f,
                animationSpec = tween(durationMillis = 180),
                label = "coverAlpha",
            )
            // distance
            when (LocalConfiguration.current.orientation) {
                Configuration.ORIENTATION_LANDSCAPE -> {
                    Row(
                        modifier =
                            Modifier
                                .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal))
                                .padding(bottom = if (isFullScreen) 0.dp else queueSheetState.collapsedBound + 48.dp),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                        ) {

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier =
                                    Modifier
                                        .weight(1f)
                                        .then(
                                            if (showLyrics && !(isFullScreen && hideStatusBarOnFullscreen)) {
                                                Modifier.windowInsetsPadding(
                                                    WindowInsets.systemBars.only(WindowInsetsSides.Top)
                                                )
                                            } else {
                                                Modifier
                                            }
                                        ),
                            ) {
                                val screenWidth = LocalConfiguration.current.screenWidthDp
                                val thumbnailSize = (screenWidth * 0.4).dp
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer { alpha = coverAlpha },
                                ) {
                                    Thumbnail(
                                        sliderPositionProvider = { sliderPosition },
                                        isVisible = isCoverVisible,
                                        modifier = Modifier.size(thumbnailSize),
                                    )
                                }
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = showEmbeddedVideo && !showLyrics,
                                    enter = fadeIn(tween(180)),
                                    exit = fadeOut(tween(160)),
                                ) {
                                    MusicVideoSurface(
                                        player = playerConnection.player,
                                        artworkUrl = mediaMetadata?.thumbnailUrl,
                                        cornerRadius = ThumbnailCornerRadius,
                                        useSurfaceView = false,
                                        showControls = true,
                                        onFullscreenClick = { isVideoFullscreen = true },
                                        onPiPClick =
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                                {
                                                    context.findActivity()?.let { activity ->
                                                        PictureInPictureHelper.enterPictureInPicture(
                                                            activity = activity,
                                                            isPlaying = isPlaying,
                                                            videoSize = videoSize,
                                                            hasVideo = true,
                                                        )
                                                    }
                                                }
                                            } else {
                                                null
                                            },
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .sizeIn(maxWidth = thumbnailSize * 1.4f)
                                                .padding(horizontal = 16.dp),
                                    )
                                }
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = showLyrics,
                                    enter = fadeIn(tween(180)),
                                    exit = fadeOut(tween(150)),
                                ) {
                                    InlineLyricsView(
                                        mediaMetadata = mediaMetadata,
                                        showLyrics = showLyrics,
                                        sliderPositionProvider = { sliderPosition },
                                    )
                                }
                            }
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier =
                                Modifier
                                    .weight(if (showLyrics) 0.65f else 1f, false)
                                    .windowInsetsPadding(
                                        WindowInsets.systemBars.only(
                                            WindowInsetsSides.Top
                                        )
                                    ),
                        ) {
                            Spacer(Modifier.weight(1f))

                            if (showVideoButton && !showLyrics) {
                                AudioVideoModeSwitcher(
                                    useNewPlayerDesign = useNewPlayerDesign,
                                    isVideoActive = isVideoModeActive,
                                    isResolving = isVideoModeResolving,
                                    contentColor = TextBackgroundColor,
                                    onSongClick = { playerConnection.setVideoMode(false) },
                                    onVideoClick = { playerConnection.setVideoMode(true) },
                                    modifier = Modifier.padding(bottom = 12.dp),
                                )
                            }

                            mediaMetadata?.let {
                                controlsContent(it)
                            }

                            Spacer(Modifier.weight(1f))
                        }
                    }
                }

                else -> {
                    val bottomPadding by animateDpAsState(
                        targetValue = if (isFullScreen) 0.dp else queueSheetState.collapsedBound,
                        label = "bottomPadding",
                    )
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier =
                            Modifier
                                .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal))
                                .padding(bottom = bottomPadding),
                    ) {
                        // Now Playing Header
                        AnimatedVisibility(
                            visible = !isFullScreen && !showLyrics,
                            enter = fadeIn(tween(180)) + expandVertically(tween(200)),
                            exit = fadeOut(tween(120)) + shrinkVertically(tween(180)),
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = PlayerHorizontalPadding)
                                    .padding(top = 40.dp, bottom = 16.dp)
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = stringResource(R.string.now_playing),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextBackgroundColor.copy(alpha = 0.8f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )

                                    Spacer(Modifier.height(4.dp))

                                    // Show queue name dynamically based on current playing context
                                    val queueTitle = when {
                                        mediaMetadata?.album != null -> mediaMetadata?.album?.title.orEmpty()
                                        automix.isNotEmpty() -> "Automix"
                                        currentSong?.song?.title != null -> stringResource(R.string.queue_all_songs)
                                        else -> "Unknown"
                                    }
                                    Text(
                                        text = queueTitle,
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = TextBackgroundColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.basicMarquee()
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(
                            visible = showVideoButton && !isFullScreen && !showLyrics,
                            enter = fadeIn(tween(180)) + expandVertically(tween(200)),
                            exit = fadeOut(tween(120)) + shrinkVertically(tween(180)),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 8.dp),
                            ) {
                                AudioVideoModeSwitcher(
                                    useNewPlayerDesign = useNewPlayerDesign,
                                    isVideoActive = isVideoModeActive,
                                    isResolving = isVideoModeResolving,
                                    contentColor = TextBackgroundColor,
                                    onSongClick = { playerConnection.setVideoMode(false) },
                                    onVideoClick = { playerConnection.setVideoMode(true) },
                                )
                            }
                        }

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .then(
                                        if (showLyrics && !(isFullScreen && hideStatusBarOnFullscreen)) {
                                            Modifier.windowInsetsPadding(
                                                WindowInsets.systemBars.only(WindowInsetsSides.Top)
                                            )
                                        } else {
                                            Modifier
                                        }
                                    ),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer { alpha = coverAlpha },
                            ) {
                                Thumbnail(
                                    sliderPositionProvider = { sliderPosition },
                                    isVisible = isCoverVisible,
                                    modifier = Modifier.nestedScroll(state.preUpPostDownNestedScrollConnection),
                                )
                            }
                            androidx.compose.animation.AnimatedVisibility(
                                visible = showEmbeddedVideo && !showLyrics,
                                enter = fadeIn(tween(180)),
                                exit = fadeOut(tween(160)),
                            ) {
                                MusicVideoSurface(
                                    player = playerConnection.player,
                                    artworkUrl = mediaMetadata?.thumbnailUrl,
                                    cornerRadius = ThumbnailCornerRadius,
                                    useSurfaceView = false,
                                    showControls = true,
                                    onFullscreenClick = { isVideoFullscreen = true },
                                    onPiPClick =
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                            {
                                                context.findActivity()?.let { activity ->
                                                    PictureInPictureHelper.enterPictureInPicture(
                                                        activity = activity,
                                                        isPlaying = isPlaying,
                                                        videoSize = videoSize,
                                                        hasVideo = true,
                                                    )
                                                }
                                            }
                                        } else {
                                            null
                                        },
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = PlayerHorizontalPadding)
                                            .nestedScroll(state.preUpPostDownNestedScrollConnection),
                                )
                            }
                            androidx.compose.animation.AnimatedVisibility(
                                visible = showLyrics,
                                enter = fadeIn(tween(180)),
                                exit = fadeOut(tween(150)),
                            ) {
                                InlineLyricsView(
                                    mediaMetadata = mediaMetadata,
                                    showLyrics = showLyrics,
                                    sliderPositionProvider = { sliderPosition },
                                )
                            }
                        }

                        mediaMetadata?.let {
                            controlsContent(it)
                        }

                        Spacer(Modifier.height(30.dp))
                    }
                }
            }

            AnimatedVisibility(
                visible = !isFullScreen,
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = shrinkVertically(shrinkTowards = Alignment.Top) + slideOutVertically(targetOffsetY = { it }) + fadeOut(),
            ) {
                Queue(
                    state = queueSheetState,
                    playerBottomSheetState = state,
                    navController = navController,
                    backgroundColor =
                        if (useBlackBackground) {
                            Color.Black
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                    onBackgroundColor = onBackgroundColor,
                    TextBackgroundColor = TextBackgroundColor,
                    textButtonColor = textButtonColor,
                    iconButtonColor = iconButtonColor,
                    pureBlack = pureBlack,
                    onShowSleepTimerDialog = { showSleepTimerDialog = true },
                )
            }

            val fullscreenMetadata = mediaMetadata
            if (isVideoFullscreen && isVideoModeActive && !isInPipMode && fullscreenMetadata != null) {
                VideoFullscreenPlayer(
                    mediaMetadata = fullscreenMetadata,
                    onDismiss = { isVideoFullscreen = false },
                    onOpenMenu = {
                        menuState.show {
                            PlayerMenu(
                                mediaMetadata = fullscreenMetadata,
                                navController = navController,
                                playerBottomSheetState = state,
                                onShowDetailsDialog = {
                                    bottomSheetPageState.show {
                                        ShowMediaInfo(fullscreenMetadata.id)
                                    }
                                },
                                onDismiss = menuState::dismiss,
                                onShowSleepTimerDialog = { showSleepTimerDialog = true },
                            )
                        }
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun InlineLyricsView(
    mediaMetadata: MediaMetadata?,
    showLyrics: Boolean,
    sliderPositionProvider: () -> Long?,
) {
    val playerConnection = LocalPlayerConnection.current ?: return
    val currentLyrics by playerConnection.currentLyrics.collectAsStateWithLifecycle(initialValue = null)
    val queueWindows by playerConnection.queueWindows.collectAsStateWithLifecycle(initialValue = emptyList())
    val currentWindowIndex by playerConnection.currentWindowIndex.collectAsStateWithLifecycle(initialValue = -1)
    val lyrics = remember(currentLyrics) { currentLyrics?.lyrics?.trim() }
    val context = LocalContext.current
    val database = LocalDatabase.current
    val coroutineScope = rememberCoroutineScope()

    val lifecycleOwner = LocalLifecycleOwner.current
    var appInForeground by remember {
        mutableStateOf(
            lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED),
        )
    }
    DisposableEffect(lifecycleOwner) {
        val lifecycle = lifecycleOwner.lifecycle
        val observer =
            LifecycleEventObserver { _, _ ->
                appInForeground = lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
            }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    val nextMetadata =
        remember(queueWindows, currentWindowIndex) {
            if (currentWindowIndex >= 0 && currentWindowIndex + 1 < queueWindows.size) {
                queueWindows[currentWindowIndex + 1].mediaItem.metadata
            } else {
                null
            }
        }

    LaunchedEffect(mediaMetadata?.id, currentLyrics) {
        val needsFetch = mediaMetadata != null && (
            currentLyrics == null ||
            currentLyrics?.lyrics == LyricsEntity.LYRICS_NOT_FOUND ||
            !lyricsTextLooksSynced(currentLyrics?.lyrics)
        )
        if (needsFetch) {
            delay(500)
            coroutineScope.launch(Dispatchers.IO) {
                try {
                    val entryPoint =
                        EntryPointAccessors.fromApplication(
                            context.applicationContext,
                            com.anitail.music.di.LyricsHelperEntryPoint::class.java,
                        )
                    val lyricsHelper = entryPoint.lyricsHelper()
                    val fetchedLyricsWithProvider = lyricsHelper.getLyrics(mediaMetadata)
                    val shouldUpsert = currentLyrics == null ||
                        currentLyrics?.lyrics == LyricsEntity.LYRICS_NOT_FOUND ||
                        lyricsTextLooksSynced(fetchedLyricsWithProvider.lyrics)
                    if (shouldUpsert) {
                        database.query {
                            upsert(LyricsEntity(mediaMetadata.id, fetchedLyricsWithProvider.lyrics, fetchedLyricsWithProvider.provider))
                        }
                    }
                } catch (e: Exception) {
                    // Handle error
                }
            }
        }
    }

    // Prefetch lyrics for the next queue item only while the lyrics pane is visible, the app is in the
    // foreground, and the current track's lyrics row has finished loading (avoids competing with the
    // active fetch).
    LaunchedEffect(
        nextMetadata?.id,
        showLyrics,
        appInForeground,
        mediaMetadata?.id,
        currentLyrics,
    ) {
        if (!showLyrics || !appInForeground || nextMetadata == null) return@LaunchedEffect
        val loadedForCurrent =
            currentLyrics?.let { lyrics ->
                mediaMetadata == null || lyrics.id == mediaMetadata.id
            } == true
        if (mediaMetadata != null && !loadedForCurrent) return@LaunchedEffect
        val nextId = nextMetadata.id
        delay(400)
        if (!showLyrics || !appInForeground || !isActive) return@LaunchedEffect
        withContext(Dispatchers.IO) {
            try {
                val existing = database.lyrics(nextId).first()
                val needsNextFetch = existing == null ||
                    existing.lyrics == LyricsEntity.LYRICS_NOT_FOUND ||
                    !lyricsTextLooksSynced(existing.lyrics)
                if (!needsNextFetch) return@withContext
                val entryPoint =
                    EntryPointAccessors.fromApplication(
                        context.applicationContext,
                        com.anitail.music.di.LyricsHelperEntryPoint::class.java,
                    )
                val lyricsHelper = entryPoint.lyricsHelper()
                val fetched = lyricsHelper.getLyrics(nextMetadata)
                val shouldUpsert = existing == null ||
                    existing.lyrics == LyricsEntity.LYRICS_NOT_FOUND ||
                    lyricsTextLooksSynced(fetched.lyrics)
                if (shouldUpsert) {
                    database.query {
                        upsert(LyricsEntity(nextId, fetched.lyrics, fetched.provider))
                    }
                }
            } catch (_: Exception) {
            }
        }
    }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
    ) {
        when {
            lyrics == null -> {
                ContainedLoadingIndicator()
            }

            lyrics == LyricsEntity.LYRICS_NOT_FOUND -> {
                Text(
                    text = stringResource(R.string.lyrics_not_found),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                    textAlign = TextAlign.Center,
                )
            }

            else -> {
                val lyricsContent: @Composable () -> Unit = {
                    Lyrics(
                        sliderPositionProvider = sliderPositionProvider,
                        modifier = Modifier.padding(horizontal = 24.dp),
                        showLyrics = showLyrics,
                    )
                }
                ProvideTextStyle(
                    value =
                        MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center,
                        ),
                ) {
                    lyricsContent()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlayerSeekBarSection(
    positionProvider: () -> Long,
    durationProvider: () -> Long,
    sliderPosition: Long?,
    onSliderPositionChange: (Long?) -> Unit,
    onSeekCommit: (targetPos: Long, sendJam: Boolean) -> Unit,
    sliderStyle: SliderStyle,
    isPlaying: Boolean,
    isTelevision: Boolean,
    textButtonColor: Color,
    textBackgroundColor: Color,
) {
    val position = positionProvider()
    val duration = durationProvider()

    val sliderTvModifier =
        if (isTelevision) {
            Modifier
                .tvFocusable(shape = RoundedCornerShape(8.dp))
                .onKeyEvent { keyEvent ->
                    if (keyEvent.type == KeyEventType.KeyDown) {
                        when (keyEvent.key) {
                            Key.DirectionLeft -> {
                                val newPos = ((sliderPosition ?: position) - 10000).coerceAtLeast(0)
                                onSeekCommit(newPos, false)
                                true
                            }

                            Key.DirectionRight -> {
                                val newPos = ((sliderPosition ?: position) + 10000).coerceAtMost(duration)
                                onSeekCommit(newPos, false)
                                true
                            }

                            else -> false
                        }
                    } else {
                        false
                    }
                }
        } else {
            Modifier
        }

    val currentOnSliderPositionChange by rememberUpdatedState(onSliderPositionChange)
    val currentOnSeekCommit by rememberUpdatedState(onSeekCommit)
    val pendingSeekPosition = remember { arrayOf<Long?>(null) }

    val handleValueChange: (Float) -> Unit = { newValue ->
        val targetPos = newValue.toLong()
        pendingSeekPosition[0] = targetPos
        currentOnSliderPositionChange(targetPos)
    }
    val handleValueChangeFinished: (Boolean) -> Unit = { sendJam ->
        val targetPos = pendingSeekPosition[0] ?: sliderPosition
        pendingSeekPosition[0] = null
        targetPos?.let { currentOnSeekCommit(it, sendJam) }
        currentOnSliderPositionChange(null)
    }

    when (sliderStyle) {
        SliderStyle.DEFAULT -> {
            Slider(
                value = (sliderPosition ?: position).toFloat(),
                valueRange = 0f..(if (duration == C.TIME_UNSET || duration <= 0L) 1f else duration.toFloat()),
                onValueChange = handleValueChange,
                onValueChangeFinished = { handleValueChangeFinished(true) },
                colors = PlayerSliderColors.defaultSliderColors(textButtonColor),
                modifier =
                    Modifier
                        .padding(horizontal = PlayerHorizontalPadding)
                        .then(sliderTvModifier),
            )
        }

        SliderStyle.SQUIGGLY -> {
            WavySlider(
                value = (sliderPosition ?: position).toFloat(),
                valueRange = 0f..(if (duration == C.TIME_UNSET || duration <= 0L) 1f else duration.toFloat()),
                onValueChange = handleValueChange,
                onValueChangeFinished = { handleValueChangeFinished(true) },
                colors = PlayerSliderColors.squigglySliderColors(textButtonColor),
                isPlaying = isPlaying,
                modifier =
                    Modifier
                        .padding(horizontal = PlayerHorizontalPadding)
                        .then(sliderTvModifier),
            )
        }

        SliderStyle.SLIM -> {
            val range = 0f..(if (duration == C.TIME_UNSET || duration <= 0L) 1f else duration.toFloat())
            val currentValue = (sliderPosition ?: position).toFloat().coerceIn(range.start, range.endInclusive)
            val sliderState =
                remember(range) {
                    SliderState(
                        value = currentValue,
                        trackRange = range,
                    )
                }
            sliderState.value = currentValue
            Slider(
                state = sliderState,
                onValueChange = handleValueChange,
                onValueChangeFinished = { handleValueChangeFinished(false) },
                thumb = { Spacer(modifier = Modifier.size(0.dp)) },
                track = { currentSliderState ->
                    PlayerSliderTrack(
                        sliderState = currentSliderState,
                        colors = PlayerSliderColors.slimSliderColors(textButtonColor),
                    )
                },
                modifier =
                    Modifier
                        .padding(horizontal = PlayerHorizontalPadding)
                        .then(sliderTvModifier),
            )
        }
    }

    Spacer(Modifier.height(4.dp))

    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = PlayerHorizontalPadding + 4.dp),
    ) {
        Text(
            text = makeTimeString(sliderPosition ?: position),
            style = MaterialTheme.typography.labelMedium,
            color = textBackgroundColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        Text(
            text = if (duration != C.TIME_UNSET) makeTimeString(duration) else "",
            style = MaterialTheme.typography.labelMedium,
            color = textBackgroundColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
