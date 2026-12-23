package hu.steintyqsou.grannylauncher.ui

import android.Manifest
import android.app.RecoverableSecurityException
import android.content.pm.PackageManager
import android.os.Build
import android.graphics.SurfaceTexture
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.OrientationEventListener
import android.view.Surface
import android.view.TextureView
import android.widget.SeekBar
import android.provider.MediaStore
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import hu.steintyqsou.grannylauncher.R
import hu.steintyqsou.grannylauncher.core.CallDuration
import hu.steintyqsou.grannylauncher.core.ImageGrid
import hu.steintyqsou.grannylauncher.core.Tilt
import hu.steintyqsou.grannylauncher.databinding.FragmentGalleryBinding
import hu.steintyqsou.grannylauncher.databinding.ItemGalleryBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Galéria: a telefon képei és videói rácsban, a legújabb elöl.
 *
 * Egy elemet megnyitva fölül három gomb: piros kuka (törlés, megerősítéssel),
 * kék megosztás (képes üzenetbe — csak képnél, és csak ha az MMS-küldés be van
 * kapcsolva), és az X, ami visszavisz a rácshoz.
 */
class GalleryFragment : Fragment() {

    private var _binding: FragmentGalleryBinding? = null
    private val binding get() = _binding!!

    private val viewModel: LauncherViewModel by activityViewModels()
    private val host get() = requireActivity() as MainActivity

    private lateinit var arrows: ScrollArrows
    private val adapter = MediaAdapter()
    private var cellPx = 0
    private var open: MediaItem? = null
    private var askedPermission = false

    private lateinit var zoomer: ZoomPanController
    private var player: MediaPlayer? = null
    private var surface: Surface? = null
    private val handler = Handler(Looper.getMainLooper())

    /**
     * Fektetett telefonnal a fekvő kép és videó elfordul, és kitölti a
     * képernyő hosszát. A launcher maga álló marad (védett mód), ezért a
     * gyorsulásmérőből olvassuk ki, hogyan tartják.
     */
    private var contentRotation = 0
    private val tilt by lazy {
        object : OrientationEventListener(requireContext()) {
            override fun onOrientationChanged(degrees: Int) {
                val next = Tilt.contentRotation(
                    if (degrees == ORIENTATION_UNKNOWN) Tilt.UNKNOWN else degrees,
                    contentRotation,
                )
                if (next != contentRotation) {
                    contentRotation = next
                    if (_binding != null) zoomer.setRotation(next)
                }
            }
        }
    }

    /** Lejatszas kozben negyedmasodpercenkent frissul az ido es a csuszka. */
    private val ticker = object : Runnable {
        override fun run() {
            showPosition()
            if (player?.isPlaying == true) handler.postDelayed(this, TICK_MS)
        }
    }

    /**
     * Más app által készített kép törléséhez a rendszer engedélyt kér. A
     * saját kamerával készítettet a launcher kérdés nélkül törölheti.
     */
    private val deleteConsent =
        registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
            if (result.resultCode == android.app.Activity.RESULT_OK) afterDelete()
        }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentGalleryBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.title.screenTitle.setText(R.string.gallery_title)
        StatusBarBinder.bind(binding.statusBar, viewLifecycleOwner, requireContext())
        arrows = ScrollArrows(binding.arrows.scrollUp, binding.arrows.scrollDown, binding.arrows.root)

        val press = host.pressMode
        binding.close.onPress(press) { closeViewer() }
        binding.delete.onPress(press) { open?.let(::confirmDelete) }
        binding.share.onPress(press) { open?.let(::share) }
        binding.back.root.onPress(press) {
            if (open != null) closeViewer() else host.goBack(Screen.GALLERY.backTarget())
        }
        // A nezo: a csuszka nagyit, az ujj a nagyitott kepen mozgat; videon a
        // koppintas indit es megallit.
        zoomer = ZoomPanController(binding.zoomRow.zoom) { if (open?.isVideo == true) togglePlay() }
        binding.playBadge.setOnClickListener { togglePlay() }
        binding.playPause.onPress(press) { togglePlay() }
        binding.position.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar, progress: Int, fromUser: Boolean) {
                // Az idoben huzva a video odaugrik, es az ido is kovet.
                if (fromUser) {
                    player?.seekTo(progress)
                    showTime(progress)
                }
            }

            override fun onStartTrackingTouch(bar: SeekBar) = Unit
            override fun onStopTrackingTouch(bar: SeekBar) = Unit
        })
        binding.viewerVideo.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
            override fun onSurfaceTextureAvailable(texture: SurfaceTexture, width: Int, height: Int) {
                open?.takeIf { it.isVideo }?.let { startPlayer(it, texture) }
            }

            override fun onSurfaceTextureSizeChanged(texture: SurfaceTexture, width: Int, height: Int) = Unit
            override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean {
                releasePlayer()
                return true
            }

            override fun onSurfaceTextureUpdated(texture: SurfaceTexture) = Unit
        }

        binding.grid.post {
            val b = _binding ?: return@post
            val width = b.grid.width - b.grid.paddingStart - b.grid.paddingEnd
            val density = resources.displayMetrics.density
            val columns = ImageGrid.columns((width / density).toInt())
            cellPx = width / columns - (8 * density).toInt()
            b.grid.layoutManager = GridLayoutManager(requireContext(), columns)
            b.grid.adapter = adapter
            arrows.bindTo(b.grid, viewModel.settings.value?.fingerScrollEnabled ?: true)
            load()
        }
    }

    override fun onResume() {
        super.onResume()
        if (cellPx > 0 && adapter.items.isEmpty()) load()
        if (tilt.canDetectOrientation()) tilt.enable()
    }

    private fun permissions(): List<String> = buildList {
        add(MainActivity.IMAGE_PERMISSION)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.READ_MEDIA_VIDEO)
    }

    private fun load() {
        val context = requireContext()
        val missing = permissions().filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
        if (MainActivity.IMAGE_PERMISSION in missing) {
            if (!askedPermission) host.requestPermissions(missing)
            askedPermission = true
            showEmpty(R.string.gallery_no_permission)
            return
        }
        viewLifecycleOwner.lifecycleScope.launch {
            val items = withContext(Dispatchers.IO) { MediaQuery.all(context) }
            val b = _binding ?: return@launch
            adapter.items = items
            b.empty.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
            if (items.isEmpty()) b.empty.setText(R.string.gallery_empty)
            arrows.refresh()
        }
    }

    private fun showEmpty(text: Int) {
        val b = _binding ?: return
        b.empty.setText(text)
        b.empty.visibility = View.VISIBLE
    }

    private fun openItem(item: MediaItem) {
        open = item
        binding.gridBox.visibility = View.GONE
        binding.viewer.visibility = View.VISIBLE
        // Megosztas csak kepnel (a video tul nagy egy MMS-hez), es csak ha a
        // kepkuldes be van kapcsolva.
        val canShare = !item.isVideo && (viewModel.settings.value?.mmsSendEnabled ?: false)
        binding.share.visibility = if (canShare) View.VISIBLE else View.GONE
        releasePlayer()
        binding.playerControls.visibility = if (item.isVideo) View.VISIBLE else View.GONE
        if (item.isVideo) {
            binding.viewerImage.visibility = View.GONE
            binding.viewerVideo.visibility = View.VISIBLE
            binding.playBadge.visibility = View.VISIBLE
            binding.position.progress = 0
            showTime(0)
            zoomer.attach(binding.viewerVideo)
            zoomer.setRotation(contentRotation)
            // Ha a felulet mar kesz, rogton indulhat; kulonben a figyelo inditja.
            binding.viewerVideo.surfaceTexture?.let { startPlayer(item, it) }
        } else {
            binding.viewerVideo.visibility = View.GONE
            binding.playBadge.visibility = View.GONE
            binding.viewerImage.visibility = View.VISIBLE
            zoomer.attach(binding.viewerImage)
            zoomer.setRotation(contentRotation)
            ImageLoader.image(binding.viewerImage, item.uri.toString(), VIEWER_SIDE_PX, item.orientation) {
                zoomer.reset(it.width, it.height)
            }
        }
    }

    /** A videó előkészítése; elindítani a gombbal vagy koppintással lehet. */
    private fun startPlayer(item: MediaItem, texture: SurfaceTexture) {
        if (player != null) return
        val s = Surface(texture)
        surface = s
        // A video valodi (elforgatott) merete a fajlbol: a fektetve vagy
        // allva rogzitett video a tarolt kepkockak elforgatasaval all ossze.
        val shown = videoShownSize(item)
        player = runCatching {
            MediaPlayer().apply {
                setDataSource(requireContext(), item.uri)
                setSurface(s)
                setOnPreparedListener { mp ->
                    binding.position.max = mp.duration
                    val (w, h) = shown ?: (mp.videoWidth to mp.videoHeight)
                    zoomer.setContentSize(w, h)
                    showPosition()
                }
                setOnCompletionListener { renderPlayState() }
                prepareAsync()
            }
        }.getOrNull()
    }

    /** A videó mérete úgy, ahogy állnia kell (a tárolt forgatással együtt). */
    private fun videoShownSize(item: MediaItem): Pair<Int, Int>? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(requireContext(), item.uri)
            val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull()
            val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull() ?: 0
            if (w == null || h == null) null
            else if (Tilt.isSideways(rotation)) h to w else w to h
        } catch (e: RuntimeException) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun togglePlay() {
        val mp = player ?: return
        if (mp.isPlaying) mp.pause() else mp.start()
        renderPlayState()
    }

    private fun renderPlayState() {
        val b = _binding ?: return
        val playing = player?.isPlaying == true
        b.playPause.text = if (playing) "❚❚" else "▶"
        b.playBadge.visibility = if (playing) View.GONE else View.VISIBLE
        handler.removeCallbacks(ticker)
        if (playing) handler.post(ticker) else showPosition()
    }

    private fun showPosition() {
        val b = _binding ?: return
        val mp = player ?: return
        val position = runCatching { mp.currentPosition }.getOrDefault(0)
        b.position.progress = position
        showTime(position)
    }

    private fun showTime(positionMs: Int) {
        val b = _binding ?: return
        val total = runCatching { player?.duration ?: 0 }.getOrDefault(0).coerceAtLeast(0)
        b.time.text = getString(
            R.string.player_time,
            CallDuration.format(positionMs.toLong()),
            CallDuration.format(total.toLong()),
        )
    }

    private fun releasePlayer() {
        handler.removeCallbacks(ticker)
        player?.let { runCatching { it.stop() }; it.release() }
        player = null
        surface?.release()
        surface = null
    }

    override fun onPause() {
        super.onPause()
        // Kepernyo elalvasakor vagy elhagyva ne szoljon tovabb a hatterben.
        player?.takeIf { it.isPlaying }?.pause()
        renderPlayState()
        tilt.disable()
    }

    private fun closeViewer() {
        open = null
        releasePlayer()
        binding.viewer.visibility = View.GONE
        binding.gridBox.visibility = View.VISIBLE
        arrows.refresh()
    }

    private fun confirmDelete(item: MediaItem) {
        AlertDialog.Builder(requireContext(), R.style.LauncherDialog)
            .setTitle(R.string.gallery_delete_question)
            .setMessage(if (item.isVideo) R.string.gallery_delete_video else R.string.gallery_delete_photo)
            .setNegativeButton(R.string.settings_cancel, null)
            .setPositiveButton(R.string.gallery_delete) { _, _ -> delete(item) }
            .show()
    }

    private fun delete(item: MediaItem) {
        val resolver = requireContext().contentResolver
        try {
            if (resolver.delete(item.uri, null, null) > 0) afterDelete() else failedDelete()
        } catch (e: SecurityException) {
            // Mas app keszitette: a rendszer megkerdezi a felhasznalot.
            val sender = when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R ->
                    MediaStore.createDeleteRequest(resolver, listOf(item.uri)).intentSender
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && e is RecoverableSecurityException ->
                    e.userAction.actionIntent.intentSender
                else -> null
            }
            if (sender != null) {
                deleteConsent.launch(IntentSenderRequest.Builder(sender).build())
            } else {
                failedDelete()
            }
        }
    }

    private fun afterDelete() {
        open?.let { ImageLoader.forget(it.id) }
        if (_binding == null) return
        closeViewer()
        load()
    }

    private fun failedDelete() {
        Toast.makeText(requireContext(), R.string.gallery_delete_failed, Toast.LENGTH_LONG).show()
    }

    /** Képes üzenet a képpel, üres címzettel — az Üzenetek író képernyője. */
    private fun share(item: MediaItem) {
        viewModel.pendingShare = item
        host.show(Screen.MESSAGES)
    }

    override fun onDestroyView() {
        releasePlayer()
        binding.grid.adapter = null
        super.onDestroyView()
        _binding = null
    }

    private inner class MediaAdapter : RecyclerView.Adapter<MediaAdapter.Holder>() {

        var items: List<MediaItem> = emptyList()
            set(value) {
                field = value
                @Suppress("NotifyDataSetChanged")
                notifyDataSetChanged()
            }

        inner class Holder(val binding: ItemGalleryBinding) : RecyclerView.ViewHolder(binding.root)

        override fun getItemCount() = items.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            Holder(ItemGalleryBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val item = items[position]
            holder.binding.root.layoutParams = holder.binding.root.layoutParams.apply { height = cellPx }
            holder.binding.videoBadge.visibility = if (item.isVideo) View.VISIBLE else View.GONE
            ImageLoader.thumbnail(
                holder.binding.thumb, item.id, cellPx.coerceAtLeast(96), item.orientation, item.isVideo,
            )
            holder.binding.root.onPress(host.pressMode) {
                val index = holder.bindingAdapterPosition
                if (index != RecyclerView.NO_POSITION) openItem(items[index])
            }
        }
    }

    private companion object {
        const val VIEWER_SIDE_PX = 1600
        const val TICK_MS = 250L
    }
}
