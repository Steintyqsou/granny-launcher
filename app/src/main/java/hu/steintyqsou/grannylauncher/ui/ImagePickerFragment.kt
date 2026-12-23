package hu.steintyqsou.grannylauncher.ui

import android.content.ContentUris
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.MediaStore
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.setFragmentResult
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import hu.steintyqsou.grannylauncher.R
import hu.steintyqsou.grannylauncher.core.ImageGrid
import hu.steintyqsou.grannylauncher.databinding.FragmentImagePickerBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Képválasztó a képes üzenethez.
 *
 * A telefon képei rácsban (legfeljebb 3 egy sorban), a legújabb elöl. Egy képre
 * koppintva nagyban jelenik meg, fölötte a zöld pipa (küldés) és a piros X
 * (vissza a rácshoz, másikat választani).
 *
 * Saját képernyő a rendszer választója helyett: az egy másik alkalmazás, amit a
 * védett mód zár nem enged elő, és apró gombjai a nagyinak amúgy is kezelhetetlenek.
 */
class ImagePickerFragment : Fragment() {

    private var _binding: FragmentImagePickerBinding? = null
    private val binding get() = _binding!!

    private val viewModel: LauncherViewModel by activityViewModels()
    private val host get() = requireActivity() as MainActivity

    private lateinit var arrows: ScrollArrows
    private var selected: MediaItem? = null
    private var cellPx = 0

    private val adapter = PictureAdapter()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentImagePickerBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.title.screenTitle.setText(R.string.picker_title)
        arrows = ScrollArrows(binding.arrows.scrollUp, binding.arrows.scrollDown, binding.arrows.root)

        // A racs szelessegebol szamoljuk, hany kep fer egy sorba: kis kepernyon
        // kevesebb, hogy egy kep se legyen felismerhetetlenul kicsi.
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

        val mode = host.pressMode
        // A dontes gombjai a nagyie: a beallitott nyomasmod szerint.
        binding.accept.onPress(mode) { accept() }
        binding.reject.onPress(mode) { showGrid() }
        binding.back.root.onPress(mode) {
            if (selected != null) showGrid() else host.dismissOverlay(this)
        }
    }

    override fun onResume() {
        super.onResume()
        // Az engedely megadasa utan visszaterve mar latszanak a kepek.
        if (cellPx > 0 && adapter.itemCount == 0) load()
    }

    private fun load() {
        val context = requireContext()
        if (context.checkSelfPermission(MainActivity.IMAGE_PERMISSION) != PackageManager.PERMISSION_GRANTED) {
            host.requestPermission(MainActivity.IMAGE_PERMISSION)
            showEmpty(R.string.picker_no_permission)
            return
        }
        viewLifecycleOwner.lifecycleScope.launch {
            val pictures = withContext(Dispatchers.IO) { queryPictures() }
            val b = _binding ?: return@launch
            adapter.items = pictures
            b.empty.visibility = View.GONE
            if (pictures.isEmpty()) showEmpty(R.string.picker_empty)
            arrows.refresh()
        }
    }

    private fun queryPictures(): List<MediaItem> = MediaQuery.images(requireContext())

    private fun showEmpty(text: Int) {
        val b = _binding ?: return
        b.empty.setText(text)
        b.empty.visibility = View.VISIBLE
    }

    private fun showPreview(picture: MediaItem) {
        selected = picture
        binding.gridBox.visibility = View.GONE
        binding.preview.visibility = View.VISIBLE
        val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, picture.id)
        ImageLoader.image(binding.previewImage, uri.toString(), PREVIEW_SIDE_PX, picture.orientation)
    }

    private fun showGrid() {
        selected = null
        binding.preview.visibility = View.GONE
        binding.gridBox.visibility = View.VISIBLE
        arrows.refresh()
    }

    private fun accept() {
        val picture = selected ?: return
        val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, picture.id)
        // Elobb a sajat bezarasunk, utana az eredmeny - mint a billentyuzetnel.
        host.dismissOverlay(this)
        setFragmentResult(
            requireArguments().getString(ARG_REQUEST).orEmpty(),
            bundleOf(RESULT_URI to uri.toString(), RESULT_ORIENTATION to picture.orientation),
        )
    }

    override fun onDestroyView() {
        binding.grid.adapter = null
        super.onDestroyView()
        _binding = null
    }

    private inner class PictureAdapter : RecyclerView.Adapter<PictureAdapter.Holder>() {

        var items: List<MediaItem> = emptyList()
            set(value) {
                field = value
                @Suppress("NotifyDataSetChanged")
                notifyDataSetChanged()
            }

        inner class Holder(val image: ImageView) : RecyclerView.ViewHolder(image)

        override fun getItemCount() = items.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = Holder(
            LayoutInflater.from(parent.context).inflate(R.layout.item_picker_image, parent, false) as ImageView
        )

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val picture = items[position]
            holder.image.layoutParams = holder.image.layoutParams.apply { height = cellPx }
            ImageLoader.thumbnail(holder.image, picture.id, cellPx.coerceAtLeast(96), picture.orientation)
            holder.image.onPress(host.pressMode) {
                val index = holder.bindingAdapterPosition
                if (index != RecyclerView.NO_POSITION) showPreview(items[index])
            }
        }
    }

    companion object {
        const val RESULT_URI = "kep"
        const val RESULT_ORIENTATION = "forgatas"
        private const val ARG_REQUEST = "request"
        private const val PREVIEW_SIDE_PX = 1600

        fun newInstance(requestKey: String) = ImagePickerFragment().apply {
            arguments = bundleOf(ARG_REQUEST to requestKey)
        }
    }
}
