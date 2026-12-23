package hu.steintyqsou.grannylauncher.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.setFragmentResultListener
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import hu.steintyqsou.grannylauncher.R
import hu.steintyqsou.grannylauncher.core.Contact
import hu.steintyqsou.grannylauncher.core.Conversation
import hu.steintyqsou.grannylauncher.core.LauncherSettings
import hu.steintyqsou.grannylauncher.core.Message
import hu.steintyqsou.grannylauncher.core.Keyboard
import hu.steintyqsou.grannylauncher.core.PhoneNumbers
import hu.steintyqsou.grannylauncher.databinding.FragmentMessagesBinding
import hu.steintyqsou.grannylauncher.sms.Mms
import hu.steintyqsou.grannylauncher.telephony.ActionRouter
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Üzenetek. A képernyő öt állapota:
 *  - lista (beérkezett / összes / mentett),
 *  - olvasó: a teljes szöveg nagy betűvel,
 *  - címzettválasztás: legelöl a kézi számbeírás, utána a névjegyek,
 *  - szövegíró: válaszhoz és új üzenethez UGYANAZ a szerkesztő,
 *  - küldés.
 */
class MessagesFragment : Fragment(), MainActivity.Refreshable {

    private enum class Mode { LIST, READING, CHATS, CHAT, PICK_RECIPIENT, WRITING }
    private enum class Tab { INBOX, ALL, SAVED }

    private var _binding: FragmentMessagesBinding? = null
    private val binding get() = _binding!!

    private val viewModel: LauncherViewModel by activityViewModels()
    private val host get() = requireActivity() as MainActivity

    private lateinit var arrows: ScrollArrows
    private var mode = Mode.LIST
    private var tab = Tab.INBOX
    private var open: Message? = null

    /** Kinek írunk: név (ha van) és a szám, amire ténylegesen megy. */
    private var recipientName: String = ""
    private var recipientNumber: String = ""

    private val messagesAdapter by lazy {
        MessagesAdapter({ host.pressMode }, ::isUnread, ::openMessage)
    }
    private val recipientAdapter by lazy {
        RecipientAdapter({ host.pressMode }, ::onRecipientPicked)
    }
    private val conversationAdapter by lazy {
        ConversationAdapter({ host.pressMode }, ::openChat)
    }
    private val chatAdapter by lazy { ChatAdapter() }

    /** Melyik beszélgetés van nyitva. */
    private var chatKey: String = ""

    /** A galériából megosztott kép, ami a szöveggel együtt megy el. */
    private var attachment: MediaItem? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentMessagesBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.title.screenTitle.setText(R.string.messages_title)
        binding.list.layoutManager = LinearLayoutManager(requireContext())
        binding.replyText.doAfterTextChanged {
            renderTabs()
            // Gepeles kozben no a szoveg: a nyilaknak akkor kell megjelenniuk,
            // amikor tenyleg van hova gorgetni.
            arrows.refresh()
        }

        arrows = ScrollArrows(
            binding.arrows.scrollUp,
            binding.arrows.scrollDown,
            binding.arrows.root,
        )

        bindPressableControls()

        viewModel.messages.observe(viewLifecycleOwner) { render() }
        viewModel.unreadKeys.observe(viewLifecycleOwner) { render() }
        viewModel.locallyRead.observe(viewLifecycleOwner) { render() }
        viewModel.contacts.observe(viewLifecycleOwner) { render() }
        viewModel.allMessages.observe(viewLifecycleOwner) { render() }
        viewModel.settings.observe(viewLifecycleOwner) {
            bindPressableControls()
            render()
        }
        // A szovegmezobe NEM a rendszer billentyuzete ir: vedett modban az nem
        // jon elo. Koppintasra (vagy hosszu nyomasra) a sajat billentyuzet
        // nyilik meg, es a kesz szoveg jon vissza ide.
        binding.replyText.isFocusable = false
        binding.replyText.isFocusableInTouchMode = false
        binding.replyText.isCursorVisible = false
        binding.replyText.showSoftInputOnFocus = false

        setFragmentResultListener(REQ_NUMBER) { _, bundle ->
            val number = bundle.getString(TextInputFragment.RESULT_TEXT).orEmpty().trim()
            if (PhoneNumbers.isDialable(number)) {
                startWriting(nameFor(number) ?: number, number)
            } else {
                Toast.makeText(requireContext(), R.string.messages_bad_number, Toast.LENGTH_LONG)
                    .show()
            }
        }
        setFragmentResultListener(REQ_MESSAGE) { _, bundle ->
            binding.replyText.setText(bundle.getString(TextInputFragment.RESULT_TEXT).orEmpty())
        }
        setFragmentResultListener(REQ_IMAGE) { _, bundle ->
            val uri = bundle.getString(ImagePickerFragment.RESULT_URI) ?: return@setFragmentResultListener
            sendImage(android.net.Uri.parse(uri), bundle.getInt(ImagePickerFragment.RESULT_ORIENTATION))
        }

        // Galeriabol megosztva: az iro kepernyo nyilik a keppel, ures cimzettel.
        viewModel.pendingShare?.let { shared ->
            viewModel.pendingShare = null
            attachment = shared
            recipientName = ""
            recipientNumber = ""
            chatKey = ""
            open = null
            binding.replyText.setText("")
            mode = Mode.WRITING
        }

        render()
    }

    /** A szöveg megírása a saját billentyűzeten, teljes képernyőn. */
    private fun editMessage() {
        host.showTextInput(
            requestKey = REQ_MESSAGE,
            title = getString(R.string.messages_write_title, recipientName),
            initial = binding.replyText.text?.toString().orEmpty(),
            layout = Keyboard.Layout.LETTERS,
            maxLength = Keyboard.MAX_MESSAGE,
        )
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    override fun refresh() = viewModel.refresh()

    private fun bindPressableControls() {
        val mode = host.pressMode
        binding.back.root.onPress(mode) { host.goBack(Screen.HOME) }
        binding.tabLeft.onPress(mode) { onLeftTab() }
        binding.tabRight.onPress(mode) { onRightTab() }
        binding.primaryButton.onPress(mode) { onPrimary() }
        binding.chatsButton.onPress(mode) { mode2Chats() }
        // A szovegmezo is gomb: a sajat billentyuzetet nyitja meg.
        binding.replyText.onPress(mode) { editMessage() }
        binding.sendImage.onPress(mode) { host.showImagePicker(REQ_IMAGE) }
        // A cimzett sora is gomb: megosztott kepnel itt kell kivalasztani.
        binding.replyTo.onPress(mode) { this.mode = Mode.PICK_RECIPIENT; render() }
    }

    private fun mode2Chats() {
        mode = Mode.CHATS
        render()
    }

    private fun openChat(chat: Conversation) {
        chatKey = chat.key
        recipientName = chat.title
        recipientNumber = chat.address
        mode = Mode.CHAT
        // A beszelgetes megnyitasa elolvasasnak szamit: az uzenetek eltunnek a
        // beerkezettek kozul, ahogy a listabol valo megnyitasnal is.
        viewModel.conversationMessages(chat.key).forEach { viewModel.markRead(it) }
        render()
    }

    /**
     * A VISSZA mindig a kezdőlapra visz. Egy lépcsőt visszalépni a felső sáv
     * bal oldali „Vissza" gombjával lehet — ott, ahol az értelmes.
     */
    private fun onBack() {
        when {
            // A megosztott kepet a Vissza elveti - nem marad ott a kovetkezo uzenetnel.
            mode == Mode.WRITING && attachment != null -> { attachment = null; mode = Mode.LIST; render() }
            mode == Mode.PICK_RECIPIENT && attachment != null -> { mode = Mode.WRITING; render() }
            mode == Mode.WRITING && chatKey.isNotEmpty() -> { mode = Mode.CHAT; render() }
            mode == Mode.WRITING && open != null -> { mode = Mode.READING; render() }
            mode == Mode.WRITING -> { mode = Mode.PICK_RECIPIENT; render() }
            mode == Mode.CHAT -> { mode = Mode.CHATS; chatKey = ""; render() }
            mode == Mode.CHATS -> { mode = Mode.LIST; render() }
            mode == Mode.PICK_RECIPIENT -> { mode = Mode.LIST; render() }
            mode == Mode.READING -> { mode = Mode.LIST; open = null; render() }
            tab != Tab.INBOX -> { tab = Tab.INBOX; render() }
            else -> host.show(Screen.HOME)
        }
    }

    /** A felső sáv bal gombja lép egy lépcsőt vissza; a VISSZA sáv mindig haza. */
    private fun onLeftTab() = when (mode) {
        Mode.READING -> { mode = Mode.LIST; open = null; render() }
        Mode.WRITING, Mode.PICK_RECIPIENT, Mode.CHAT, Mode.CHATS -> onBack()
        Mode.LIST -> { tab = if (tab == Tab.ALL) Tab.INBOX else Tab.ALL; render() }
    }

    private fun onRightTab() = when (mode) {
        Mode.READING -> toggleSaved()
        Mode.WRITING -> send()
        // A beszelgetesbol egy gombbal lehet valaszolni annak, akivel epp beszelunk.
        Mode.CHAT -> startWriting(recipientName, recipientNumber)
        Mode.PICK_RECIPIENT, Mode.CHATS -> Unit
        Mode.LIST -> { tab = if (tab == Tab.SAVED) Tab.INBOX else Tab.SAVED; render() }
    }

    private fun onPrimary() {
        when (mode) {
            Mode.READING -> startWriting(open?.from.orEmpty(), open?.address.orEmpty())
            Mode.LIST, Mode.CHATS -> { mode = Mode.PICK_RECIPIENT; render() }
            else -> Unit
        }
    }

    private fun onRecipientPicked(picked: Recipient) = when (picked) {
        is Recipient.Manual -> askNumber()
        is Recipient.Person -> startWriting(picked.contact.name, picked.contact.number)
    }

    /**
     * Névjegyzékben nem szereplő számra is lehessen írni.
     *
     * A saját billentyűzettel: a rendszer beviteli ablaka védett módban nem jön
     * elő, tehát a régi párbeszédablakba nem lehetett beírni a számot.
     */
    private fun askNumber() {
        host.showTextInput(
            requestKey = REQ_NUMBER,
            title = getString(R.string.messages_manual_number),
            initial = "",
            layout = Keyboard.Layout.PHONE,
            maxLength = Keyboard.MAX_PHONE,
        )
    }

    private fun startWriting(name: String, number: String) {
        recipientName = name.ifBlank { number }
        recipientNumber = number
        // Megosztott kepnel a cimzett utolag jon: a mar beirt szoveg maradjon.
        if (attachment == null) binding.replyText.setText("")
        mode = Mode.WRITING
        render()
    }

    private fun openMessage(message: Message) {
        viewModel.markRead(message)
        open = message
        mode = Mode.READING
        render()
    }

    private fun toggleSaved() {
        open?.let { host.preferences.toggleSavedMessage(it.key) }
        render()
    }

    private fun isUnread(message: Message) = viewModel.isUnread(message)

    private fun settings() = viewModel.settings.value ?: LauncherSettings()

    private fun nameFor(number: String): String? =
        viewModel.contacts.value.orEmpty()
            .firstOrNull { PhoneNumbers.sameNumber(it.number, number) }
            ?.name

    private fun render() {
        val listVisible = mode in setOf(Mode.LIST, Mode.PICK_RECIPIENT, Mode.CHATS, Mode.CHAT)

        binding.list.visibility = if (listVisible) View.VISIBLE else View.GONE
        binding.reader.visibility = if (mode == Mode.READING) View.VISIBLE else View.GONE
        binding.reply.visibility = if (mode == Mode.WRITING) View.VISIBLE else View.GONE

        // A nyilak mindig ahhoz kotodnek, ami epp latszik: lista, olvaso vagy
        // a szerkesztomezo hosszu szoveggel.
        arrows.bindTo(
            when (mode) {
                Mode.LIST, Mode.PICK_RECIPIENT, Mode.CHATS, Mode.CHAT -> binding.list
                Mode.READING -> binding.reader
                Mode.WRITING -> binding.replyText
            },
            fingerScroll = settings().fingerScrollEnabled,
        )

        renderTabs()

        when (mode) {
            Mode.LIST -> renderList()
            Mode.READING -> renderReader()
            Mode.CHATS -> renderChats()
            Mode.CHAT -> renderChat()
            Mode.PICK_RECIPIENT -> renderRecipients()
            Mode.WRITING -> renderWriter()
        }
    }

    private fun renderTabs() {
        binding.tabRow.visibility = View.VISIBLE
        binding.tabRight.visibility = View.VISIBLE
        binding.primaryRow.visibility = View.GONE
        binding.primaryButton.visibility = View.VISIBLE
        binding.chatsButton.visibility = View.VISIBLE

        when (mode) {
            Mode.READING -> {
                binding.tabLeft.setText(R.string.messages_back)
                val saved = open?.key in host.preferences.savedMessageKeys
                binding.tabRight.setText(
                    if (saved) R.string.messages_saved_state else R.string.messages_save
                )
                styleTab(binding.tabLeft, false)
                styleTab(binding.tabRight, saved)
                binding.primaryRow.visibility = View.VISIBLE
                binding.chatsButton.visibility = View.GONE
                binding.primaryButton.setText(R.string.messages_reply)
                styleTab(binding.primaryButton, false)
            }
            Mode.PICK_RECIPIENT -> {
                binding.tabLeft.setText(R.string.messages_back)
                binding.tabRight.visibility = View.GONE
                styleTab(binding.tabLeft, false)
            }
            Mode.CHATS -> {
                binding.tabLeft.setText(R.string.messages_back)
                binding.tabRight.visibility = View.GONE
                styleTab(binding.tabLeft, false)
                binding.primaryRow.visibility = View.VISIBLE
                binding.chatsButton.visibility = View.GONE
                binding.primaryButton.setText(R.string.messages_compose)
                styleTab(binding.primaryButton, false)
            }
            Mode.CHAT -> {
                binding.tabLeft.setText(R.string.messages_back)
                binding.tabRight.setText(R.string.messages_reply)
                styleTab(binding.tabLeft, false)
                styleTab(binding.tabRight, false)
                binding.tabRight.visibility = View.VISIBLE
            }
            Mode.WRITING -> {
                binding.tabLeft.setText(R.string.messages_back)
                binding.tabRight.setText(R.string.messages_send)
                styleTab(binding.tabLeft, false)
                val content = binding.replyText.text?.isNotBlank() == true || attachment != null
                styleTab(binding.tabRight, content && recipientNumber.isNotBlank())
            }
            Mode.LIST -> {
                binding.tabLeft.setText(R.string.messages_all)
                binding.tabRight.setText(R.string.messages_saved)
                styleTab(binding.tabLeft, tab == Tab.ALL)
                styleTab(binding.tabRight, tab == Tab.SAVED)
                binding.primaryRow.visibility = View.VISIBLE
                binding.primaryButton.setText(R.string.messages_compose)
                styleTab(binding.primaryButton, false)
                styleTab(binding.chatsButton, false)
            }
        }
    }

    private fun renderList() {
        binding.title.screenTitle.setText(R.string.messages_title)
        useAdapter(messagesAdapter)
        val all = viewModel.messages.value.orEmpty()
        val shown = when (tab) {
            // Csak az olvasatlanok. Ha mind el van olvasva, a lista ÜRES marad.
            Tab.INBOX -> viewModel.unreadMessages()
            Tab.ALL -> all
            Tab.SAVED -> all.filter { it.key in host.preferences.savedMessageKeys }
        }
        messagesAdapter.submitList(shown)
        binding.empty.visibility = if (shown.isEmpty()) View.VISIBLE else View.GONE
        binding.empty.setText(
            if (tab == Tab.INBOX && all.isNotEmpty()) R.string.messages_all_read
            else R.string.messages_empty
        )
    }

    private fun renderRecipients() {
        useAdapter(recipientAdapter)
        val contacts = viewModel.contacts.value.orEmpty()
        // Elol a kezi szambeiras, utana a nevjegyek nev szerint.
        val items = buildList<Recipient> {
            add(Recipient.Manual(getString(R.string.messages_manual_number)))
            addAll(contacts.map(Recipient::Person))
        }
        recipientAdapter.submitList(items)
        binding.empty.visibility = View.GONE
    }

    private fun renderChats() {
        useAdapter(conversationAdapter)
        val chats = viewModel.conversations()
        conversationAdapter.submitList(chats)
        binding.empty.visibility = if (chats.isEmpty()) View.VISIBLE else View.GONE
        binding.empty.setText(R.string.messages_no_chats)
    }

    private fun renderChat() {
        useAdapter(chatAdapter)
        val uzenetek = viewModel.conversationMessages(chatKey)
        chatAdapter.submitList(uzenetek) {
            // A legujabb uzenet a lista aljan van; oda gorgetunk, hogy a nagyi
            // azt lassa eloszor, ami eppen erkezett.
            if (uzenetek.isNotEmpty()) binding.list.scrollToPosition(uzenetek.size - 1)
        }
        binding.empty.visibility = if (uzenetek.isEmpty()) View.VISIBLE else View.GONE
        binding.empty.setText(R.string.messages_chat_empty)
        binding.title.screenTitle.text = recipientName
    }

    private fun renderReader() {
        val message = open ?: return
        binding.readerFrom.text = message.from
        binding.readerTime.text = message.timeLabel
        binding.readerText.text = message.text
        binding.readerText.visibility = if (message.text.isBlank()) View.GONE else View.VISIBLE
        val image = message.imageUri
        binding.readerImage.visibility = if (image != null) View.VISIBLE else View.GONE
        if (image != null) ImageLoader.image(binding.readerImage, image, READER_IMAGE_PX)
        binding.empty.visibility = View.GONE
    }

    private fun renderWriter() {
        binding.empty.visibility = View.GONE
        binding.replyTo.text =
            if (recipientNumber.isBlank()) getString(R.string.messages_pick_recipient)
            else "${getString(R.string.messages_to)} $recipientName"
        val shared = attachment
        binding.attachment.visibility = if (shared != null) View.VISIBLE else View.GONE
        if (shared != null) {
            ImageLoader.thumbnail(
                binding.attachment,
                shared.id,
                resources.getDimensionPixelSize(R.dimen.attachment_size),
                shared.orientation,
            )
        }
        // Kikapcsolt MMS-kuldesnel a gomb sem latszik: ne lehessen kepet kuldeni.
        // Csatolt kep mellett sem kell: az mar ki van valasztva.
        binding.sendImage.visibility =
            if (settings().mmsSendEnabled && shared == null) View.VISIBLE else View.GONE

        val quick = resources.getStringArray(R.array.quick_texts)
        binding.quickTexts.removeAllViews()
        for (text in quick) {
            val chip = layoutInflater.inflate(R.layout.item_choice, binding.quickTexts, false)
                as TextView
            chip.text = text
            // Beirja a mezobe, es onnan meg szerkesztheto - nem kulon valasztas.
            chip.onPress(host.pressMode) {
                binding.replyText.setText(text)
                binding.replyText.setSelection(text.length)
            }
            binding.quickTexts.addView(chip)
        }
    }

    private fun useAdapter(adapter: RecyclerView.Adapter<*>) {
        if (binding.list.adapter !== adapter) binding.list.adapter = adapter
    }

    private fun send() {
        val text = binding.replyText.text?.toString().orEmpty()
        attachment?.let { shared ->
            if (recipientNumber.isBlank()) return
            attachment = null
            sendImage(shared.uri, shared.orientation)
            return
        }
        if (text.isBlank() || recipientNumber.isBlank()) return

        val ok = host.actions.sendSms(recipientNumber, text) != ActionRouter.Outcome.FAILED
        if (!ok) {
            Toast.makeText(requireContext(), R.string.messages_send_failed, Toast.LENGTH_LONG).show()
            return
        }
        Toast.makeText(
            requireContext(),
            getString(R.string.messages_sent, recipientName),
            Toast.LENGTH_LONG,
        ).show()
        binding.replyText.setText("")
        // Beszelgetesbol valaszolva oda terunk vissza, nem a listaba.
        if (chatKey.isNotEmpty()) {
            mode = Mode.CHAT
            viewModel.refresh()
        } else {
            open = null
            mode = Mode.LIST
        }
        render()
    }

    /**
     * Kép küldése a kiválasztott címzettnek; ha a mezőben van szöveg, az is
     * vele megy. A tömörítés eltart egy darabig, ezért háttérszálon fut.
     */
    private fun sendImage(image: android.net.Uri, orientation: Int) {
        if (!settings().mmsSendEnabled || recipientNumber.isBlank()) return
        val number = recipientNumber
        val text = binding.replyText.text?.toString().orEmpty()
        val context = requireContext().applicationContext
        Toast.makeText(context, R.string.messages_image_sending, Toast.LENGTH_SHORT).show()
        viewLifecycleOwner.lifecycleScope.launch {
            val ok = withContext(Dispatchers.IO) { Mms.send(context, number, text, image, orientation) }
            if (!ok) {
                Toast.makeText(context, R.string.messages_image_too_big, Toast.LENGTH_LONG).show()
                return@launch
            }
            // A szoveg a keppel ment: a mezo urul, es visszaterunk oda, ahonnan jottunk.
            _binding?.replyText?.setText("")
            if (chatKey.isNotEmpty()) mode = Mode.CHAT else { open = null; mode = Mode.LIST }
            if (_binding != null) render()
        }
    }

    private fun styleTab(view: TextView, active: Boolean) {
        view.setBackgroundResource(if (active) R.drawable.bg_tab_on_blue else R.drawable.bg_tab_off)
        view.setTextColor(
            requireContext().getColor(if (active) R.color.message_on else R.color.text_soft)
        )
    }

    override fun onDestroyView() {
        binding.list.adapter = null
        super.onDestroyView()
        _binding = null
    }

    private companion object {
        const val REQ_NUMBER = "uzenet_szam"
        const val REQ_MESSAGE = "uzenet_szoveg"
        const val REQ_IMAGE = "uzenet_kep"
        const val READER_IMAGE_PX = 1400
    }
}
