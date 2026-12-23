package hu.steintyqsou.grannylauncher.ui

import android.Manifest
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import hu.steintyqsou.grannylauncher.R
import hu.steintyqsou.grannylauncher.core.CallLogGrouping
import hu.steintyqsou.grannylauncher.core.Contact
import hu.steintyqsou.grannylauncher.core.DialPad
import hu.steintyqsou.grannylauncher.core.ContactAlphabet
import hu.steintyqsou.grannylauncher.core.LauncherSettings
import hu.steintyqsou.grannylauncher.core.PhoneNumbers
import hu.steintyqsou.grannylauncher.databinding.FragmentPhoneBinding
import hu.steintyqsou.grannylauncher.databinding.ItemDialKeyBinding
import hu.steintyqsou.grannylauncher.telephony.ActionRouter

/**
 * A telefon képernyő négy nézete egy helyen: kedvencek, betűrácsos névjegyzék,
 * híváslista, tárcsázó.
 */
class PhoneFragment : Fragment(), MainActivity.Refreshable {

    private enum class Tab { FAVORITES, CONTACTS, LOG, KEYPAD }

    private var _binding: FragmentPhoneBinding? = null
    private val binding get() = _binding!!

    private val viewModel: LauncherViewModel by activityViewModels()
    private val host get() = requireActivity() as MainActivity

    private lateinit var arrows: ScrollArrows
    private var tab = Tab.FAVORITES
    private var letter: String? = null
    private var dial = ""

    /** Admin módban, a ceruzával: a kedvencek helyén az összes névjegy, csillaggal. */
    private var pickingFavorites = false

    private val admin get() = host.adminMode

    /** A nevjegyrac abeceje a launcher nyelven (magyar abece / A-Z). */
    private val lang get() = host.preferences.appLanguage()

    private val favoritesAdapter by lazy {
        FavoritesAdapter({ host.pressMode }) { call(it.name, it.number) }
    }
    private val contactsAdapter by lazy {
        ContactsAdapter({ host.pressMode }, ContactRowMode.CALL, onCall = { call(it.name, it.number) })
    }
    private val adminContactsAdapter by lazy {
        ContactsAdapter(
            { host.pressMode },
            ContactRowMode.ADMIN,
            onCall = { call(it.name, it.number) },
            onEdit = ::openEditor,
            onDelete = ::confirmDelete,
        )
    }
    private val favoritePickAdapter by lazy {
        ContactsAdapter({ host.pressMode }, ContactRowMode.PICK_FAVORITE, onCall = ::toggleFavorite)
    }
    private val callLogAdapter by lazy { CallLogAdapter({ host.pressMode }) { call(it.name, it.number) } }
    private val lettersAdapter by lazy { LetterAdapter({ host.pressMode }, ::onLetterPicked) }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentPhoneBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.title.screenTitle.setText(R.string.phone_title)
        StatusBarBinder.bind(binding.statusBar, viewLifecycleOwner, requireContext())

        bindPressableControls()

        // Visszateres a nevjegykezelobol: ugyanott folytatjuk, ahol abbahagytuk.
        viewModel.phoneReturnState?.let { (savedTab, savedLetter) ->
            tab = Tab.valueOf(savedTab)
            letter = savedLetter
            viewModel.phoneReturnState = null
        }

        arrows = ScrollArrows(binding.arrows.scrollUp, binding.arrows.scrollDown, binding.arrows.root)

        viewModel.settings.observe(viewLifecycleOwner) {
            bindPressableControls()
            render()
        }
        viewModel.contacts.observe(viewLifecycleOwner) { render() }
        viewModel.favorites.observe(viewLifecycleOwner) { render() }
        viewModel.callLog.observe(viewLifecycleOwner) { render() }

        buildKeypad()
        render()
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    /**
     * Minden megnyomható elem a beállított módon. A beállítás változásakor újra
     * lefut: egy fél appra érvényes hosszú gombnyomás rosszabb lenne, mint
     * semmi — a nagyi nem tudná, melyik gomb melyik szabály szerint megy.
     */
    private fun bindPressableControls() {
        val mode = host.pressMode
        binding.back.root.onPress(mode) { host.goBack(Screen.HOME) }
        binding.tabContacts.onPress(mode) { switchTo(Tab.CONTACTS) }
        binding.tabLog.onPress(mode) { switchTo(Tab.LOG) }
        binding.tabKeypad.onPress(mode) { switchTo(Tab.KEYPAD) }
        // Az admin gombok a gondozoe: sima koppintas.
        binding.tabManage.onPress(PressMode.TAP) { openEditor(null) }
        binding.editFavorites.onPress(PressMode.TAP) {
            pickingFavorites = !pickingFavorites
            // A csillagozashoz kell az iras joga; a regi telepites meg nem kerte.
            if (pickingFavorites) host.requestPermission(Manifest.permission.WRITE_CONTACTS)
            render()
        }
        binding.letterBack.onPress(mode) { letter = null; render() }
        binding.keypad.dialBackspace.onPress(mode) { dial = DialPad.backspace(dial); renderDial() }
        binding.keypad.dialCall.onPress(mode) { callDialed() }
        buildKeypad()
    }

    override fun refresh() = viewModel.refresh()


    private fun switchTo(target: Tab) {
        // Ugyanarra a fulre ujra nyomva vissza a kedvencekhez: a kedvencek a
        // kiindulopont, oda mindig egy mozdulattal vissza lehet jutni.
        tab = if (tab == target) Tab.FAVORITES else target
        letter = null
        pickingFavorites = false
        dial = ""
        render()
    }

    private fun onLetterPicked(picked: String) {
        letter = picked
        render()
    }

    private fun settings(): LauncherSettings = viewModel.settings.value ?: LauncherSettings()

    private fun render() {
        val settings = settings()
        val contacts = viewModel.contacts.value.orEmpty()

        if (!admin || tab != Tab.FAVORITES) pickingFavorites = false

        binding.title.screenTitle.setText(
            if (pickingFavorites) R.string.phone_favorites_title else R.string.phone_title
        )
        binding.editFavorites.visibility =
            if (admin && tab == Tab.FAVORITES) View.VISIBLE else View.GONE
        binding.editFavorites.setImageResource(
            if (pickingFavorites) R.drawable.ic_check else R.drawable.ic_pencil
        )
        binding.tabManage.visibility = if (admin) View.VISIBLE else View.GONE

        binding.topBar.visibility =
            if (tab == Tab.CONTACTS && letter == null) View.GONE else View.VISIBLE
        binding.letterHeader.visibility =
            if (tab == Tab.CONTACTS && letter != null) View.VISIBLE else View.GONE
        binding.keypad.root.visibility = if (tab == Tab.KEYPAD) View.VISIBLE else View.GONE
        binding.list.visibility = if (tab == Tab.KEYPAD) View.GONE else View.VISIBLE

        styleTab(binding.tabContacts, tab == Tab.CONTACTS)
        styleLogTab(tab == Tab.LOG)
        styleTab(binding.tabKeypad, tab == Tab.KEYPAD)

        when (tab) {
            Tab.FAVORITES -> if (pickingFavorites) showFavoritePicker(contacts) else showFavorites()
            Tab.CONTACTS -> if (letter == null) showLetters(contacts) else showContacts(contacts)
            Tab.LOG -> showCallLog()
            Tab.KEYPAD -> renderDial()
        }

        // A betunezet es a tarcsazo egy kepernyore fer: ott nincs mit gorgetni.
        val gorgetheto = tab != Tab.KEYPAD && !(tab == Tab.CONTACTS && letter == null)
        arrows.bindTo(if (gorgetheto) binding.list else null, settings.fingerScrollEnabled)
    }

    private fun showFavorites() {
        // CSAK a csillagozott nevjegyek. Korabban ures kedvenc-listanal az elso
        // nehany nevjegyre estem vissza - az viszont mar nem kedvenc-lista, csak
        // ugy nez ki, mintha az lenne.
        val naplo = viewModel.callLog.value.orEmpty()
        val favorites = viewModel.favorites.value.orEmpty().map { contact ->
            FavoriteRow(contact, CallLogGrouping.hasUnseenMissedFrom(naplo, contact.number))
        }
        useAdapter(favoritesAdapter, LinearLayoutManager(requireContext()))
        favoritesAdapter.submitList(favorites)
        showEmpty(favorites.isEmpty(), R.string.phone_no_favorites)
    }

    /**
     * Kedvencek kezelése: minden névjegy, a csillagozottak elöl. Koppintásra a
     * csillag átbillen — a rendszer csillaga, tehát a Névjegyek app is látja.
     */
    private fun showFavoritePicker(contacts: List<Contact>) {
        val rows = contacts.sortedByDescending { it.starred }
        useAdapter(favoritePickAdapter, LinearLayoutManager(requireContext()))
        favoritePickAdapter.submitList(rows)
        showEmpty(rows.isEmpty(), R.string.phone_no_contacts)
    }

    private fun toggleFavorite(contact: Contact) {
        viewModel.setStarred(contact, !contact.starred) { ok -> if (!ok) failed() }
    }

    private fun openEditor(contact: Contact?) {
        host.requestPermission(Manifest.permission.WRITE_CONTACTS)
        viewModel.phoneReturnState = tab.name to letter
        host.showContactEditor(contact)
    }

    private fun confirmDelete(contact: Contact) {
        AlertDialog.Builder(requireContext(), R.style.LauncherDialog)
            .setTitle(R.string.contact_delete_question)
            .setMessage(getString(R.string.contact_delete_message, contact.name, contact.number))
            .setNegativeButton(R.string.settings_cancel, null)
            .setPositiveButton(R.string.contact_delete_yes) { _, _ ->
                viewModel.deleteContact(contact) { ok -> if (!ok) failed() }
            }
            .show()
    }

    private fun failed() {
        if (isAdded) Toast.makeText(requireContext(), R.string.contact_failed, Toast.LENGTH_LONG).show()
    }

    private fun showLetters(contacts: List<Contact>) {
        val available = contacts.flatMap { ContactAlphabet.clustersOf(it.name, lang) }.toSet()
        // A betunezet nem gordul: minden betu egy kepernyore fer.
        useAdapter(
            lettersAdapter,
            object : GridLayoutManager(requireContext(), LETTER_COLUMNS) {
                override fun canScrollVertically() = false
            },
        )
        lettersAdapter.submitList(ContactAlphabet.letters(lang).map { it to (it in available) })
        showEmpty(contacts.isEmpty(), R.string.phone_no_contacts)
        fitLetterGrid()
    }

    /**
     * A 44 betű négy oszlopban 11 sor, és MIND egy képernyőre kell férjen —
     * betűk között görgetni a nagyinak nem kell.
     *
     * A cella margója is helyet foglal, ezért azt le kell vonni: enélkül a rács
     * egy hajszállal túllóg, és megjelenik a görgető. Két hiba vezetett ide:
     * előbb a cellák a lista TELJES magasságára nyúltak (négy óriási oszlop),
     * aztán a margó hiányzott a számításból.
     */
    private fun fitLetterGrid() {
        binding.list.post {
            val binding = _binding ?: return@post
            val rows = (ContactAlphabet.letters(lang).size + LETTER_COLUMNS - 1) / LETTER_COLUMNS
            val available =
                binding.list.height - binding.list.paddingTop - binding.list.paddingBottom
            if (available <= 0 || rows <= 0) return@post

            val margin = resources.getDimensionPixelSize(R.dimen.letter_margin) * 2
            val cell = (available / rows) - margin
            lettersAdapter.cellHeightPx = cell.coerceAtLeast(MIN_LETTER_CELL_PX)
        }
    }

    private fun showContacts(contacts: List<Contact>) {
        val picked = letter ?: return
        val filtered = contacts.filter { picked in ContactAlphabet.clustersOf(it.name, lang) }
        binding.letterTitle.text = getString(R.string.phone_letter_title, picked, filtered.size)
        val adapter = if (admin) adminContactsAdapter else contactsAdapter
        useAdapter(adapter, LinearLayoutManager(requireContext()))
        adapter.submitList(filtered)
        showEmpty(filtered.isEmpty(), R.string.phone_no_contacts)
    }

    private fun showCallLog() {
        // A naplo megnyitasa SZANDEKOSAN nem intez el semmit. Korabban itt egy
        // "mindenkit lattnak jelolok" hivas allt: a nagyi megnyitotta a listat,
        // hogy megnezze, ki kereste - es ezzel az osszes emlekeztetot
        // eltuntette. Aki nem lett visszahivva, arrol tobbe semmi nem szolt.
        // A tartozast csak sikeres visszahivas rendezi; lasd MissedCallDebt.
        val rows = CallLogGrouping.group(viewModel.callLog.value.orEmpty())
        useAdapter(callLogAdapter, LinearLayoutManager(requireContext()))
        callLogAdapter.submitList(rows)
        showEmpty(rows.isEmpty(), R.string.phone_no_log)
    }

    private fun useAdapter(
        adapter: androidx.recyclerview.widget.RecyclerView.Adapter<*>,
        manager: androidx.recyclerview.widget.RecyclerView.LayoutManager,
    ) {
        if (binding.list.adapter !== adapter) {
            binding.list.layoutManager = manager
            binding.list.adapter = adapter
        }
    }

    private fun showEmpty(empty: Boolean, messageRes: Int) {
        binding.empty.visibility = if (empty) View.VISIBLE else View.GONE
        if (empty) binding.empty.setText(messageRes)
    }

    private fun styleTab(view: TextView, active: Boolean) {
        view.setBackgroundResource(if (active) R.drawable.bg_tab_on else R.drawable.bg_tab_off)
        view.setTextColor(
            requireContext().getColor(if (active) R.color.tab_on_text else R.color.text_soft)
        )
    }

    /** A naplo-ful hattere a kereten, a szine a feliraton ul. */
    private fun styleLogTab(active: Boolean) {
        binding.tabLog.setBackgroundResource(
            if (active) R.drawable.bg_tab_on else R.drawable.bg_tab_off
        )
        binding.tabLogLabel.setTextColor(
            requireContext().getColor(if (active) R.color.tab_on_text else R.color.text_soft)
        )
        binding.tabLogBadge.setCount(viewModel.missedCount)
    }

    private fun buildKeypad() {
        val grid = binding.keypad.keyGrid
        val gombok = DialPad.KEYS.map { key ->
            val item = ItemDialKeyBinding.inflate(layoutInflater, grid, false)
            item.digit.text = key
            item.letters.text =
                if (settings().dialpadLetters) DialPad.lettersFor(key) else ""
            item.root.onPress(host.pressMode) {
                dial = DialPad.press(dial, key)
                renderDial()
            }
            item.root
        }
        grid.fillEqualGrid(gombok, columns = 3, marginPx = 6)
    }

    private fun renderDial() {
        binding.keypad.dialDisplay.text = dial
        binding.keypad.dialDisplay.textSize = DialPad.displayTextSizeSp(dial.length).toFloat()
        binding.keypad.dialBackspace.visibility = if (dial.isEmpty()) View.INVISIBLE else View.VISIBLE
    }

    private fun callDialed() {
        if (!PhoneNumbers.isDialable(dial)) return
        call(getString(R.string.phone_unknown), dial)
    }

    private fun call(name: String, number: String) {
        // A kepernyorol inditott hivas a kozponti uton megy: ott dol el, kell-e
        // visszaszamlalas, es ott jegyezzuk meg a visszahivast is - csak akkor,
        // ha a hivas tenyleg elindul.
        host.startOutgoingCall(name, number)
    }

    override fun onDestroyView() {
        binding.list.adapter = null
        super.onDestroyView()
        _binding = null
    }

    private companion object {
        const val LETTER_COLUMNS = 4

        /** Ennél kisebb cellát már nem lehet biztosan eltalálni ujjal. */
        const val MIN_LETTER_CELL_PX = 72
    }
}
