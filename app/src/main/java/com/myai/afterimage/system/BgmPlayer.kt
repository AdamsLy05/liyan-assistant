/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.system

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.myai.afterimage.MainActivity
import com.myai.afterimage.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 背景音乐（旧版 20 首内置曲目的轻量版）。
 *
 * 【为什么不打包 20 首】旧版那 20 首 156MB，占安装包的 85%；
 * 而这个 App 现在的包是 2.3MB。为了"能边写边听"把包撑到 150MB 不划算，
 * 所以改成**读用户手机里的音乐**：列表存 uri（SAF 授权），播放走 MediaPlayer。
 *
 * 【5.0.x 起：真后台播放】以前只在界面可见时响（MediaPlayer 挂在 App 进程的 object 上，
 * 一退到后台系统随时可以掐掉）。现在播放器落在 [BgmPlaybackService]（前台服务 + 通知），
 * 这个 object 退化成**门面**：
 *  - 对界面：`playing` / `currentTitle` 两条 StateFlow + `play/pause/resume/stop` 四个动作，
 *    **签名和语义都与旧版一致**，`BgmScreen` 一行都不用改；
 *  - 对服务：只把命令写成 Intent 发过去（`ACTION_PLAY/PAUSE/RESUME/STOP`），
 *    服务的状态再回写到这两条 flow 上 —— 界面永远只看 flow，不直接摸 MediaPlayer。
 *
 * 为什么把 MediaPlayer 放服务而不是留在这里：前台服务的存活由系统保证（有通知），
 * 而一个普通 object 里的 MediaPlayer 属于"进程内私有播放"，退到后台没有任何契约。
 * 服务一旦被系统回收，`onDestroy` 会把 flow 归零，界面不会留着"正在放"的假象。
 *
 * 【不做的事】不做播放列表拖拽、不做歌词、不做均衡器、不做系统级媒体控制条（MediaSession）。
 *
 * 【音频焦点：让路，不是抢占】播放前会向系统申请一次音频焦点，别的 App 要出声、来电、
 * 播报导航时我们让开；耳机一拔就停。这一层落在 [BgmPlaybackService] 里，本 object 的
 * 对外签名、界面语义、通知行为都没有变。
 */
object BgmPlayer {

    /**
     * application context，只用来给服务发命令。
     * `pause()/resume()/stop()` 没有 Context 参数（旧签名不能改），所以在这里留一份；
     * 没 play 过时它是 null，这三个动作就是空操作 —— 与旧版"player 为 null"时一致。
     */
    private var appContext: Context? = null

    private val _playing = MutableStateFlow(false)
    val playing: StateFlow<Boolean> = _playing.asStateFlow()

    private val _currentTitle = MutableStateFlow("")
    val currentTitle: StateFlow<String> = _currentTitle.asStateFlow()

    /** 播放列表中某一首；已在播同一首时只切换播放/暂停 */
    fun play(context: Context, uri: Uri, title: String) {
        val app = context.applicationContext
        appContext = app
        // 同一首且正在放：这次点击的意思是"暂停"（列表行的开关语义，与拆分前一致）
        if (title.isNotBlank() && _currentTitle.value == title && _playing.value) {
            pause()
            return
        }
        send(app, BgmPlaybackService.ACTION_PLAY, uri.toString(), title)
    }

    fun pause() {
        val wasPlaying = _playing.value
        _playing.value = false
        if (wasPlaying) send(appContext, BgmPlaybackService.ACTION_PAUSE, null, null)
    }

    fun resume() {
        if (_currentTitle.value.isBlank()) return
        send(appContext, BgmPlaybackService.ACTION_RESUME, null, _currentTitle.value)
    }

    fun stop() {
        _playing.value = false
        _currentTitle.value = ""
        send(appContext, BgmPlaybackService.ACTION_STOP, null, null)
    }

    // ------------------------------------------------ 服务回写（只给 BgmPlaybackService 用）

    /** 真的开始出声了：这时候才认"在放这一首"（与拆分前"onPrepared 才算数"一致） */
    internal fun onPrepared(title: String) {
        _currentTitle.value = title
        _playing.value = true
    }

    internal fun onPlayingChanged(playing: Boolean) {
        _playing.value = playing
    }

    /** 服务没了（主动停、出错、被系统回收）：界面回到"没有在放" */
    internal fun onStopped() {
        _playing.value = false
        _currentTitle.value = ""
    }

    private fun send(context: Context?, action: String, uri: String?, title: String?) {
        val ctx = context ?: return
        val intent = Intent(ctx, BgmPlaybackService::class.java).setAction(action)
        if (uri != null) intent.putExtra(BgmPlaybackService.EXTRA_URI, uri)
        if (title != null) intent.putExtra(BgmPlaybackService.EXTRA_TITLE, title)
        runCatching {
            if (action == BgmPlaybackService.ACTION_PLAY) {
                // 播放要进前台；暂停/继续/停止只是给已有服务发命令，用普通 startService
                ContextCompat.startForegroundService(ctx, intent)
            } else {
                ctx.startService(intent)
            }
        }.onFailure {
            // 起不来（后台限制/服务被禁）时不能假装在放
            _playing.value = false
        }
    }
}

/**
 * 背景音乐的**前台服务**：持有 MediaPlayer、挂常驻通知、收播放控制命令。
 *
 * 为什么需要它：Android 8 起，界面不可见后系统随时可以回收进程；只有前台服务
 * （startForeground + 通知）才是"我要继续放"的合法契约。旧版明确没做这一层，
 * 所以只在前台响。
 *
 * 通知里的「暂停/播放」「停止」走 PendingIntent.getService 回到这里，
 * 因此锁屏/后台也能控制，不需要 MediaSession 控制条（本项目未引入 androidx.media 依赖，
 * 真要做系统级媒体控制时再加）。
 *
 * 【系统级音频契约：两件事，都不加依赖】
 *  1. **音频焦点**（`AudioManager.requestAudioFocus` + `AudioFocusRequest`，API 26 起可用，
 *     本工程 minSdk 26 正好够）：播放前申请 `AUDIOFOCUS_GAIN`，**拿到才出声**；
 *     `AUDIOFOCUS_LOSS` 暂停、`AUDIOFOCUS_LOSS_TRANSIENT` 暂停、`AUDIOFOCUS_GAIN` 恢复，
 *     而恢复只在"上一次暂停是失焦造成的"时发生 —— 用户自己按的暂停不会被一段提示音续回去。
 *  2. **耳机拔出**：注册 `AudioManager.ACTION_AUDIO_BECOMING_NOISY` 广播，外部输出一断就暂停，
 *     不会突然从扬声器外放（地铁上最尴尬的那一幕）。
 * 停止与销毁时都会 `abandonAudioFocus` 并 `unregisterReceiver`，不留占有。
 *
 * 与 [BgmPlayer] 的分工：这里只管"声音和通知"，界面要看的两个状态由
 * [BgmPlayer.onPrepared] / [BgmPlayer.onPlayingChanged] / [BgmPlayer.onStopped] 回写。
 */
class BgmPlaybackService : Service() {

    private var player: MediaPlayer? = null
    private var currentTitle: String = ""

    // ---------------------------------------------------------------- 焦点与拔出：状态

    /** 焦点开关；拿不到就是"这台机器没有音频服务"，那种情况下一切播放都不该开始 */
    private var audioManager: AudioManager? = null

    /**
     * 焦点申请**复用同一个请求对象**：每次播放都 new 一个会让系统把旧请求留在队列里，
     * 回调也可能落到已经不存在的实例上。
     */
    private var focusRequest: AudioFocusRequest? = null

    /** 当前是否持有焦点（GAIN 之后、LOSS 之前为 true） */
    private var hasAudioFocus = false

    /**
     * 「这次暂停是失焦造成的吗」。
     *
     * 只有它为 true，`AUDIOFOCUS_GAIN` 回来才自动续播。用户自己按的暂停、点通知里的
     * 暂停、耳机拔出造成的暂停都必须把它清成 false —— 否则 App 会自作主张地把
     * 用户放下的音乐重新放起来。
     */
    private var pausedByFocusLoss = false

    /** 广播只注册一次；重复注册会在 `onDestroy` 里漏注销 */
    private var noisyReceiverRegistered = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
        // AudioManager 是常量服务，正常不会拿不到；拿不到时 acquireAudioFocus() 一律返回 false，
        // 也就是"不抢声音、不播放"，而不是无视焦点直接响
        audioManager = getSystemService(AudioManager::class.java)
        registerNoisyReceiver()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY -> onPlayCommand(intent)
            ACTION_PAUSE -> onUserPause()
            ACTION_RESUME -> onResumeCommand()
            ACTION_TOGGLE -> if (isPlaying()) onUserPause() else onResumeCommand()
            ACTION_STOP -> stopPlayback()
            else -> if (player == null) stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        releasePlayer()
        // 交还声音通道、摘掉广播：服务没了还占着焦点，别的 App 会以为"有人在放"
        abandonAudioFocus()
        unregisterNoisyReceiver()
        BgmPlayer.onStopped()
        super.onDestroy()
    }

    // ---------------------------------------------------------------- 命令

    private fun onPlayCommand(intent: Intent?) {
        val uriStr = intent?.getStringExtra(EXTRA_URI).orEmpty()
        val title = intent?.getStringExtra(EXTRA_TITLE).orEmpty()
        // startForegroundService 要求 5 秒内进前台：先把通知挂上，再慢慢 prepare
        goForeground()
        if (uriStr.isBlank()) {
            stopPlayback()
            return
        }
        // 同一首：从暂停处继续（保留播放位置），不重建 MediaPlayer
        val same = player != null && title.isNotBlank() && currentTitle == title
        currentTitle = title
        if (same) resumePlayer() else startTrack(Uri.parse(uriStr))
    }

    /**
     * 用户主动暂停（点界面、点通知、耳机拔出）。
     *
     * 与失焦暂停的区别只有一条：**这不是"等焦点回来就接着放"的暂停**，所以先把原因标记清掉，
     * 再走统一的暂停路径 —— 否则 `AUDIOFOCUS_GAIN` 一到，App 就会把用户放下的音乐重新放起来。
     */
    private fun onUserPause() {
        pausedByFocusLoss = false
        onPauseCommand()
    }

    /**
     * 暂停的唯一实现：停声音、回写状态、刷新通知。
     *
     * 谁调它都行，但**调用前必须把 [pausedByFocusLoss] 设成正确的原因**：
     * 它决定了两件事 —— 要不要交还焦点，以及将来 GAIN 回来时要不要自动续播。
     */
    private fun onPauseCommand() {
        runCatching { if (player?.isPlaying == true) player?.pause() }
        BgmPlayer.onPlayingChanged(false)
        if (player == null) {
            // 服务还在但播放器没了（进程被重建过）：别留一个假的"已暂停"
            BgmPlayer.onStopped()
            stopSelf()
            return
        }
        // 暂停时保持前台与通知：这样从通知/锁屏点「播放」能接着放
        goForeground()
        // 不是失焦造成的暂停 → 把焦点交还，让别的 App 能出声；下次点「播放」时重新申请。
        // 失焦暂停绝不能走到这里：一放弃，GAIN 回调就永远不会来，自动续播也就废了
        if (!pausedByFocusLoss) abandonAudioFocus()
    }

    private fun onResumeCommand() = resumePlayer()

    private fun resumePlayer() {
        val p = player
        if (p == null) {
            BgmPlayer.onStopped()
            stopForegroundCompat()
            stopSelf()
            return
        }
        // 续播同样要先"有资格出声"：焦点申请不到就保持暂停，通知如实显示「已暂停」
        // （失焦后的 GAIN 回调进来时焦点已经在我们手上，这里不会重复申请）
        if (!acquireAudioFocus()) {
            BgmPlayer.onPlayingChanged(false)
            goForeground()
            return
        }
        // 正在 prepare 时 start() 会抛 IllegalStateException：那就不算"在放"，
        // 等 onPrepared 回调再置位（与旧版只认 onPrepared 的口径一致）
        val started = runCatching { p.start(); p.isPlaying }.getOrDefault(false)
        BgmPlayer.onPlayingChanged(started)
        goForeground()
    }

    private fun stopPlayback() {
        releasePlayer()
        BgmPlayer.onStopped()
        // stopSelf() 是异步的：中间这几帧不该继续占着焦点、也不该再收「耳机拔出」
        abandonAudioFocus()
        unregisterNoisyReceiver()
        stopForegroundCompat()
        stopSelf()
    }

    // ---------------------------------------------------------------- 播放器

    private fun startTrack(uri: Uri) {
        releasePlayer()
        // 拿不到焦点就别开始：宁可这一首不放，也不要和来电/别的播放器一起响
        if (!acquireAudioFocus()) {
            failPlayback()
            return
        }
        val p = MediaPlayer()
        player = p
        runCatching {
            p.setAudioAttributes(mediaAttributes())
            p.setDataSource(this, uri)
            p.isLooping = true
            p.setOnPreparedListener {
                // 准备期间可能已经被别的 App 拿走声音（来电、语音播报）：这时不要硬起播，
                // 停在"已准备好、等焦点回来"的状态，通知如实显示「已暂停」
                if (!hasAudioFocus) {
                    pausedByFocusLoss = true
                    BgmPlayer.onPlayingChanged(false)
                    goForeground()
                } else {
                    it.start()
                    BgmPlayer.onPrepared(currentTitle)
                    goForeground()   // 通知从「已暂停」换成「正在播放」
                }
            }
            p.setOnErrorListener { _, _, _ ->
                failPlayback()
                true
            }
            p.prepareAsync()
        }.onFailure { failPlayback() }
    }

    /** 放不出来（文件被删、SAF 权限失效、解码失败）：停服务并把状态归零，不能装作在放 */
    private fun failPlayback() {
        releasePlayer()
        BgmPlayer.onPlayingChanged(false)
        // 这一首根本没响：焦点没有继续持有的理由
        abandonAudioFocus()
        stopForegroundCompat()
        stopSelf()
    }

    private fun isPlaying(): Boolean =
        runCatching { player?.isPlaying == true }.getOrDefault(false)

    private fun releasePlayer() {
        runCatching { player?.stop() }
        runCatching { player?.release() }
        player = null
    }

    // ---------------------------------------------------------------- 音频焦点

    /*
     * 前台服务只解决"进程不被杀"，不解决"该不该出声"。没有焦点时，用户接电话、别的 App 放歌，
     * 理砚照样在响 —— 系统不会替我们判断，只会让我们和对方一起响。
     *
     * 所以：**播放前申请，拿到才播；丢了按系统给的语义让路。**
     *
     * 请求类型选 `AUDIOFOCUS_GAIN` 而不是 `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`：
     * 背景音乐是陪伴型的，被别的 App 打断时宁可整段停住，也不要忽大忽小地"压着放"，
     * 因此 `setWillPauseWhenDucked(false)` —— 这个工程里没有"降低音量继续"的分支。
     */

    /** 与播放器同一套属性：焦点请求和实际出声对不上时，部分 ROM 会按另一个用途计算音量 */
    private fun mediaAttributes(): AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()

    /**
     * 焦点回调。回调在服务所在的（主）线程派发，与命令处理同一条线程，不需要额外同步。
     */
    private val audioFocusListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_GAIN -> {
                hasAudioFocus = true
                // 只有"上次暂停是失焦造成的"才自动续播；用户自己按的暂停保持暂停
                if (pausedByFocusLoss) {
                    pausedByFocusLoss = false
                    if (player != null) resumePlayer() else BgmPlayer.onPlayingChanged(false)
                }
            }

            AudioManager.AUDIOFOCUS_LOSS -> {
                // 永久丢失：系统已经把我们踢下来，不会再补 GAIN。这次暂停不算"因失焦暂停"
                // （不自动续播），下次点播放时重新申请一次焦点即可
                hasAudioFocus = false
                pausedByFocusLoss = false
                onPauseCommand()
            }

            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                // 短暂丢失（来电、导航播报、别的 App 临时要声音）：暂停并记住原因，等 GAIN 接上
                hasAudioFocus = false
                pauseForFocusLoss()
            }

            // AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK 不会到达：我们请求的是 GAIN，系统手上没有
            // "你可以小声继续"这个选项可以给我们。留这个分支只是把话说明白，不是空实现遗漏。
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> Unit

            else -> Unit
        }
    }

    /**
     * 短暂失焦造成的暂停。
     *
     * 故意走与"用户点暂停"同一条路径（[onPauseCommand]）：通知文案、状态回写、
     * 前台服务的续命都只有一份实现 —— 区别只在 [pausedByFocusLoss] 这个"原因"标记。
     *
     * 标记必须在调用**之前**写好：`onPauseCommand` 靠它决定"要不要交还焦点"。
     * 判"要不要记"看的是播放器还在不在，而不是此刻是否正在出声：prepare 途中被抢走焦点时
     * 也要记，否则 GAIN 回来后 `onPrepared` 会直接起播，把"暂停过"变成"没停过"。
     */
    private fun pauseForFocusLoss() {
        pausedByFocusLoss = player != null
        onPauseCommand()
    }

    /**
     * 申请焦点。
     *
     * 已持有就直接返回 true（重复申请会让系统重复回调，GAIN 会来两遍）。
     * 申请失败（被别的 App 拒、系统暂时不给）一律当作"这次不播"。
     */
    private fun acquireAudioFocus(): Boolean {
        if (hasAudioFocus) return true
        val am = audioManager ?: return false
        val granted = runCatching {
            am.requestAudioFocus(ensureFocusRequest()) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }.getOrDefault(false)
        hasAudioFocus = granted
        return granted
    }

    /** 交还焦点。停止、销毁、用户暂停、播放失败时调用；短暂失焦时**不能**调用 */
    private fun abandonAudioFocus() {
        val am = audioManager
        val req = focusRequest
        if (am != null && req != null) runCatching { am.abandonAudioFocusRequest(req) }
        hasAudioFocus = false
        pausedByFocusLoss = false
    }

    /** 请求对象只建一次：[AudioFocusRequest] 自带回调，重建会把旧回调留在系统里 */
    private fun ensureFocusRequest(): AudioFocusRequest =
        focusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(mediaAttributes())
            .setWillPauseWhenDucked(false)
            .setOnAudioFocusChangeListener(audioFocusListener)
            .build()
            .also { focusRequest = it }

    // ---------------------------------------------------------------- 耳机拔出

    /*
     * `ACTION_AUDIO_BECOMING_NOISY` 是系统在"音频要从扬声器出来了"之前发的广播：
     * 拔耳机、断蓝牙、切走输出设备。不处理它的后果就是"耳机一拔，音乐冲着整车厢外放"。
     *
     * 这是唯一新增的广播接收器，且只在本服务存活期间注册：服务一停就注销，
     * 不常驻、不静态声明（Manifest 一行没改）。
     */

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != AudioManager.ACTION_AUDIO_BECOMING_NOISY) return
            // 耳机没了属于"用户级暂停"：不自动续播（换有线/蓝牙接上后要用户自己点播放），
            // 同时交还焦点 —— 这时候我们已经不该出声了
            onUserPause()
        }
    }

    /**
     * 注册拔出广播。
     *
     * API 33 起 `registerReceiver` 必须声明导出性（`RECEIVER_NOT_EXPORTED`，
     * 这是发给本 App 自己的系统广播，没有理由让外部应用能伪造）；
     * 低版本没有这个重载，走旧的两参版本 —— 所以这里是显式版本分支，不是风格问题。
     */
    @Suppress("UnspecifiedRegisterReceiverFlag")   // 低版本走两参重载是刻意的版本分支，不是漏写导出性
    private fun registerNoisyReceiver() {
        if (noisyReceiverRegistered) return
        val filter = IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
        noisyReceiverRegistered = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(noisyReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(noisyReceiver, filter)
            }
            true
        }.getOrDefault(false)
    }

    private fun unregisterNoisyReceiver() {
        if (!noisyReceiverRegistered) return
        runCatching { unregisterReceiver(noisyReceiver) }
        noisyReceiverRegistered = false
    }

    // ---------------------------------------------------------------- 通知

    private fun ensureChannel() {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(CHANNEL_ID) != null) return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "背景音乐", NotificationManager.IMPORTANCE_LOW).apply {
                description = "后台播放时的控制条"
                setShowBadge(false)
            }
        )
    }

    /** 前台服务必须挂通知；重复调用就是刷新内容（暂停↔播放） */
    private fun goForeground() {
        runCatching { startForeground(NOTIFY_ID, buildNotification()) }
    }

    private fun stopForegroundCompat() {
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
    }

    private fun buildNotification(): Notification {
        val open = PendingIntent.getActivity(
            this, REQ_OPEN,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val toggle = PendingIntent.getService(
            this, REQ_TOGGLE,
            Intent(this, BgmPlaybackService::class.java).setAction(ACTION_TOGGLE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stop = PendingIntent.getService(
            this, REQ_STOP,
            Intent(this, BgmPlaybackService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val playing = isPlaying()
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(currentTitle.ifBlank { "背景音乐" })
            .setContentText(if (playing) "正在播放" else "已暂停")
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(
                if (playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                if (playing) "暂停" else "播放",
                toggle
            )
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "停止", stop)
            .build()
    }

    companion object {

        const val ACTION_PLAY = "com.myai.afterimage.action.BGM_PLAY"
        const val ACTION_PAUSE = "com.myai.afterimage.action.BGM_PAUSE"
        const val ACTION_RESUME = "com.myai.afterimage.action.BGM_RESUME"
        const val ACTION_TOGGLE = "com.myai.afterimage.action.BGM_TOGGLE"
        const val ACTION_STOP = "com.myai.afterimage.action.BGM_STOP"

        const val EXTRA_URI = "com.myai.afterimage.extra.BGM_URI"
        const val EXTRA_TITLE = "com.myai.afterimage.extra.BGM_TITLE"

        private const val CHANNEL_ID = "bgm_playback"
        private const val NOTIFY_ID = 1002
        private const val REQ_OPEN = 0
        private const val REQ_TOGGLE = 1
        private const val REQ_STOP = 2
    }
}
