package hu.steintyqsou.grannylauncher.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import hu.steintyqsou.grannylauncher.R
import hu.steintyqsou.grannylauncher.core.CallDuration
import hu.steintyqsou.grannylauncher.core.CameraFlash
import hu.steintyqsou.grannylauncher.core.Tilt
import hu.steintyqsou.grannylauncher.databinding.FragmentCameraBinding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Egyszerű kamera: fotó, videó, vaku (Auto / Ki / Be), és a galéria.
 *
 * Saját, mert a telefon kamera-alkalmazása egy másik csomag: a védett mód zár nem
 * engedi elő, és tele van olyan gombbal, amit a nagyi véletlenül megnyom. A kép
 * és a videó a telefon közös galériájába kerül (DCIM/Camera), tehát onnan
 * bármelyik app — és a család — látja.
 */
class CameraFragment : Fragment() {

    private enum class Mode { PHOTO, VIDEO }

    private var _binding: FragmentCameraBinding? = null
    private val binding get() = _binding!!

    private val viewModel: LauncherViewModel by activityViewModels()
    private val host get() = requireActivity() as MainActivity

    private var mode = Mode.PHOTO
    private var flash = CameraFlash.AUTO

    private var provider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var imageCapture: ImageCapture? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var recording: Recording? = null
    private var askedPermission = false

    /**
     * Hogyan tartják a telefont. A képernyő mindig álló (védett mód), de a fekvő
     * kép és videó tájolását a kamerának tudnia kell — enélkül a fektetve
     * készült fotó is állóként, oldalra dőlve mentődne.
     */
    private var surfaceRotation = 0
    private val tilt by lazy {
        object : android.view.OrientationEventListener(requireContext()) {
            override fun onOrientationChanged(degrees: Int) {
                if (degrees == ORIENTATION_UNKNOWN) return
                val next = Tilt.surfaceRotation(degrees)
                if (next == surfaceRotation) return
                surfaceRotation = next
                imageCapture?.targetRotation = next
                // Felvetel kozben mar nem valtozik: a video egy tajolassal megy vegig.
                if (recording == null) videoCapture?.targetRotation = next
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentCameraBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val press = host.pressMode
        binding.modePhoto.onPress(press) { switchMode(Mode.PHOTO) }
        binding.modeVideo.onPress(press) { switchMode(Mode.VIDEO) }
        binding.flash.onPress(press) { flash = flash.next(); applyFlash(); renderControls() }
        binding.shutter.onPress(press) { if (mode == Mode.PHOTO) takePhoto() else toggleRecording() }
        binding.gallery.onPress(press) { host.show(Screen.GALLERY) }
        binding.back.root.onPress(press) { host.goBack(Screen.CAMERA.backTarget()) }
        // A csuszka a kamera teljes nagyitasi tartomanyat jarja be (0 = nincs nagyitas).
        binding.zoomRow.zoom.max = ZOOM_STEPS
        binding.zoomRow.zoom.setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: android.widget.SeekBar, progress: Int, fromUser: Boolean) {
                camera?.cameraControl?.setLinearZoom(progress.toFloat() / bar.max)
            }

            override fun onStartTrackingTouch(bar: android.widget.SeekBar) = Unit
            override fun onStopTrackingTouch(bar: android.widget.SeekBar) = Unit
        })
        renderControls()
    }

    override fun onResume() {
        super.onResume()
        if (tilt.canDetectOrientation()) tilt.enable()
        // Az engedely megadasa utan visszaterve indul a kamera.
        if (hasCameraPermission()) {
            binding.message.visibility = View.GONE
            if (provider == null) startCamera()
        } else {
            binding.message.setText(R.string.camera_no_permission)
            binding.message.visibility = View.VISIBLE
            // Egyszer kerjuk: elutasitas utan a parbeszed kulonben vegtelenul
            // ujra feljonne, mert visszaterve ujra ide jutunk.
            if (!askedPermission) host.requestPermissions(neededPermissions())
            askedPermission = true
        }
    }

    private fun hasCameraPermission() = granted(Manifest.permission.CAMERA)

    private fun granted(permission: String) =
        ContextCompat.checkSelfPermission(requireContext(), permission) == PackageManager.PERMISSION_GRANTED

    private fun neededPermissions(): List<String> = buildList {
        add(Manifest.permission.CAMERA)
        add(Manifest.permission.RECORD_AUDIO)
        // Android 10 elott a kozos galeriaba irashoz kulon engedely kell.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
    }.filterNot(::granted)

    private fun startCamera() {
        val context = requireContext()
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            if (_binding == null) return@addListener
            provider = runCatching { future.get() }.getOrNull()
            bindUseCases()
        }, ContextCompat.getMainExecutor(context))
    }

    /**
     * Fotónál előnézet + képrögzítés, videónál előnézet + videó — külön-külön,
     * nem egyszerre: a régebbi kamerák a hármat együtt nem bírják, és akkor
     * egyik sem indulna.
     */
    private fun bindUseCases() {
        val provider = provider ?: return
        val preview = Preview.Builder().build().also {
            it.setSurfaceProvider(binding.preview.surfaceProvider)
        }
        runCatching {
            provider.unbindAll()
            camera = if (mode == Mode.PHOTO) {
                val capture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .setTargetRotation(surfaceRotation)
                    .build()
                imageCapture = capture
                videoCapture = null
                provider.bindToLifecycle(viewLifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, capture)
            } else {
                val recorder = Recorder.Builder()
                    .setQualitySelector(
                        QualitySelector.from(Quality.HD, FallbackStrategy.lowerQualityOrHigherThan(Quality.SD))
                    )
                    .build()
                val capture = VideoCapture.Builder(recorder).setTargetRotation(surfaceRotation).build()
                videoCapture = capture
                imageCapture = null
                provider.bindToLifecycle(viewLifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, capture)
            }
            applyFlash()
            // Ujrakotes utan a kamera nagyitas nelkul indul: a csuszka is oda all.
            binding.zoomRow.zoom.progress = 0
        }.onFailure {
            binding.message.setText(R.string.camera_unavailable)
            binding.message.visibility = View.VISIBLE
        }
    }

    private fun switchMode(target: Mode) {
        if (mode == target || recording != null) return
        mode = target
        bindUseCases()
        renderControls()
    }

    /** Fotónál a vaku villan (Auto/Ki/Be); videónál a lámpa ég vagy sem. */
    private fun applyFlash() {
        imageCapture?.flashMode = when (flash) {
            CameraFlash.AUTO -> ImageCapture.FLASH_MODE_AUTO
            CameraFlash.OFF -> ImageCapture.FLASH_MODE_OFF
            CameraFlash.ON -> ImageCapture.FLASH_MODE_ON
        }
        camera?.cameraControl?.enableTorch(mode == Mode.VIDEO && flash.torchForVideo)
    }

    private fun renderControls() {
        val b = _binding ?: return
        styleTab(b.modePhoto, mode == Mode.PHOTO)
        styleTab(b.modeVideo, mode == Mode.VIDEO)
        b.flash.setText(
            when (flash) {
                CameraFlash.AUTO -> R.string.camera_flash_auto
                CameraFlash.OFF -> R.string.camera_flash_off
                CameraFlash.ON -> R.string.camera_flash_on
            }
        )
        b.shutterInner.setBackgroundResource(
            when {
                mode == Mode.PHOTO -> R.drawable.circle_shutter
                recording != null -> R.drawable.square_shutter_stop
                else -> R.drawable.circle_shutter_rec
            }
        )
        b.shutter.contentDescription =
            getString(if (mode == Mode.PHOTO) R.string.camera_shutter else R.string.camera_record)
        // Felvetel kozben nem lehet modot valtani vagy a galeriaba menni.
        val busy = recording != null
        b.modePhoto.isEnabled = !busy
        b.modeVideo.isEnabled = !busy
        b.gallery.isEnabled = !busy
        b.recording.visibility = if (busy) View.VISIBLE else View.GONE
    }

    private fun styleTab(view: TextView, active: Boolean) {
        view.setBackgroundResource(if (active) R.drawable.bg_tab_on else R.drawable.bg_tab_off)
        view.setTextColor(requireContext().getColor(if (active) R.color.tab_on_text else R.color.text_soft))
    }

    private fun mediaValues(prefix: String, mime: String) = ContentValues().apply {
        val name = prefix + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        put(MediaStore.MediaColumns.DISPLAY_NAME, name)
        put(MediaStore.MediaColumns.MIME_TYPE, mime)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            put(MediaStore.MediaColumns.RELATIVE_PATH, "DCIM/Camera")
        }
    }

    private fun takePhoto() {
        val capture = imageCapture ?: return
        val context = requireContext().applicationContext
        val options = ImageCapture.OutputFileOptions.Builder(
            context.contentResolver,
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            mediaValues("IMG_", "image/jpeg"),
        ).build()
        blink()
        capture.takePicture(
            options,
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    Toast.makeText(context, R.string.camera_saved, Toast.LENGTH_SHORT).show()
                }

                override fun onError(exception: ImageCaptureException) {
                    Toast.makeText(context, R.string.camera_failed, Toast.LENGTH_LONG).show()
                }
            },
        )
    }

    /** Fehér villanás: a nagyi lássa, hogy kép készült. */
    private fun blink() {
        val overlay = _binding?.flashOverlay ?: return
        overlay.alpha = 0.8f
        overlay.animate().alpha(0f).setDuration(250).start()
    }

    @SuppressLint("MissingPermission")
    private fun toggleRecording() {
        recording?.let {
            it.stop()
            return
        }
        val capture = videoCapture ?: return
        val context = requireContext().applicationContext
        val options = MediaStoreOutputOptions.Builder(
            context.contentResolver,
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
        ).setContentValues(mediaValues("VID_", "video/mp4")).build()

        var pending = capture.output.prepareRecording(context, options)
        // Mikrofon engedely nelkul hang nelkul vesz fel, de felvesz.
        if (granted(Manifest.permission.RECORD_AUDIO)) pending = pending.withAudioEnabled()

        recording = pending.start(ContextCompat.getMainExecutor(context)) { event ->
            when (event) {
                is VideoRecordEvent.Status -> _binding?.recording?.text = getString(
                    R.string.camera_recording,
                    CallDuration.format(event.recordingStats.recordedDurationNanos / 1_000_000),
                )
                is VideoRecordEvent.Finalize -> {
                    recording = null
                    Toast.makeText(
                        context,
                        if (event.hasError()) R.string.camera_failed else R.string.camera_video_saved,
                        Toast.LENGTH_SHORT,
                    ).show()
                    renderControls()
                }
            }
        }
        binding.recording.text = getString(R.string.camera_recording, CallDuration.format(0))
        renderControls()
    }

    override fun onPause() {
        super.onPause()
        tilt.disable()
    }

    private companion object {
        const val ZOOM_STEPS = 100
    }

    override fun onDestroyView() {
        // Kilepeskor a felvetel is leall es elmentodik; a lampa kialszik.
        recording?.stop()
        recording = null
        camera?.cameraControl?.enableTorch(false)
        provider?.unbindAll()
        provider = null
        super.onDestroyView()
        _binding = null
    }
}
